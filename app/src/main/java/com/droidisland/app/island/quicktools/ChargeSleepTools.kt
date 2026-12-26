package com.droidisland.app.island.quicktools

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.BatteryManager
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.droidisland.app.R
import com.droidisland.app.service.NotificationReceiverService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal val chargeThresholds = listOf(70, 80, 90, 100)
internal val sleepPresets = listOf(15, 30, 60)

internal data class ChargeSleepUiState(
    val serviceRunning: Boolean = false,
    val threshold: Int = 80,
    val chargeAlertEnabled: Boolean = false,
    val remainingDeadline: Long? = null,
    val sleepResult: SleepResult? = null
)

internal enum class SleepResult { PAUSE_REQUESTED, NO_MEDIA, UNAVAILABLE }

/** Owned by the overlay service while it is active. Calls and receiver callbacks run on main. */
internal object ChargeSleepTools {
    private const val PREFS = "island_power_options"
    private const val CHANNEL = "island_charge_reminders"
    private const val ALERT_ID = 0x3218
    private const val ALARM_CODE = 0x3219
    private const val SLEEP_ACTION = "com.droidisland.app.island.quicktools.SLEEP_EXPIRED"

    private data class BatterySample(val plugged: Boolean, val charging: Boolean, val percentage: Int?)

    private val _state = MutableStateFlow(ChargeSleepUiState())
    val state = _state.asStateFlow()
    private var service: Context? = null
    private var scope: CoroutineScope? = null
    private var lastBattery: BatterySample? = null
    private var timerJob: Job? = null
    private var receiverRegistered = false
    private val sleepReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == SLEEP_ACTION) finishIfExpired()
        }
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun loadPreferences(context: Context) {
        val prefs = prefs(context)
        val effectiveThreshold = prefs.getInt("threshold", 80).takeIf { it in chargeThresholds } ?: 80
        _state.value = _state.value.copy(
            threshold = effectiveThreshold,
            chargeAlertEnabled = prefs.getBoolean("charge_alert_enabled", false)
        )
    }

    fun attach(context: Context, coroutineScope: CoroutineScope, initialBattery: Intent?) {
        service = context
        scope = coroutineScope
        loadPreferences(context)
        receiverRegistered = runCatching {
            ContextCompat.registerReceiver(
                context, sleepReceiver, IntentFilter(SLEEP_ACTION), ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }.isSuccess
        _state.value = _state.value.copy(serviceRunning = true)
        initialBattery?.let(::onBatteryIntent)
        if (!finishIfExpired()) scheduleSleep()
    }

    fun detach(context: Context) {
        if (service !== context) return
        timerJob?.cancel()
        timerJob = null
        cancelAlarm(context)
        if (receiverRegistered) runCatching { context.unregisterReceiver(sleepReceiver) }
        receiverRegistered = false
        service = null
        scope = null
        lastBattery = null
        _state.value = _state.value.copy(serviceRunning = false, remainingDeadline = null, sleepResult = null)
    }

    fun onBatteryIntent(intent: Intent) {
        if (intent.action != Intent.ACTION_BATTERY_CHANGED) return
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val power = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        if (power < 0 && !charging) return // Unknown is not proof that the cable was removed.
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val percentage = if (scale > 0 && level in 0..scale) (100L * level / scale).toInt() else null
        lastBattery = BatterySample(power > 0 || (power < 0 && charging), charging, percentage)
        evaluateBattery()
    }

    fun onPowerDisconnected() {
        lastBattery = BatterySample(false, false, null)
        evaluateBattery()
    }

    fun changeThreshold(context: Context, threshold: Int) {
        if (threshold !in chargeThresholds) return
        prefs(context).edit().putInt("threshold", threshold).apply()
        _state.value = _state.value.copy(threshold = threshold)
        evaluateBattery()
    }

    fun enableChargeAlert(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("charge_alert_enabled", enabled).apply()
        _state.value = _state.value.copy(chargeAlertEnabled = enabled)
        evaluateBattery()
    }

    fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        return NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    private fun evaluateBattery() {
        val context = service ?: return
        val battery = lastBattery ?: return
        val prefs = prefs(context)
        val sent = prefs.getBoolean("charge_alert_sent", false)
        val settings = _state.value
        val result = evaluateChargeAlert(
            settings.chargeAlertEnabled, battery.plugged, battery.charging,
            battery.percentage, settings.threshold, sent
        )
        if (result.sent != sent) prefs.edit().putBoolean("charge_alert_sent", result.sent).apply()
        if (result.shouldNotify && postChargeNotification(context, settings.threshold)) {
            prefs.edit().putBoolean("charge_alert_sent", true).apply()
        }
    }

    private fun postChargeNotification(context: Context, threshold: Int): Boolean {
        if (!canPostNotifications(context)) return false
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        return runCatching {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, context.getString(R.string.island_charge_alert_title), NotificationManager.IMPORTANCE_DEFAULT)
            )
            val notification = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification_island)
                .setContentTitle(context.getString(R.string.island_charge_alert_title))
                .setContentText(context.getString(R.string.island_charge_alert_reached, threshold))
                .setAutoCancel(true)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .build()
            manager.notify(ALERT_ID, notification)
        }.isSuccess
    }

    fun startSleep(minutes: Int) {
        if (service == null) return
        val deadline = sleepDeadline(SystemClock.elapsedRealtime(), minutes) ?: return
        _state.value = _state.value.copy(remainingDeadline = deadline, sleepResult = null)
        scheduleSleep()
    }

    fun cancelSleep() {
        _state.value = _state.value.copy(remainingDeadline = null, sleepResult = null)
        clearSchedule()
    }

    fun onScreenOn() {
        finishIfExpired()
    }

    private fun wakeIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, ALARM_CODE, Intent(SLEEP_ACTION).setPackage(context.packageName),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun cancelAlarm(context: Context) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        runCatching { alarm.cancel(wakeIntent(context)) }
    }

    private fun clearSchedule() {
        timerJob?.cancel()
        timerJob = null
        service?.let(::cancelAlarm)
    }

    private fun scheduleSleep() {
        clearSchedule()
        val context = service ?: return
        val deadline = _state.value.remainingDeadline ?: return
        if (receiverRegistered) {
            val alarm = context.getSystemService(AlarmManager::class.java)
            runCatching {
                alarm?.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, deadline, wakeIntent(context))
            }
        }
        // In the foreground this gives prompt expiry; the alarm can wake a sleeping device.
        timerJob = scope?.launch {
            delay((deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0))
            finishIfExpired()
        }
    }

    private fun finishIfExpired(): Boolean {
        val context = service ?: return false
        if (!sleepExpired(_state.value.remainingDeadline, SystemClock.elapsedRealtime())) return false
        // Clear first so two wake paths cannot trigger transport controls twice.
        _state.value = _state.value.copy(remainingDeadline = null)
        clearSchedule()
        val result = runCatching {
            val media = context.getSystemService(MediaSessionManager::class.java) ?: return@runCatching SleepResult.UNAVAILABLE
            val listener = ComponentName(context, NotificationReceiverService::class.java)
            val playing = media.getActiveSessions(listener).firstOrNull {
                it.playbackState?.state == PlaybackState.STATE_PLAYING
            } ?: return@runCatching SleepResult.NO_MEDIA
            playing.transportControls.pause()
            SleepResult.PAUSE_REQUESTED
        }.getOrDefault(SleepResult.UNAVAILABLE)
        _state.value = _state.value.copy(sleepResult = result)
        return true
    }
}
