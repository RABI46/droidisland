package com.droidisland.app.island.alerts

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.droidisland.app.R
import com.droidisland.app.model.IslandSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal enum class SystemAlertKind(
    val label: Int,
) {
    BLUETOOTH(R.string.sa_bluetooth),
    HEADSET(R.string.sa_headset),
    RINGER(R.string.sa_ringer),
    VOLUME(R.string.sa_volume),
    AIRPLANE(R.string.sa_airplane),
    WIFI(R.string.sa_wifi),
    VPN(R.string.sa_vpn),
    HOTSPOT(R.string.sa_hotspot),
    POWER_SAVE(R.string.sa_power_save),
    LOW_BATTERY(R.string.sa_low_battery),
    USB(R.string.sa_usb),
    ROTATION(R.string.sa_rotation),
    ADAPTIVE_BRIGHTNESS(R.string.sa_adaptive),
    BRIGHTNESS(R.string.sa_brightness),
    DND(R.string.sa_dnd),
}

internal enum class SystemAlertStatus { ON, OFF, CONNECTED, DISCONNECTED, SOUND, VIBRATE, SILENT, LEVEL }

internal data class SystemAlert(
    val kind: SystemAlertKind,
    val status: SystemAlertStatus,
    val percent: Int? = null,
    val deviceName: String? = null,
    val battery: Int? = null,
    val streamName: Int? = null,
    val preview: Boolean = false,
    val sequence: Long = 0L,
    // Address is only an in-memory correlation key, never shown, persisted or logged.
    internal val deviceKey: String? = null,
)

/** Dedicated alert preferences: not required permissions, no sensitive content persisted. */
internal object SystemAlertPreferences {
    private const val FILE = "system_alert_preferences"
    private const val DURATION = "duration_seconds"

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun durationSeconds(context: Context): Int = prefs(context).getInt(DURATION, 4).coerceIn(2, 10)

    fun setDuration(
        context: Context,
        seconds: Int,
    ) {
        prefs(context).edit().putInt(DURATION, seconds.coerceIn(2, 10)).apply()
    }

    fun enabled(
        context: Context,
        kind: SystemAlertKind,
        settings: IslandSettings,
    ): Boolean =
        when (kind) {
            SystemAlertKind.BLUETOOTH -> settings.showBluetooth
            SystemAlertKind.RINGER -> settings.showRingerMode
            SystemAlertKind.AIRPLANE -> settings.showAirplaneMode
            else -> enabled(context, kind)
        }

    fun enabled(
        context: Context,
        kind: SystemAlertKind,
    ): Boolean = prefs(context).getBoolean(kind.name, true)

    fun setEnabled(
        context: Context,
        kind: SystemAlertKind,
        enabled: Boolean,
    ) {
        prefs(context).edit().putBoolean(kind.name, enabled).apply()
        if (!enabled) SystemAlertCenter.clearKind(kind)
    }
}

/** A bounded, expiring alert burst never consumes live-activity slots. */
internal object SystemAlertCenter {
    private val _active = MutableStateFlow<SystemAlert?>(null)
    val active = _active.asStateFlow()
    private val handler = Handler(Looper.getMainLooper())
    private var sequence = 0L
    private var expiry: Runnable? = null
    private var visibleSince = 0L
    private var visibleDuration = 4

    private data class Pending(
        val alert: SystemAlert,
        val seconds: Int,
        val postedAt: Long,
    )

    private val pending = linkedMapOf<String, Pending>()

    // Airplane and explicit sound/connect events must not vanish during a network cascade.
    private fun priority(alert: SystemAlert): Int =
        when (alert.kind) {
            SystemAlertKind.AIRPLANE, SystemAlertKind.RINGER, SystemAlertKind.HEADSET,
            SystemAlertKind.LOW_BATTERY,
            -> 3

            SystemAlertKind.BLUETOOTH -> if (alert.status == SystemAlertStatus.DISCONNECTED) 1 else 3

            SystemAlertKind.WIFI, SystemAlertKind.VPN, SystemAlertKind.HOTSPOT -> 1

            else -> 2
        }

    private fun channel(alert: SystemAlert): String =
        when (alert.kind) {
            SystemAlertKind.BLUETOOTH, SystemAlertKind.HEADSET, SystemAlertKind.USB -> {
                alert.kind.name + ":" + (alert.deviceKey ?: alert.deviceName.orEmpty())
            }

            else -> {
                alert.kind.name
            }
        }

    private fun enqueue(
        alert: SystemAlert,
        seconds: Int,
        now: Long,
    ) {
        val key = channel(alert)
        pending.remove(key)
        pending[key] = Pending(alert, seconds, now)
        if (pending.size > 6) {
            val victim =
                pending.entries
                    .minWithOrNull(
                        compareBy<Map.Entry<String, Pending>> { priority(it.value.alert) }.thenBy { it.value.postedAt },
                    )?.key
            victim?.let(pending::remove)
        }
    }

    fun publish(
        alert: SystemAlert,
        seconds: Int,
    ) {
        val now = SystemClock.elapsedRealtime()
        val current = _active.value
        val incoming =
            alert.copy(
                percent = alert.percent?.takeIf(SystemAlertLogic::validPercent),
                battery = alert.battery?.takeIf(SystemAlertLogic::validPercent),
            )
        if (SystemAlertLogic.showNow(
                current?.let(::channel),
                current?.let(::priority) ?: 0,
                channel(incoming),
                priority(incoming),
                incoming.preview,
            )
        ) {
            // A background event preempted before a frame could render may be replayed once.
            if (current != null && !current.preview && !incoming.preview &&
                channel(current) != channel(incoming) && now - visibleSince < 300L
            ) {
                enqueue(current, visibleDuration, visibleSince)
            }
            pending.remove(channel(incoming))
            activate(incoming, seconds)
        } else {
            enqueue(incoming, seconds, now)
        }
    }

    private fun activate(
        alert: SystemAlert,
        seconds: Int,
    ) {
        val token = ++sequence
        expiry?.let(handler::removeCallbacks)
        _active.value = alert.copy(sequence = token)
        visibleSince = SystemClock.elapsedRealtime()
        visibleDuration = seconds
        val task =
            Runnable {
                if (SystemAlertLogic.isCurrentExpiry(token, sequence)) {
                    expiry = null
                    activateNext()
                }
            }
        expiry = task
        handler.postDelayed(task, SystemAlertLogic.durationMillis(seconds))
    }

    private fun activateNext() {
        val entries = pending.entries.toList()
        val now = SystemClock.elapsedRealtime()
        val index =
            SystemAlertLogic.pendingIndex(
                entries.map { priority(it.value.alert) }.toIntArray(),
                entries.map { it.value.postedAt }.toLongArray(),
                now,
            )
        if (index < 0) {
            pending.clear()
            _active.value = null
            return
        }
        val next = entries[index].value
        pending.remove(entries[index].key)
        activate(next.alert, next.seconds)
    }

    fun batteryReported(
        deviceKey: String,
        percent: Int,
    ) {
        if (!SystemAlertLogic.validPercent(percent)) return
        val alert = _active.value
        if (alert != null && !alert.preview && alert.deviceKey == deviceKey && alert.status == SystemAlertStatus.CONNECTED) {
            _active.value = alert.copy(battery = percent)
        }
        pending.entries.forEach { entry ->
            val saved = entry.value
            if (saved.alert.deviceKey == deviceKey && saved.alert.status == SystemAlertStatus.CONNECTED) {
                entry.setValue(saved.copy(alert = saved.alert.copy(battery = percent)))
            }
        }
    }

    fun clearKind(kind: SystemAlertKind) {
        pending.entries.removeAll { it.value.alert.kind == kind }
        if (_active.value?.kind == kind) {
            sequence++
            expiry?.let(handler::removeCallbacks)
            expiry = null
            activateNext()
        }
    }

    fun clear() {
        sequence++
        expiry?.let(handler::removeCallbacks)
        expiry = null
        pending.clear()
        _active.value = null
    }

    fun preview(
        kind: SystemAlertKind,
        seconds: Int,
    ) {
        // Explicitly illustrative — never claims these device states actually occurred.
        val status =
            when (kind) {
                SystemAlertKind.BLUETOOTH, SystemAlertKind.HEADSET, SystemAlertKind.WIFI, SystemAlertKind.USB -> SystemAlertStatus.CONNECTED
                SystemAlertKind.RINGER -> SystemAlertStatus.VIBRATE
                SystemAlertKind.VOLUME, SystemAlertKind.BRIGHTNESS, SystemAlertKind.LOW_BATTERY -> SystemAlertStatus.LEVEL
                else -> SystemAlertStatus.ON
            }
        publish(
            SystemAlert(
                kind,
                status,
                percent =
                    when (kind) {
                        SystemAlertKind.VOLUME, SystemAlertKind.BRIGHTNESS -> 60
                        SystemAlertKind.LOW_BATTERY -> 10
                        else -> null
                    },
                preview = true,
            ),
            seconds,
        )
    }
}
