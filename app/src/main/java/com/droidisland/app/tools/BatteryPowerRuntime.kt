package com.droidisland.app.tools

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.provider.Settings
import com.droidisland.app.permissions.PermissionHelper
import com.droidisland.app.util.LiteralShellCommand
import com.droidisland.app.util.ShizukuHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

data class BatteryPowerConfig(
    val lowPowerModeEnabled: Boolean = false,
    val autoLowPowerEnabled: Boolean = false,
    val autoLowPowerThreshold: Int = 20, // 5..50%
    val brightnessReductionEnabled: Boolean = false,
    val brightnessReductionThreshold: Int = 20, // 5..50%
    val brightnessReductionPercent: Int = 25, // 5..60%
    val pixelGridOverlayEnabled: Boolean = false,
    val pixelGridSpacing: Int = 2, // 2 = 1px black dot per 2x2, 3 = 1px per 3x3, 4 = 1px checkerboard
    val shortScreenTimeoutEnabled: Boolean = false, // 15s timeout
    val disableAodOnPowerSave: Boolean = false,
    val disableAnimationsOnPowerSave: Boolean = false,
    val darkModeOnPowerSave: Boolean = false,
    val restrictAutoSyncOnPowerSave: Boolean = false,
    val chargeLimitAlertEnabled: Boolean = false,
    val chargeLimitPercent: Int = 80, // 50..100
    val chargeLimitSoundEnabled: Boolean = true,
)

/**
 * Owns battery configuration, verified platform changes, reversible setting
 * checkpoints and the charge-alert session. The process-scoped system-tools
 * facade retains this owner; platform completions continue on the existing
 * Shizuku helper's main callback path.
 */
internal class BatteryPowerRuntime(
    private val context: Context,
    private val prefs: SharedPreferences,
    private val canWriteSystemSettings: () -> Boolean,
    private val brightnessPlatform: BrightnessPlatform,
    private val routineOwnsBrightness: () -> Boolean,
    private val alwaysOnDisplayPlatform: AlwaysOnDisplayPlatform,
) {
    private val _batteryPowerConfig = MutableStateFlow(BatteryPowerConfig())
    val batteryPowerConfig: StateFlow<BatteryPowerConfig> = _batteryPowerConfig.asStateFlow()
    private val _batteryControlStatus = MutableStateFlow<Map<BatteryControl, BatterySettingStatus>>(emptyMap())
    internal val batteryControlStatus = _batteryControlStatus.asStateFlow()

    private var chargeLimitAlertFiredForSession: Boolean = false

    private val batteryLeasePrefs = context.getSharedPreferences("droidtools_battery_leases_v1", Context.MODE_PRIVATE)

    private fun batteryLease(key: String, desiredKey: String, valid: (Int) -> Boolean, validRecord: (Int, Int) -> Boolean) =
        BatterySettingLease(
            load = { batteryLeasePrefs.getString(key, null) },
            save = { checkpoint -> batteryLeasePrefs.edit().putString(key, checkpoint).commit() },
            valid = valid,
            validRecord = validRecord,
            // A pre-upgrade active rule without a checkpoint may already have modified Android.
            // Never treat that unknown value as the original.
            missingMayBeOwned = runCatching { prefs.getBoolean(desiredKey, false) }.getOrDefault(true),
        )

    private val brightnessLease = batteryLease(
        "brightness", KEY_BAT_BRIGHT_RED_ENABLED, { it in 0..511 },
    ) { original, last -> brightnessRaw(last) < brightnessRaw(original) && brightnessMode(last) == 0 }
    private val timeoutLease = batteryLease("timeout", KEY_BAT_SHORT_TIMEOUT, { it > 0 }) { original, last ->
        original > 15_000 && last == 15_000
    }
    private var brightnessDemand = false to 25

    fun loadFromPrefs() {
        // Load Battery & Power Saving Config
        val sysLowPower = readBatteryControl(BatteryControl.LOW_POWER)
        _batteryPowerConfig.value =
            BatteryPowerConfig(
                lowPowerModeEnabled = prefs.getBoolean(KEY_BAT_LOW_POWER, sysLowPower == true),
                autoLowPowerEnabled = prefs.getBoolean(KEY_BAT_AUTO_LP_ENABLED, false),
                autoLowPowerThreshold = prefs.getInt(KEY_BAT_AUTO_LP_THRESHOLD, 20),
                brightnessReductionEnabled = prefs.getBoolean(KEY_BAT_BRIGHT_RED_ENABLED, false),
                brightnessReductionThreshold = prefs.getInt(KEY_BAT_BRIGHT_RED_THRESHOLD, 20),
                brightnessReductionPercent = prefs.getInt(KEY_BAT_BRIGHT_RED_PCT, 25),
                pixelGridOverlayEnabled = prefs.getBoolean(KEY_BAT_PIXEL_GRID_ENABLED, false),
                pixelGridSpacing = prefs.getInt(KEY_BAT_PIXEL_GRID_SPACING, 2),
                shortScreenTimeoutEnabled = prefs.getBoolean(KEY_BAT_SHORT_TIMEOUT, false),
                disableAodOnPowerSave = prefs.getBoolean(KEY_BAT_DISABLE_AOD, false),
                disableAnimationsOnPowerSave = prefs.getBoolean(KEY_BAT_DISABLE_ANIMS, false),
                darkModeOnPowerSave = prefs.getBoolean(KEY_BAT_DARK_MODE, false),
                restrictAutoSyncOnPowerSave = prefs.getBoolean(KEY_BAT_RESTRICT_SYNC, false),
                chargeLimitAlertEnabled = prefs.getBoolean(KEY_BAT_CHARGE_LIMIT_ENABLED, false),
                chargeLimitPercent = prefs.getInt(KEY_BAT_CHARGE_LIMIT_PCT, 80).coerceIn(50, 100),
                chargeLimitSoundEnabled = prefs.getBoolean(KEY_BAT_CHARGE_LIMIT_SOUND, true),
            )

        refreshBatteryControlStatus()

    }

    fun setDarkMode(dark: Boolean, onResult: (Boolean) -> Unit = {}) {
        val modeVal = if (dark) 2 else 1
        val cmdVal = if (dark) "yes" else "no"
        ShizukuHelper.executeVerifiedSettingWrite(
            directWrite = {
                ShizukuHelper.hasWriteSecureSettings(context) &&
                    Settings.Secure.putInt(context.contentResolver, "ui_night_mode", modeVal)
            },
            fallbackCommand = LiteralShellCommand.of("cmd", "uimode", "night", cmdVal)
                .then(LiteralShellCommand.of("settings", "put", "secure", "ui_night_mode", modeVal.toString())),
            readBackMatches = {
                context.getSystemService(android.app.UiModeManager::class.java)?.nightMode == modeVal
            },
            onResult = onResult,
        )
    }

    // =========================================================================
    // BATTERY & POWER SAVING
    // =========================================================================

    fun updateBatteryPowerConfig(update: (BatteryPowerConfig) -> BatteryPowerConfig) {
        val prev = _batteryPowerConfig.value
        val next = update(prev)
        _batteryPowerConfig.value = next
        prefs
            .edit()
            .putBoolean(KEY_BAT_LOW_POWER, next.lowPowerModeEnabled)
            .putBoolean(KEY_BAT_AUTO_LP_ENABLED, next.autoLowPowerEnabled)
            .putInt(KEY_BAT_AUTO_LP_THRESHOLD, next.autoLowPowerThreshold)
            .putBoolean(KEY_BAT_BRIGHT_RED_ENABLED, next.brightnessReductionEnabled)
            .putInt(KEY_BAT_BRIGHT_RED_THRESHOLD, next.brightnessReductionThreshold)
            .putInt(KEY_BAT_BRIGHT_RED_PCT, next.brightnessReductionPercent)
            .putBoolean(KEY_BAT_PIXEL_GRID_ENABLED, next.pixelGridOverlayEnabled)
            .putInt(KEY_BAT_PIXEL_GRID_SPACING, next.pixelGridSpacing)
            .putBoolean(KEY_BAT_SHORT_TIMEOUT, next.shortScreenTimeoutEnabled)
            .putBoolean(KEY_BAT_DISABLE_AOD, next.disableAodOnPowerSave)
            .putBoolean(KEY_BAT_DISABLE_ANIMS, next.disableAnimationsOnPowerSave)
            .putBoolean(KEY_BAT_DARK_MODE, next.darkModeOnPowerSave)
            .putBoolean(KEY_BAT_RESTRICT_SYNC, next.restrictAutoSyncOnPowerSave)
            .putBoolean(KEY_BAT_CHARGE_LIMIT_ENABLED, next.chargeLimitAlertEnabled)
            .putInt(KEY_BAT_CHARGE_LIMIT_PCT, next.chargeLimitPercent.coerceIn(50, 100))
            .putBoolean(KEY_BAT_CHARGE_LIMIT_SOUND, next.chargeLimitSoundEnabled)
            .apply()

        if (prev.lowPowerModeEnabled != next.lowPowerModeEnabled) {
            applyBatteryControl(BatteryControl.LOW_POWER, next.lowPowerModeEnabled)
        }
        if (prev.brightnessReductionEnabled != next.brightnessReductionEnabled ||
            prev.brightnessReductionThreshold != next.brightnessReductionThreshold ||
            prev.brightnessReductionPercent != next.brightnessReductionPercent
        ) {
            evaluateAutoBrightnessReduction(next)
        }
        if (prev.shortScreenTimeoutEnabled != next.shortScreenTimeoutEnabled) {
            applyBatteryControl(BatteryControl.SHORT_TIMEOUT, next.shortScreenTimeoutEnabled)
        }
        if (prev.disableAodOnPowerSave != next.disableAodOnPowerSave) {
            applyBatteryControl(BatteryControl.AOD_DISABLED, next.disableAodOnPowerSave)
        }
        if (prev.disableAnimationsOnPowerSave != next.disableAnimationsOnPowerSave) {
            applyBatteryControl(BatteryControl.ANIMATIONS_DISABLED, next.disableAnimationsOnPowerSave)
        }
        if (prev.darkModeOnPowerSave != next.darkModeOnPowerSave) {
            applyBatteryControl(BatteryControl.DARK_MODE, next.darkModeOnPowerSave)
        }
        if (prev.restrictAutoSyncOnPowerSave != next.restrictAutoSyncOnPowerSave) {
            applyBatteryControl(BatteryControl.SYNC_PAUSED, next.restrictAutoSyncOnPowerSave)
        }
    }

    private fun status(control: BatteryControl) = _batteryControlStatus.value[control] ?: BatterySettingStatus()

    private fun publishStatus(control: BatteryControl, state: BatterySettingStatus) {
        _batteryControlStatus.value = _batteryControlStatus.value + (control to state)
    }

    private fun readBatteryControl(control: BatteryControl): Boolean? =
        runCatching {
            when (control) {
                BatteryControl.LOW_POWER -> context.getSystemService(android.os.PowerManager::class.java)?.isPowerSaveMode
                BatteryControl.DARK_MODE -> when (context.getSystemService(android.app.UiModeManager::class.java)?.nightMode) {
                    android.app.UiModeManager.MODE_NIGHT_YES -> true
                    android.app.UiModeManager.MODE_NIGHT_NO -> false
                    else -> null
                }
                BatteryControl.AOD_DISABLED -> alwaysOnDisplayPlatform.read()?.not()
                BatteryControl.ANIMATIONS_DISABLED -> animationScales().all { it == 0f }
                BatteryControl.SYNC_PAUSED -> !android.content.ContentResolver.getMasterSyncAutomatically()
                BatteryControl.SHORT_TIMEOUT, BatteryControl.BRIGHTNESS_REDUCTION -> null
            }
        }.getOrNull()

    internal fun refreshBatteryControlStatus() {
        for (control in BatteryControl.entries) {
            if (control == BatteryControl.SHORT_TIMEOUT || control == BatteryControl.BRIGHTNESS_REDUCTION) continue
            val previous = status(control)
            if (!previous.pending) publishStatus(control, previous.copy(observed = readBatteryControl(control)))
        }
    }

    private fun desiredControl(config: BatteryPowerConfig, control: BatteryControl): Boolean =
        when (control) {
            BatteryControl.LOW_POWER -> config.lowPowerModeEnabled
            BatteryControl.SHORT_TIMEOUT -> config.shortScreenTimeoutEnabled
            BatteryControl.DARK_MODE -> config.darkModeOnPowerSave
            BatteryControl.AOD_DISABLED -> config.disableAodOnPowerSave
            BatteryControl.ANIMATIONS_DISABLED -> config.disableAnimationsOnPowerSave
            BatteryControl.SYNC_PAUSED -> config.restrictAutoSyncOnPowerSave
            BatteryControl.BRIGHTNESS_REDUCTION -> config.brightnessReductionEnabled
        }

    internal fun requestBatteryControl(control: BatteryControl, enabled: Boolean) {
        val before = desiredControl(_batteryPowerConfig.value, control)
        updateBatteryPowerConfig { cfg ->
            when (control) {
                BatteryControl.LOW_POWER -> cfg.copy(lowPowerModeEnabled = enabled)
                BatteryControl.SHORT_TIMEOUT -> cfg.copy(shortScreenTimeoutEnabled = enabled)
                BatteryControl.DARK_MODE -> cfg.copy(darkModeOnPowerSave = enabled)
                BatteryControl.AOD_DISABLED -> cfg.copy(disableAodOnPowerSave = enabled)
                BatteryControl.ANIMATIONS_DISABLED -> cfg.copy(disableAnimationsOnPowerSave = enabled)
                BatteryControl.SYNC_PAUSED -> cfg.copy(restrictAutoSyncOnPowerSave = enabled)
                BatteryControl.BRIGHTNESS_REDUCTION -> cfg.copy(brightnessReductionEnabled = enabled)
            }
        }
        if (before == enabled) {
            if (control == BatteryControl.BRIGHTNESS_REDUCTION) evaluateAutoBrightnessReduction(_batteryPowerConfig.value)
            else applyBatteryControl(control, enabled)
        }
    }

    private fun applyBatteryControl(control: BatteryControl, enabled: Boolean) {
        if (status(control).pending) return
        publishStatus(control, status(control).copy(pending = true, failed = false))
        fun complete(confirmed: Boolean) {
            val observed = if (control == BatteryControl.SHORT_TIMEOUT) {
                if (confirmed) enabled else null
            } else {
                readBatteryControl(control)
            }
            publishStatus(control, BatterySettingStatus(observed, pending = false, failed = !confirmed))
            val latest = desiredControl(_batteryPowerConfig.value, control)
            if (latest != enabled) applyBatteryControl(control, latest)
        }
        when (control) {
            BatteryControl.LOW_POWER -> applySystemLowPowerMode(enabled, ::complete)
            BatteryControl.SHORT_TIMEOUT -> applyShortScreenTimeout(enabled, ::complete)
            BatteryControl.DARK_MODE -> setDarkMode(enabled, ::complete)
            BatteryControl.AOD_DISABLED -> applyAodDisabled(enabled, ::complete)
            BatteryControl.ANIMATIONS_DISABLED -> applyAnimationsDisabled(enabled, ::complete)
            BatteryControl.SYNC_PAUSED -> ShizukuHelper.executeVerifiedSettingWrite(
                directWrite = {
                    android.content.ContentResolver.setMasterSyncAutomatically(!enabled)
                    true
                },
                fallbackCommand = null, // retain the existing unprivileged sync API only
                readBackMatches = { android.content.ContentResolver.getMasterSyncAutomatically() == !enabled },
                onResult = ::complete,
            )
            BatteryControl.BRIGHTNESS_REDUCTION -> error("Brightness follows battery threshold demand")
        }
    }

    fun applySystemLowPowerMode(enabled: Boolean, onResult: (Boolean) -> Unit = {}) {
        val v = if (enabled) 1 else 0
        ShizukuHelper.executeVerifiedSettingWrite(
            directWrite = {
                ShizukuHelper.hasWriteSecureSettings(context) && Settings.Global.putInt(context.contentResolver, "low_power", v)
            },
            fallbackCommand = LiteralShellCommand.of("settings", "put", "global", "low_power", v.toString()),
            readBackMatches = { readBatteryControl(BatteryControl.LOW_POWER) == enabled },
            onResult = onResult,
        )
    }

    /** A pending or known battery lease must be finished before a schedule can acquire. */
    internal fun blocksRoutineBrightness(): Boolean =
        status(BatteryControl.BRIGHTNESS_REDUCTION).pending || brightnessLease.hasOwnership || brightnessDemand.first

    internal fun canAcceptManualBrightness(): Boolean =
        !status(BatteryControl.BRIGHTNESS_REDUCTION).pending

    internal fun yieldBrightnessToManual(): Boolean {
        // A known persisted owner must be durably released before manual writes.
        // An unavailable journal without any known owner cannot restore a value.
        val hadOwnership = brightnessLease.hasOwnership
        val yielded = brightnessLease.yieldToManual(brightnessDemand.first)
        publishStatus(BatteryControl.BRIGHTNESS_REDUCTION, BatterySettingStatus(failed = hadOwnership && !yielded))
        return yielded || !hadOwnership
    }

    internal fun reconcileBrightnessAfterRoutine() {
        applyBrightnessReduction(brightnessDemand.first, brightnessDemand.second)
    }

    private fun applyBrightnessReduction(enabled: Boolean, reductionPercent: Int) {
        val control = BatteryControl.BRIGHTNESS_REDUCTION
        brightnessDemand = enabled to reductionPercent
        if (status(control).pending) return
        if (routineOwnsBrightness()) {
            publishStatus(control, BatterySettingStatus())
            return
        }
        val observed = brightnessPlatform.read()
        if (observed == null) {
            publishStatus(control, BatterySettingStatus(failed = true))
            return
        }
        val write = brightnessLease.plan(observed, enabled) { base -> reducedBrightnessSetting(base, reductionPercent) }
        if (write == null) {
            publishStatus(control, BatterySettingStatus(if (brightnessLease.canApply) enabled else null, failed = !brightnessLease.canApply))
            return
        }
        if (!brightnessLease.begin(write)) {
            publishStatus(control, BatterySettingStatus(failed = true))
            return
        }
        publishStatus(control, status(control).copy(pending = true, failed = false))
        brightnessPlatform.write(write.target, write.observed) { confirmed ->
            val committed = brightnessLease.complete(write, confirmed, brightnessPlatform.read())
            publishStatus(control, BatterySettingStatus(if (committed) enabled else null, failed = !committed))
            if (brightnessDemand != (enabled to reductionPercent)) {
                applyBrightnessReduction(brightnessDemand.first, brightnessDemand.second)
            }
        }
    }

    private fun readScreenTimeout(): Int? =
        runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT)
        }.getOrNull()?.takeIf { it > 0 }

    private fun applyShortScreenTimeout(enabled: Boolean, onResult: (Boolean) -> Unit) {
        val observed = readScreenTimeout()
        if (observed == null) {
            onResult(false)
            return
        }
        val write = timeoutLease.plan(observed, enabled, ::shortTimeoutTarget)
        if (write == null) {
            onResult(timeoutLease.canApply)
            return
        }
        if (!timeoutLease.begin(write)) {
            onResult(false)
            return
        }
        val resolver = context.contentResolver
        ShizukuHelper.executeVerifiedSettingWrite(
            directWrite = { canWriteSystemSettings() && Settings.System.putInt(resolver, Settings.System.SCREEN_OFF_TIMEOUT, write.target) },
            fallbackCommand = LiteralShellCommand.of("settings", "put", "system", "screen_off_timeout", write.target.toString()),
            readBackMatches = { readScreenTimeout() == write.target },
            beforeWrite = { readScreenTimeout() == write.observed },
            onResult = { confirmed -> onResult(timeoutLease.complete(write, confirmed, readScreenTimeout())) },
        )
    }

    private fun applyAodDisabled(disabled: Boolean, onResult: (Boolean) -> Unit) =
        alwaysOnDisplayPlatform.write(!disabled, onResult)

    private fun animationScales(): List<Float> =
        listOf(Settings.Global.WINDOW_ANIMATION_SCALE, Settings.Global.TRANSITION_ANIMATION_SCALE, Settings.Global.ANIMATOR_DURATION_SCALE)
            .map { Settings.Global.getFloat(context.contentResolver, it) }

    private fun applyAnimationsDisabled(disabled: Boolean, onResult: (Boolean) -> Unit) {
        val scale = if (disabled) 0f else 1f
        val cr = context.contentResolver
        ShizukuHelper.executeVerifiedSettingWrite(
            directWrite = {
                ShizukuHelper.hasWriteSecureSettings(context) &&
                    Settings.Global.putFloat(cr, Settings.Global.WINDOW_ANIMATION_SCALE, scale) &&
                    Settings.Global.putFloat(cr, Settings.Global.TRANSITION_ANIMATION_SCALE, scale) &&
                    Settings.Global.putFloat(cr, Settings.Global.ANIMATOR_DURATION_SCALE, scale)
            },
            fallbackCommand = LiteralShellCommand.of("settings", "put", "global", "window_animation_scale", scale.toString())
                .andThen(LiteralShellCommand.of("settings", "put", "global", "transition_animation_scale", scale.toString()))
                .andThen(LiteralShellCommand.of("settings", "put", "global", "animator_duration_scale", scale.toString())),
            readBackMatches = { animationScales().all { it == scale } },
            onResult = onResult,
        )
    }

    private fun evaluateAutoBrightnessReduction(
        cfg: BatteryPowerConfig,
        currentLevelPercent: Int? = null,
        currentIsCharging: Boolean? = null,
    ) {
        if (!cfg.brightnessReductionEnabled) {
            applyBrightnessReduction(false, cfg.brightnessReductionPercent)
            return
        }
        val (level, charging) =
            if (currentLevelPercent != null && currentIsCharging != null) {
                currentLevelPercent to currentIsCharging
            } else {
                val batteryIntent =
                    runCatching {
                        context.registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
                    }.getOrNull()
                val status = batteryIntent?.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1) ?: -1
                val isChg =
                    status == android.os.BatteryManager.BATTERY_STATUS_CHARGING ||
                        status == android.os.BatteryManager.BATTERY_STATUS_FULL
                val lvl = batteryIntent?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
                val scl = batteryIntent?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1) ?: -1
                if (lvl < 0 || scl <= 0 || status == -1) {
                    publishStatus(BatteryControl.BRIGHTNESS_REDUCTION, BatterySettingStatus(failed = true))
                    return
                }
                ((lvl.toFloat() / scl.toFloat()) * 100f).roundToInt().coerceIn(0, 100) to isChg
            }
        val shouldReduce = !charging && level <= cfg.brightnessReductionThreshold
        applyBrightnessReduction(shouldReduce, cfg.brightnessReductionPercent)
    }

    fun onBatteryChanged(
        levelPercent: Int,
        isCharging: Boolean,
    ) {
        val cfg = _batteryPowerConfig.value
        if (cfg.autoLowPowerEnabled) {
            val target = when {
                !isCharging && levelPercent <= cfg.autoLowPowerThreshold -> true
                isCharging && levelPercent > cfg.autoLowPowerThreshold -> false
                else -> null
            }
            if (target != null && !status(BatteryControl.LOW_POWER).pending &&
                readBatteryControl(BatteryControl.LOW_POWER) != target &&
                (cfg.lowPowerModeEnabled != target || !status(BatteryControl.LOW_POWER).failed)
            ) {
                requestBatteryControl(BatteryControl.LOW_POWER, target)
            }
        }
        if (cfg.brightnessReductionEnabled || brightnessLease.hasOwnership) {
            evaluateAutoBrightnessReduction(cfg, levelPercent, isCharging)
        }
        if (!isCharging || levelPercent <= cfg.chargeLimitPercent - 2) {
            chargeLimitAlertFiredForSession = false
        }
        if (cfg.chargeLimitAlertEnabled && isCharging && levelPercent >= cfg.chargeLimitPercent && !chargeLimitAlertFiredForSession) {
            chargeLimitAlertFiredForSession = true
            triggerChargeLimitAlert(levelPercent, cfg.chargeLimitSoundEnabled)
        }
    }

    private fun triggerChargeLimitAlert(
        levelPercent: Int,
        playSound: Boolean,
    ) {
        runCatching {
            val pattern = longArrayOf(0, 220, 140, 280)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? android.os.VibratorManager
                vm?.defaultVibrator?.vibrate(android.os.VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                val v = context.getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator
                v?.vibrate(android.os.VibrationEffect.createWaveform(pattern, -1))
            }
        }
        if (playSound) {
            runCatching {
                val uri = android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION)
                android.media.RingtoneManager
                    .getRingtone(context, uri)
                    ?.play()
            }
        }
        runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager ?: return
            val channelId = "droidtools_charge_limit"
            if (!PermissionHelper.canPostNotifications(context, channelId)) return@runCatching
            val ch =
                android.app.NotificationChannel(
                    channelId,
                    "Battery Charge Limit Alert",
                    android.app.NotificationManager.IMPORTANCE_HIGH,
                )
            nm.createNotificationChannel(ch)
            val notif =
                androidx.core.app.NotificationCompat
                    .Builder(context, channelId)
                    .setSmallIcon(com.droidisland.app.R.drawable.ic_notification_island)
                    .setContentTitle("Battery reached $levelPercent%")
                    .setContentText("Unplug charger to protect battery health")
                    .setPriority(androidx.core.app.NotificationCompat.PRIORITY_HIGH)
                    .setAutoCancel(true)
                    .build()
            if (!PermissionHelper.canPostNotifications(context, channelId)) return@runCatching
            nm.notify(4902, notif)
        }
    }

    private companion object {
        private const val KEY_BAT_LOW_POWER = "bat_low_power"
        private const val KEY_BAT_AUTO_LP_ENABLED = "bat_auto_lp_enabled"
        private const val KEY_BAT_AUTO_LP_THRESHOLD = "bat_auto_lp_threshold"
        private const val KEY_BAT_BRIGHT_RED_ENABLED = "bat_bright_red_enabled"
        private const val KEY_BAT_BRIGHT_RED_THRESHOLD = "bat_bright_red_threshold"
        private const val KEY_BAT_BRIGHT_RED_PCT = "bat_bright_red_pct"
        private const val KEY_BAT_PIXEL_GRID_ENABLED = "bat_pixel_grid_enabled"
        private const val KEY_BAT_PIXEL_GRID_SPACING = "bat_pixel_grid_spacing"
        private const val KEY_BAT_SHORT_TIMEOUT = "bat_short_timeout"
        private const val KEY_BAT_DISABLE_AOD = "bat_disable_aod"
        private const val KEY_BAT_DISABLE_ANIMS = "bat_disable_anims"
        private const val KEY_BAT_DARK_MODE = "bat_dark_mode"
        private const val KEY_BAT_RESTRICT_SYNC = "bat_restrict_sync"
        private const val KEY_BAT_CHARGE_LIMIT_ENABLED = "bat_charge_limit_enabled"
        private const val KEY_BAT_CHARGE_LIMIT_PCT = "bat_charge_limit_pct"
        private const val KEY_BAT_CHARGE_LIMIT_SOUND = "bat_charge_limit_sound"
    }
}
