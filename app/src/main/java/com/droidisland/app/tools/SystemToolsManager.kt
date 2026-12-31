package com.droidisland.app.tools

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.annotation.StringRes
import com.droidisland.app.R
import com.droidisland.app.island.IslandStateManager
import com.droidisland.app.permissions.PermissionHelper
import com.droidisland.app.util.LiteralShellCommand
import com.droidisland.app.util.ShizukuHelper
import com.droidisland.app.util.isShellPackageName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import kotlin.math.roundToInt

enum class RoutineThemeAction(
    @StringRes val displayNameRes: Int,
) {
    NO_CHANGE(R.string.routine_theme_no_change),
    DARK(R.string.routine_theme_dark),
    LIGHT(R.string.routine_theme_light),
}

data class BrightnessThemeRoutine(
    val id: String =
        java.util.UUID
            .randomUUID()
            .toString(),
    val name: String = "Routine",
    val enabled: Boolean = true,
    val startHour: Int = 22,
    val startMinute: Int = 0,
    val endHour: Int = 7,
    val endMinute: Int = 0,
    val brightnessPercent: Int = 20, // 0..100
    val themeAction: RoutineThemeAction = RoutineThemeAction.DARK,
    val restoreBrightnessPercent: Int = 65,
    val restoreThemeAction: RoutineThemeAction = RoutineThemeAction.LIGHT,
)

data class NightLightConfig(
    val isCurrentlyOn: Boolean? = null,
    val intensityPercent: Int = 50, // 0..100 (warmth)
    val scheduleEnabled: Boolean = false,
    val startHour: Int = 22,
    val startMinute: Int = 0,
    val endHour: Int = 7,
    val endMinute: Int = 0,
    val turnOnForAppsEnabled: Boolean = false,
    val triggerApps: Set<String> = emptySet(),
)

data class PerAppVolumeRule(
    val packageName: String,
    val appLabel: String,
    val volumePercent: Int, // 0..100
    val enabled: Boolean = true,
)

data class SoundToolsConfig(
    val perAppVolumeEnabled: Boolean = false,
    val fasterVolumeSwitching: Boolean = false,
    val fasterVolumeStepSize: Int = 2, // 2x or 3x steps per volume key press
    val disableSafeVolumeWarning: Boolean = false,
)

enum class ScreenTintPreset(
    @StringRes val displayNameRes: Int,
    val colorArgb: Long,
) {
    WARM(R.string.tint_warm, 0xFFFF8C24L),
    SEPIA(R.string.tint_sepia, 0xFFD4A373L),
    RED_NIGHT(R.string.tint_red_night, 0xFFFF1E1EL),
    DIM_SLATE(R.string.tint_dim, 0xFF0A1020L),
}

data class ScreenTintConfig(
    val enabled: Boolean = false,
    val preset: ScreenTintPreset = ScreenTintPreset.WARM,
    val intensityPercent: Int = 35,
)

data class ShakeFlashlightConfig(
    val enabled: Boolean = false,
    val sensitivity: Int = 55,
    val onlyWhenScreenOn: Boolean = false,
)

data class DuoStatusConfig(
    val sizeDp: Int = 34,
    val xOffsetDp: Int = 12,
    val yOffsetDp: Int = 6,
    val showBatteryNumber: Boolean = true,
    val showNetworkIcon: Boolean = true,
    val showSignalDots: Boolean = true,
)

class SystemToolsManager private constructor(
    private val context: Context,
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("droidtools_system_tools_prefs", Context.MODE_PRIVATE)
    private val notificationHistoryStore = NotificationHistoryStore(
        prefs,
        context.getSharedPreferences("private_notification_history", Context.MODE_PRIVATE),
    )
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    private val routineStorage = AutomationRuleStorage(
        read = { prefs.getString(KEY_BRIGHTNESS_ROUTINES, null)?.let(::decodeBrightnessRoutines).orEmpty() },
        write = { prefs.edit().putString(KEY_BRIGHTNESS_ROUTINES, serializeRoutines(it)).apply() },
    )
    internal val brightnessRoutines = routineStorage.rules

    private val _nightLightConfig = MutableStateFlow(NightLightConfig())
    val nightLightConfig: StateFlow<NightLightConfig> = _nightLightConfig.asStateFlow()

    private val volumeRuleStorage = AutomationRuleStorage(
        read = { prefs.getString(KEY_PER_APP_VOLUMES, null)?.let(::decodePerAppVolumeRules).orEmpty() },
        write = { prefs.edit().putString(KEY_PER_APP_VOLUMES, serializeVolumeRules(it)).apply() },
    )
    internal val perAppVolumeRules = volumeRuleStorage.rules

    private val _soundConfig = MutableStateFlow(SoundToolsConfig())
    val soundConfig: StateFlow<SoundToolsConfig> = _soundConfig.asStateFlow()

    val batteryPowerConfig: StateFlow<BatteryPowerConfig> get() = batteryPowerRuntime.batteryPowerConfig
    internal val batteryControlStatus get() = batteryPowerRuntime.batteryControlStatus

    private val notificationLightingRuntime = NotificationLightingRuntime(context, prefs, scope)
    val notificationLightingConfig: StateFlow<NotificationLightingConfig> = notificationLightingRuntime.notificationLightingConfig
    val activeLightingEvent: StateFlow<ActiveLightingEvent?> = notificationLightingRuntime.activeLightingEvent

    private val _statusBarHidden = MutableStateFlow(ShizukuHelper.isSystemStatusBarIconsHidden(context))
    val statusBarHidden: StateFlow<Boolean?> = _statusBarHidden.asStateFlow()

    private val _duoStatusEnabled = MutableStateFlow(prefs.getBoolean(KEY_DUO_STATUS_ENABLED, false))
    val duoStatusEnabled: StateFlow<Boolean> = _duoStatusEnabled.asStateFlow()

    private val _duoStatusConfig =
        MutableStateFlow(
            DuoStatusConfig(
                sizeDp = prefs.getInt(KEY_DUO_STATUS_SIZE_DP, 34).coerceIn(22, 56),
                xOffsetDp = prefs.getInt(KEY_DUO_STATUS_X_DP, 12).coerceIn(0, 64),
                yOffsetDp = prefs.getInt(KEY_DUO_STATUS_Y_DP, 6).coerceIn(0, 48),
                showBatteryNumber = prefs.getBoolean(KEY_DUO_SHOW_BATTERY_NUMBER, true),
                showNetworkIcon = prefs.getBoolean(KEY_DUO_SHOW_NETWORK_ICON, true),
                showSignalDots = prefs.getBoolean(KEY_DUO_SHOW_SIGNAL_DOTS, true),
            ),
        )
    val duoStatusConfig: StateFlow<DuoStatusConfig> = _duoStatusConfig.asStateFlow()

    private val _screenTintConfig = MutableStateFlow(ScreenTintConfig())
    val screenTintConfig: StateFlow<ScreenTintConfig> = _screenTintConfig.asStateFlow()

    private val _shakeFlashlightConfig = MutableStateFlow(ShakeFlashlightConfig())
    val shakeFlashlightConfig: StateFlow<ShakeFlashlightConfig> = _shakeFlashlightConfig.asStateFlow()

    val notificationFilterConfig: StateFlow<NotificationFilterConfig> = notificationHistoryStore.notificationFilterConfig
    val notificationHistory: StateFlow<List<NotificationHistoryEntry>> = notificationHistoryStore.notificationHistory
    internal val notificationHistoryAvailability = notificationHistoryStore.historyAvailability

    private val brightnessPlatform = BrightnessPlatform(context, ::canWriteSystemSettings)
    private val alwaysOnDisplayPlatform = AlwaysOnDisplayPlatform(context, ::canWriteSystemSettings)
    private val routineBrightness = BrightnessRoutineOwnership()
    private val brightnessHandler = Handler(Looper.getMainLooper())
    private var routineBrightnessPending = false
    private var manualBrightnessPending = false
    private var routineDemand: BrightnessRoutineDemand? = null
    private val batteryPowerRuntime = BatteryPowerRuntime(
        context, prefs, ::canWriteSystemSettings, brightnessPlatform, ::routineBlocksBattery, alwaysOnDisplayPlatform,
    )

    private fun routineBlocksBattery(): Boolean =
        routineBrightnessPending || manualBrightnessPending ||
            routineBrightness.hasOwnership || routineBrightness.suppressesAutomation

    private fun onBrightnessMain(action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) action() else brightnessHandler.post { action() }
    }

    // Night-light automation and manual commands share one main-thread coordinator.
    private val nightLightHandler = Handler(Looper.getMainLooper())
    private val nightLightActivationOwner = NightLightOwnership<Int>()
    private val nightLightTemperatureOwner = NightLightOwnership<Int>()
    private var nightLightForegroundPackage: String? = null
    private var nightLightWritePending = false
    private val nightLightManualRequests = ArrayDeque<NightLightManualRequest>()

    private data class NightLightManualRequest(
        val key: String,
        val value: Int,
        val onResult: (Boolean) -> Unit,
    )

    private val perAppVolumeOwnership = PerAppVolumeOwnership()
    private var perAppVolumeForegroundPackage: String? = null
    private var perAppVolumeMasterRevision = 0L

    init {
        loadFromPrefs()
    }

    private fun loadFromPrefs() {
        // Load Brightness Routines
        routineStorage.retryRead()

        // Load Night Light Config
        val nlEnabled = getSystemNightDisplayState()
        val nlIntensity = prefs.getInt(KEY_NL_INTENSITY, 50)
        val nlSched = prefs.getBoolean(KEY_NL_SCHEDULE_ENABLED, false)
        val nlStartH = prefs.getInt(KEY_NL_START_H, 22)
        val nlStartM = prefs.getInt(KEY_NL_START_M, 0)
        val nlEndH = prefs.getInt(KEY_NL_END_H, 7)
        val nlEndM = prefs.getInt(KEY_NL_END_M, 0)
        val nlAppsEnabled = prefs.getBoolean(KEY_NL_APPS_ENABLED, false)
        val nlApps = prefs.getStringSet(KEY_NL_APPS_SET, emptySet()) ?: emptySet()
        _nightLightConfig.value =
            NightLightConfig(
                isCurrentlyOn = nlEnabled,
                intensityPercent = nlIntensity,
                scheduleEnabled = nlSched,
                startHour = nlStartH,
                startMinute = nlStartM,
                endHour = nlEndH,
                endMinute = nlEndM,
                turnOnForAppsEnabled = nlAppsEnabled,
                triggerApps = nlApps,
            )

        // Load Per-App Volume Rules
        volumeRuleStorage.retryRead()

        // Load Sound Config
        _soundConfig.value =
            SoundToolsConfig(
                perAppVolumeEnabled = prefs.getBoolean(KEY_PER_APP_VOL_ENABLED, false),
                fasterVolumeSwitching = prefs.getBoolean(KEY_FASTER_VOL_SWITCHING, false),
                fasterVolumeStepSize = prefs.getInt(KEY_FASTER_VOL_STEP, 2),
                disableSafeVolumeWarning = prefs.getBoolean(KEY_DISABLE_SAFE_VOL, false),
            )

        batteryPowerRuntime.loadFromPrefs()

        notificationLightingRuntime.loadFromPrefs()

        // Load Screen Tint Config
        val tintPreset =
            runCatching {
                ScreenTintPreset.valueOf(
                    prefs.getString(KEY_TINT_PRESET, ScreenTintPreset.WARM.name) ?: ScreenTintPreset.WARM.name,
                )
            }.getOrDefault(ScreenTintPreset.WARM)
        _screenTintConfig.value =
            ScreenTintConfig(
                enabled = prefs.getBoolean(KEY_TINT_ENABLED, false),
                preset = tintPreset,
                intensityPercent = prefs.getInt(KEY_TINT_INTENSITY, 35).coerceIn(5, 75),
            )

        // Load Shake Flashlight Config
        _shakeFlashlightConfig.value =
            ShakeFlashlightConfig(
                enabled = prefs.getBoolean(KEY_SHAKE_FLASHLIGHT_ENABLED, false),
                sensitivity = prefs.getInt(KEY_SHAKE_FLASHLIGHT_SENSITIVITY, 55).coerceIn(10, 100),
                onlyWhenScreenOn = prefs.getBoolean(KEY_SHAKE_FLASHLIGHT_SCREEN_ON, false),
            )

        notificationHistoryStore.loadFromPrefs()
    }

    /** Null hides history without erasing permitted records during transient settings I/O failure. */
    fun setNotificationHistoryPolicy(blockedPackages: Set<String>?) =
        notificationHistoryStore.setNotificationHistoryPolicy(blockedPackages)

    // =========================================================================
    // DISPLAY SETTINGS HELPERS
    // =========================================================================

    fun canWriteSystemSettings(): Boolean =
        Settings.System.canWrite(context)

    fun hasPrivilegedAccess(): Boolean =
        ShizukuHelper.hasWriteSecureSettings(context) ||
            (ShizukuHelper.isShizukuAvailable() && ShizukuHelper.hasShizukuPermission())

    fun getCurrentBrightnessPercent(): Int? =
        observedBrightnessPercent(runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        }.getOrNull())

    /** All manual writers acquire the same main-thread reservation before releasing automatic owners. */
    private fun beginManualBrightness(): Boolean {
        if (!manualBrightnessMayStart(manualBrightnessPending, routineBrightnessPending, batteryPowerRuntime.canAcceptManualBrightness())) {
            return false
        }
        manualBrightnessPending = true
        // If a known lease cannot be durably relinquished, a later restart could restore over the manual value.
        if (!batteryPowerRuntime.yieldBrightnessToManual()) {
            manualBrightnessPending = false
            return false
        }
        routineDemand = activeBrightnessDemand()
        routineBrightness.yieldToManual(routineDemand)
        return true
    }

    private fun finishManualBrightness() {
        // A demand may have started while the serialized manual write was pending.
        // Yield that demand as well before releasing the reservation.
        routineDemand = activeBrightnessDemand()
        routineBrightness.yieldToManual(routineDemand)
        batteryPowerRuntime.yieldBrightnessToManual()
        manualBrightnessPending = false
        if (!routineBlocksBattery()) batteryPowerRuntime.reconcileBrightnessAfterRoutine()
    }

    fun setSystemBrightnessPercent(percent: Int, onResult: (Boolean) -> Unit = {}) {
        onBrightnessMain {
            if (!beginManualBrightness()) {
                onResult(false)
            } else {
                brightnessPlatform.write(manualBrightnessSetting(percent), null) { confirmed ->
                    finishManualBrightness()
                    onResult(confirmed)
                }
            }
        }
    }

    internal suspend fun requestDirectBrightness(request: DirectBrightnessRequest): BrightnessRequestOutcome =
        suspendCancellableCoroutine { continuation ->
            onBrightnessMain {
                if (!continuation.isActive) return@onBrightnessMain
                val plan = directBrightnessPlan(request, brightnessPlatform.read())
                if (plan == null || !runCatching { canWriteSystemSettings() }.getOrDefault(false) || !beginManualBrightness()) {
                    if (continuation.isActive) continuation.resume(BrightnessRequestOutcome.REJECTED)
                    return@onBrightnessMain
                }
                // Cancellation cannot release the reservation before the serialized writer has finished.
                // Otherwise a battery/routine lease could race a request already being accepted.
                try {
                    brightnessPlatform.writeDirect(plan, stillRequested = { continuation.isActive }) { outcome ->
                        finishManualBrightness()
                        if (continuation.isActive) continuation.resume(outcome)
                    }
                } catch (_: Exception) {
                    finishManualBrightness()
                    if (continuation.isActive) continuation.resume(BrightnessRequestOutcome.REJECTED)
                }
            }
        }

    fun isDarkModeActive(ctx: Context = context): Boolean {
        return try {
            val nightMask = ctx.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK
            if (nightMask == android.content.res.Configuration.UI_MODE_NIGHT_YES) return true
            if (nightMask == android.content.res.Configuration.UI_MODE_NIGHT_NO) return false
            val uiModeManager = ctx.getSystemService(Context.UI_MODE_SERVICE) as? android.app.UiModeManager
            if (uiModeManager != null) {
                return uiModeManager.nightMode == android.app.UiModeManager.MODE_NIGHT_YES
            }
            Settings.Secure.getInt(ctx.contentResolver, "ui_night_mode", 1) == 2
        } catch (_: Throwable) {
            false
        }
    }

    fun setDarkMode(dark: Boolean, onResult: (Boolean) -> Unit = {}) =
        batteryPowerRuntime.setDarkMode(dark, onResult)

    fun getSystemNightDisplayState(): Boolean? = observedNightLightActivation(readNightLightSetting(NIGHT_LIGHT_ACTIVATED))

    private fun readNightLightSetting(key: String): Int? =
        runCatching { Settings.Secure.getInt(context.contentResolver, key) }.getOrNull()?.takeIf {
            if (key == NIGHT_LIGHT_ACTIVATED) it in 0..1 else it > 0
        }

    private fun onNightLightMain(action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action()
        } else {
            nightLightHandler.post { action() }
        }
    }

    private fun nightLightDemand(): NightLightDemand {
        val config = _nightLightConfig.value
        val now = Calendar.getInstance()
        val nowMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        // A permission/lock change may arrive before another accessibility window event.
        if (!foregroundObservationAllowed()) {
            nightLightForegroundPackage = null
        }
        return NightLightDemand(
            schedule = config.scheduleEnabled &&
                isTimeInWindow(nowMinutes, config.startHour * 60 + config.startMinute, config.endHour * 60 + config.endMinute),
            app = config.turnOnForAppsEnabled && nightLightForegroundPackage?.let { it in config.triggerApps } == true,
        )
    }

    private fun refreshObservedNightLight(): Int? {
        val observed = readNightLightSetting(NIGHT_LIGHT_ACTIVATED)
        _nightLightConfig.value = _nightLightConfig.value.copy(isCurrentlyOn = observedNightLightActivation(observed))
        return observed
    }

    private fun writeNightLightSetting(
        key: String,
        value: Int,
        onResult: (Boolean) -> Unit,
    ) {
        // Only the two fixed setting keys can reach the authorized shell fallback.
        require(key == NIGHT_LIGHT_ACTIVATED || key == NIGHT_LIGHT_TEMPERATURE)
        val resolver = context.contentResolver
        ShizukuHelper.executeVerifiedSettingWrite(
            directWrite = { ShizukuHelper.hasWriteSecureSettings(context) && Settings.Secure.putInt(resolver, key, value) },
            fallbackCommand = LiteralShellCommand.of("settings", "put", "secure", key, value.toString()),
            readBackMatches = { readNightLightSetting(key) == value },
            onResult = onResult,
        )
    }

    internal fun refreshNightLightObservation() = onNightLightMain { refreshObservedNightLight() }

    internal fun reconcileNightLight() {
        onNightLightMain { pumpNightLight() }
    }

    private fun pumpNightLight(allowAutomatic: Boolean = true) {
        val demand = nightLightDemand()
        val actualActivation = refreshObservedNightLight()
        if (nightLightWritePending) return

        val manual = nightLightManualRequests.removeFirstOrNull()
        if (manual != null) {
            // The user's command relinquishes ownership of the specific value it changes.
            // While activation is manually overridden, do not acquire/change automatic warmth.
            if (manual.key == NIGHT_LIGHT_ACTIVATED) {
                nightLightActivationOwner.yieldToManual(demand)
            } else {
                nightLightTemperatureOwner.yieldToManual(demand)
            }
            nightLightWritePending = true
            writeNightLightSetting(manual.key, manual.value) { confirmed ->
                nightLightWritePending = false
                refreshObservedNightLight()
                manual.onResult(confirmed)
                pumpNightLight(allowAutomatic = confirmed)
            }
            return
        }

        if (!allowAutomatic) return
        val targetActivation = nightLightActivationOwner.plan(demand, 1, actualActivation)
        val actualTemperature = readNightLightSetting(NIGHT_LIGHT_TEMPERATURE)
        val targetTemperature =
            if (demand.active && (nightLightActivationOwner.hasYielded || actualActivation == null)) {
                null
            } else {
                nightLightTemperatureOwner.plan(
                    demand,
                    nightLightTemperatureForPercent(_nightLightConfig.value.intensityPercent),
                    actualTemperature,
                )
            }
        // Do not request elevated privileges or claim application if permission was revoked.
        if (!hasPrivilegedAccess()) return
        val key: String
        val target: Int
        val owner: NightLightOwnership<Int>
        when {
            targetActivation != null -> {
                key = NIGHT_LIGHT_ACTIVATED
                target = targetActivation
                owner = nightLightActivationOwner
            }

            targetTemperature != null -> {
                key = NIGHT_LIGHT_TEMPERATURE
                target = targetTemperature
                owner = nightLightTemperatureOwner
            }

            else -> return
        }

        nightLightWritePending = true
        writeNightLightSetting(key, target) { confirmed ->
            owner.complete(target, confirmed)
            nightLightWritePending = false
            refreshObservedNightLight()
            // Retry failed writes on the next real policy event, not in an immediate loop.
            pumpNightLight(allowAutomatic = confirmed)
        }
    }

    fun setNightLightActivated(
        enabled: Boolean,
        onResult: (Boolean) -> Unit = {},
    ) {
        onNightLightMain {
            nightLightManualRequests += NightLightManualRequest(NIGHT_LIGHT_ACTIVATED, if (enabled) 1 else 0, onResult)
            pumpNightLight()
        }
    }

    fun setNightLightIntensity(
        percent: Int,
        onResult: (Boolean) -> Unit = {},
    ) {
        val clamped = percent.coerceIn(0, 100)
        onNightLightMain {
            nightLightManualRequests +=
                NightLightManualRequest(NIGHT_LIGHT_TEMPERATURE, nightLightTemperatureForPercent(clamped)) { confirmed ->
                    if (confirmed) {
                        _nightLightConfig.value = _nightLightConfig.value.copy(intensityPercent = clamped)
                        prefs.edit().putInt(KEY_NL_INTENSITY, clamped).apply()
                    }
                    onResult(confirmed)
                }
            pumpNightLight()
        }
    }

    fun updateNightLightConfig(update: (NightLightConfig) -> NightLightConfig) {
        onNightLightMain {
            val updated = update(_nightLightConfig.value)
            _nightLightConfig.value = updated
            prefs
                .edit()
                .putInt(KEY_NL_INTENSITY, updated.intensityPercent)
                .putBoolean(KEY_NL_SCHEDULE_ENABLED, updated.scheduleEnabled)
                .putInt(KEY_NL_START_H, updated.startHour)
                .putInt(KEY_NL_START_M, updated.startMinute)
                .putInt(KEY_NL_END_H, updated.endHour)
                .putInt(KEY_NL_END_M, updated.endMinute)
                .putBoolean(KEY_NL_APPS_ENABLED, updated.turnOnForAppsEnabled)
                .putStringSet(KEY_NL_APPS_SET, updated.triggerApps)
                .apply()
            checkSchedulesNow()
        }
    }

    fun isAlwaysOnDisplayEnabled(): Boolean? = alwaysOnDisplayPlatform.read()

    fun setAlwaysOnDisplay(
        enabled: Boolean,
        onResult: (Boolean) -> Unit = {},
    ) {
        alwaysOnDisplayPlatform.write(enabled) { confirmed ->
            batteryPowerRuntime.refreshBatteryControlStatus()
            onResult(confirmed)
        }
    }

    val timeoutStepsMs =
        listOf(
            15_000, // 15s
            30_000, // 30s
            60_000, // 1m
            120_000, // 2m
            300_000, // 5m
            600_000, // 10m
            900_000, // 15m
            1_800_000, // 30m
        )

    fun formatTimeoutStep(ms: Int): String =
        when {
            ms % 1000 != 0 -> "${ms}ms"
            ms % 60_000 != 0 -> "${ms / 1000}s"
            else -> "${ms / 60_000}m"
        }

    fun getCurrentScreenTimeoutMs(): Int? =
        observedScreenTimeout(runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT)
        }.getOrNull())

    fun getCurrentScreenTimeoutIndex(): Int? = closestTimeoutIndex(timeoutStepsMs, getCurrentScreenTimeoutMs())

    fun setScreenTimeoutByIndex(
        index: Int,
        onResult: (Boolean) -> Unit = {},
    ) {
        val ms = timeoutValueAtIndex(timeoutStepsMs, index)
        if (ms == null) {
            onResult(false)
            return
        }
        setScreenTimeoutMs(ms, onResult)
    }

    private fun setScreenTimeoutMs(timeoutMs: Int, onResult: (Boolean) -> Unit) {
        val resolver = context.contentResolver
        ShizukuHelper.executeVerifiedSettingWrite(
            directWrite = { canWriteSystemSettings() && Settings.System.putInt(resolver, Settings.System.SCREEN_OFF_TIMEOUT, timeoutMs) },
            fallbackCommand = LiteralShellCommand.of("settings", "put", "system", "screen_off_timeout", timeoutMs.toString()),
            readBackMatches = { Settings.System.getInt(resolver, Settings.System.SCREEN_OFF_TIMEOUT) == timeoutMs },
            onResult = onResult,
        )
    }

    internal fun readAnimationScale(setting: AnimationScaleSetting): Float? =
        observedAnimationScale(runCatching {
            Settings.Global.getFloat(context.contentResolver, setting.platformKey)
        }.getOrNull())

    /** The returned value is the normalized, confirmed value; null means not confirmed. */
    internal fun setAnimationScale(
        setting: AnimationScaleSetting,
        scale: Float,
        onResult: (Float?) -> Unit,
    ) {
        val formatted = requestedAnimationScale(scale)
        if (formatted == null) {
            onResult(null)
            return
        }
        val key = setting.platformKey
        val resolver = context.contentResolver
        ShizukuHelper.executeVerifiedSettingWrite(
            directWrite = { ShizukuHelper.hasWriteSecureSettings(context) && Settings.Global.putFloat(resolver, key, formatted) },
            fallbackCommand = LiteralShellCommand.of("settings", "put", "global", key, formatted.toString()),
            readBackMatches = { Settings.Global.getFloat(resolver, key) == formatted },
            onResult = { confirmed -> onResult(formatted.takeIf { confirmed }) },
        )
    }

    fun isStatusBarHidden(): Boolean? = ShizukuHelper.isSystemStatusBarIconsHidden(context)

    /** Explicitly synchronize observers with the latest platform observation. */
    fun refreshStatusBarHidden() {
        _statusBarHidden.value = isStatusBarHidden()
    }

    fun setStatusBarHidden(
        hidden: Boolean,
        onResult: (Boolean) -> Unit = {},
    ) {
        ShizukuHelper.setSystemStatusBarIconsHidden(
            context = context,
            hidden = hidden,
            keepClockVisible = _duoStatusEnabled.value,
        ) { confirmed ->
            refreshStatusBarHidden()
            onResult(confirmed)
        }
    }

    fun setDuoStatusEnabled(
        enabled: Boolean,
        onResult: (Boolean) -> Unit = {},
    ) {
        fun update() {
            _duoStatusEnabled.value = enabled
            prefs.edit().putBoolean(KEY_DUO_STATUS_ENABLED, enabled).apply()
        }
        refreshStatusBarHidden()
        when (_statusBarHidden.value) {
            true -> ShizukuHelper.setSystemStatusBarIconsHidden(
                context = context,
                hidden = true,
                keepClockVisible = enabled,
            ) { confirmed ->
                refreshStatusBarHidden()
                if (confirmed) update()
                onResult(confirmed)
            }
            false -> {
                update()
                onResult(true)
            }
            null -> onResult(false)
        }
    }

    fun updateDuoStatusConfig(config: DuoStatusConfig) {
        val clamped =
            DuoStatusConfig(
                sizeDp = config.sizeDp.coerceIn(22, 56),
                xOffsetDp = config.xOffsetDp.coerceIn(0, 64),
                yOffsetDp = config.yOffsetDp.coerceIn(0, 48),
                showBatteryNumber = config.showBatteryNumber,
                showNetworkIcon = config.showNetworkIcon,
                showSignalDots = config.showSignalDots,
            )
        _duoStatusConfig.value = clamped
        prefs
            .edit()
            .putInt(KEY_DUO_STATUS_SIZE_DP, clamped.sizeDp)
            .putInt(KEY_DUO_STATUS_X_DP, clamped.xOffsetDp)
            .putInt(KEY_DUO_STATUS_Y_DP, clamped.yOffsetDp)
            .putBoolean(KEY_DUO_SHOW_BATTERY_NUMBER, clamped.showBatteryNumber)
            .putBoolean(KEY_DUO_SHOW_NETWORK_ICON, clamped.showNetworkIcon)
            .putBoolean(KEY_DUO_SHOW_SIGNAL_DOTS, clamped.showSignalDots)
            .apply()
    }

    // =========================================================================
    // ROUTINES MANAGEMENT & EVALUATION
    // =========================================================================

    fun retryBrightnessRoutinesRead(): Boolean =
        routineStorage.retryRead().also { checkSchedulesNow() }

    fun saveBrightnessRoutine(routine: BrightnessThemeRoutine): Boolean =
        routineStorage.update { list ->
            val idx = list.indexOfFirst { it.id == routine.id }
            if (idx < 0) list + routine else list.toMutableList().apply { set(idx, routine) }
        }.also { checkSchedulesNow() }

    fun deleteBrightnessRoutine(id: String): Boolean =
        routineStorage.update { list -> list.filter { it.id != id } }.also { checkSchedulesNow() }

    fun runBrightnessRoutineNow(
        routine: BrightnessThemeRoutine,
        onResult: (Boolean) -> Unit = {},
    ) {
        if (routineStorage.rules.value?.contains(routine) != true) {
            onResult(false)
            return
        }
        setSystemBrightnessPercent(routine.brightnessPercent, onResult)
    }

    fun checkSchedulesNow() {
        onBrightnessMain { reconcileRoutineBrightness() }
        // A schedule tick and foreground change reconcile the same ownership policy.
        reconcileNightLight()
    }

    private fun activeBrightnessDemand(): BrightnessRoutineDemand? {
        val cal = Calendar.getInstance()
        val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        return routineStorage.rules.value?.firstOrNull { rule ->
            rule.enabled && isTimeInWindow(nowMinutes, rule.startHour * 60 + rule.startMinute, rule.endHour * 60 + rule.endMinute)
        }?.let { rule ->
            BrightnessRoutineDemand(
                rule.id, manualBrightnessSetting(rule.brightnessPercent), manualBrightnessSetting(rule.restoreBrightnessPercent),
            )
        }
    }

    private fun reconcileRoutineBrightness() {
        routineDemand = activeBrightnessDemand()
        if (manualBrightnessPending || routineBrightnessPending) return
        val wasBlocking = routineBlocksBattery()
        if (!routineMayWrite(batteryPowerRuntime.blocksRoutineBrightness(), wasBlocking)) return
        val hadYielded = routineBrightness.suppressesAutomation
        val hadOwner = routineBrightness.hasOwnership
        val write = routineBrightness.plan(routineDemand, brightnessPlatform.read())
        if ((!hadYielded && routineBrightness.suppressesAutomation) ||
            (hadOwner && !routineBrightness.hasOwnership && write == null)
        ) {
            batteryPowerRuntime.yieldBrightnessToManual()
        }
        if (write == null) {
            if (wasBlocking && !routineBlocksBattery()) batteryPowerRuntime.reconcileBrightnessAfterRoutine()
            return
        }
        routineBrightnessPending = true
        brightnessPlatform.write(write.target, write.observed) { confirmed ->
            routineBrightnessPending = false
            val observedAfter = brightnessPlatform.read()
            routineBrightness.complete(write, confirmed, observedAfter)
            if (routineBrightness.suppressesAutomation ||
                (!confirmed && observedAfter != write.observed) ||
                (confirmed && observedAfter != write.target)
            ) {
                batteryPowerRuntime.yieldBrightnessToManual()
            }
            if (!routineBlocksBattery()) batteryPowerRuntime.reconcileBrightnessAfterRoutine()
            // A changed demand will be reconsidered by the next schedule tick. A rejected
            // write cannot spin immediately, and a released owner cannot race battery acquisition.
        }
    }

    private fun isTimeInWindow(
        nowMin: Int,
        startMin: Int,
        endMin: Int,
    ): Boolean =
        if (startMin <= endMin) {
            nowMin in startMin until endMin
        } else {
            // Crosses midnight (e.g. 22:00 to 07:00)
            nowMin >= startMin || nowMin < endMin
        }

    // =========================================================================
    // FOREGROUND APP INTERCEPTION (NIGHT LIGHT & PER-APP VOLUME)
    // =========================================================================

    private fun foregroundObservationAllowed(): Boolean =
        runCatching { PermissionHelper.isAccessibilityGranted(context) }.getOrDefault(false) &&
            !IslandStateManager.isDeviceLocked.value &&
            com.droidisland.app.service.observeDeviceVisibility(context).unlocked

    /** Null denotes an explicit loss of the producer's observation (lock, disconnect or no current window). */
    fun onForegroundAppChanged(packageName: String?) {
        val authorizedPackage = packageName.takeIf { foregroundObservationAllowed() }
        onNightLightMain {
            nightLightForegroundPackage = retainForegroundObservation(
                nightLightForegroundPackage, authorizedPackage.takeIf { foregroundObservationAllowed() }, context.packageName,
            )
            pumpNightLight()
        }
        synchronized(perAppVolumeOwnership) {
            val observation = authorizedPackage.takeIf { foregroundObservationAllowed() }
            val previousPackage = perAppVolumeForegroundPackage
            val nextPackage = retainForegroundObservation(previousPackage, observation, context.packageName)
            perAppVolumeForegroundPackage = nextPackage
            // Preserve transient system UI behavior; absence always reconciles a release.
            if (observation != null && isTransientForeground(observation, context.packageName)) return
            reconcilePerAppVolume()
            // Keep the existing per-package PLAY_AUDIO rule separate from the shared media stream.
            if (nextPackage != null && previousPackage != nextPackage && _soundConfig.value.perAppVolumeEnabled) {
                val rule = volumeRuleStorage.rules.value?.firstOrNull { it.packageName == nextPackage && it.enabled }
                if (rule != null) applyAppVolumePermission(rule)
            }
        }
    }

    /** Caller holds perAppVolumeOwnership; the shared stream is only restored while we own its observed value. */
    private fun reconcilePerAppVolume() {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        if (!foregroundObservationAllowed()) perAppVolumeForegroundPackage = null
        val target = activeVolumeRule()?.let {
            val maxVol = runCatching { am.getStreamMaxVolume(AudioManager.STREAM_MUSIC) }.getOrNull()
                ?.takeIf { it > 0 } ?: return
            ((it.volumePercent.coerceIn(0, 100) / 100f) * maxVol).roundToInt().coerceIn(0, maxVol)
        }
        val observed = runCatching { am.getStreamVolume(AudioManager.STREAM_MUSIC) }.getOrNull()
        perAppVolumeOwnership.reconcile(target, observed) { requested ->
            runCatching {
                am.setStreamVolume(AudioManager.STREAM_MUSIC, requested, 0)
                am.getStreamVolume(AudioManager.STREAM_MUSIC) == requested
            }.getOrDefault(false)
        }
        // Do not queue a second shell write to the shared stream: it could arrive after release or a user adjustment.
    }

    /** Caller holds the ownership lock. */
    private fun activeVolumeRule(): PerAppVolumeRule? =
        if (_soundConfig.value.perAppVolumeEnabled) {
            volumeRuleStorage.rules.value?.firstOrNull { it.packageName == perAppVolumeForegroundPackage && it.enabled }
        } else {
            null
        }

    internal fun requestMediaVolumePercent(percent: Int): MediaVolumeRequestOutcome =
        requestMediaVolume(showUi = true) { min, max ->
            ((percent.coerceIn(0, 100).toLong() * max) / 100).toInt().coerceIn(min, max)
        }

    internal fun requestMediaVolumeStep(step: Int): MediaVolumeRequestOutcome =
        requestMediaVolume(showUi = false) { min, max -> step.coerceIn(min, max) }

    /** Serialize direct media writes with automatic ownership; relinquish before any possibly effective write. */
    private fun requestMediaVolume(showUi: Boolean, targetFor: (Int, Int) -> Int): MediaVolumeRequestOutcome =
        synchronized(perAppVolumeOwnership) {
            val am = context.getSystemService(AudioManager::class.java) ?: return@synchronized MediaVolumeRequestOutcome.REJECTED
            val observed = runCatching {
                if (am.isVolumeFixed) return@synchronized MediaVolumeRequestOutcome.REJECTED
                Triple(
                    am.getStreamVolume(AudioManager.STREAM_MUSIC),
                    am.getStreamMinVolume(AudioManager.STREAM_MUSIC),
                    am.getStreamMaxVolume(AudioManager.STREAM_MUSIC),
                )
            }.getOrNull() ?: return@synchronized MediaVolumeRequestOutcome.REJECTED
            val (value, min, max) = observed
            if (max <= min || value !in min..max) return@synchronized MediaVolumeRequestOutcome.REJECTED
            val target = targetFor(min, max)
            // A direct request for exactly the current automatic value is still an explicit override.
            perAppVolumeOwnership.yieldToManual(activeVolumeRule() != null)
            val accepted = runCatching {
                if (value != target || showUi) {
                    am.setStreamVolume(AudioManager.STREAM_MUSIC, target, if (showUi) AudioManager.FLAG_SHOW_UI else 0)
                }
            }.isSuccess
            if (!accepted) return@synchronized MediaVolumeRequestOutcome.REJECTED
            val confirmed = runCatching { am.getStreamVolume(AudioManager.STREAM_MUSIC) == target }.getOrDefault(false)
            if (confirmed) MediaVolumeRequestOutcome.CONFIRMED else MediaVolumeRequestOutcome.UNVERIFIED
        }

    /** Keep this pre-existing explicit effect gated by the master both at enqueue and dispatch. */
    private fun applyAppVolumePermission(rule: PerAppVolumeRule) {
        if (!_soundConfig.value.perAppVolumeEnabled) return
        if (ShizukuHelper.isShizukuAvailable() && ShizukuHelper.hasShizukuPermission()) {
            if (!isShellPackageName(rule.packageName)) return
            val op = if (rule.enabled && rule.volumePercent == 0) "ignore" else "allow"
            val revision = perAppVolumeMasterRevision
            ShizukuHelper.executeAsyncIf(
                LiteralShellCommand.of("cmd", "appops", "set", rule.packageName, "PLAY_AUDIO", op),
            ) {
                synchronized(perAppVolumeOwnership) {
                    perAppVolumeMutationIsCurrent(
                        _soundConfig.value.perAppVolumeEnabled,
                        revision,
                        perAppVolumeMasterRevision,
                        volumeRuleStorage.rules.value?.any { it == rule } == true,
                    )
                }
            }
        }
    }

    // =========================================================================
    // SOUND & VIBRATIONS SETTINGS
    // =========================================================================

    fun retryPerAppVolumeRulesRead(): Boolean = synchronized(perAppVolumeOwnership) {
        volumeRuleStorage.retryRead().also { reconcilePerAppVolume() }
    }

    fun savePerAppVolumeRule(rule: PerAppVolumeRule): Boolean = synchronized(perAppVolumeOwnership) {
        val accepted = volumeRuleStorage.update { list ->
            val idx = list.indexOfFirst { it.packageName == rule.packageName }
            if (idx < 0) list + rule else list.toMutableList().apply { set(idx, rule) }
        }
        reconcilePerAppVolume()
        if (accepted) applyAppVolumePermission(rule)
        accepted
    }

    fun deletePerAppVolumeRule(packageName: String): Boolean = synchronized(perAppVolumeOwnership) {
        val accepted = volumeRuleStorage.update { list -> list.filter { it.packageName != packageName } }
        reconcilePerAppVolume()
        if (accepted && _soundConfig.value.perAppVolumeEnabled && ShizukuHelper.isShizukuAvailable() &&
            ShizukuHelper.hasShizukuPermission() && isShellPackageName(packageName)
        ) {
            val revision = perAppVolumeMasterRevision
            ShizukuHelper.executeAsyncIf(
                LiteralShellCommand.of("cmd", "appops", "set", packageName, "PLAY_AUDIO", "allow"),
            ) {
                synchronized(perAppVolumeOwnership) {
                    perAppVolumeMutationIsCurrent(
                        _soundConfig.value.perAppVolumeEnabled,
                        revision,
                        perAppVolumeMasterRevision,
                        volumeRuleStorage.rules.value?.none { it.packageName == packageName } == true,
                    )
                }
            }
        }
        accepted
    }

    fun updateSoundConfig(update: (SoundToolsConfig) -> SoundToolsConfig): Unit = synchronized(perAppVolumeOwnership) {
        val prev = _soundConfig.value
        val updated = update(prev)
        if (prev.perAppVolumeEnabled != updated.perAppVolumeEnabled) perAppVolumeMasterRevision++
        _soundConfig.value = updated
        prefs
            .edit()
            .putBoolean(KEY_PER_APP_VOL_ENABLED, updated.perAppVolumeEnabled)
            .putBoolean(KEY_FASTER_VOL_SWITCHING, updated.fasterVolumeSwitching)
            .putInt(KEY_FASTER_VOL_STEP, updated.fasterVolumeStepSize)
            .putBoolean(KEY_DISABLE_SAFE_VOL, updated.disableSafeVolumeWarning)
            .apply()

        if (!updated.perAppVolumeEnabled) {
            perAppVolumeForegroundPackage = null
            reconcilePerAppVolume()
        }
        if (prev.disableSafeVolumeWarning != updated.disableSafeVolumeWarning) {
            applyDisableSafeVolumeWarning(updated.disableSafeVolumeWarning)
        }
        if (prev.fasterVolumeSwitching != updated.fasterVolumeSwitching || prev.fasterVolumeStepSize != updated.fasterVolumeStepSize) {
            applyFasterVolumeSwitching(updated.fasterVolumeSwitching, updated.fasterVolumeStepSize)
        }
    }

    fun applyDisableSafeVolumeWarning(disable: Boolean) {
        // State 3 = SAFE_MEDIA_VOLUME_DISABLED, State 2 = SAFE_MEDIA_VOLUME_INACTIVE, State 1 = NOT_CONFIGURED
        val stateVal = if (disable) 3 else 1
        val bypassVal = if (disable) 1 else 0
        if (ShizukuHelper.hasWriteSecureSettings(context)) {
            runCatching {
                Settings.Global.putInt(context.contentResolver, "audio_safe_volume_state", stateVal)
                Settings.Secure.putInt(context.contentResolver, "unsafe_volume_music_active_ms", if (disable) 0 else 1)
                Settings.System.putInt(context.contentResolver, "audio_safe_volume_state", stateVal)
            }
        }
        ShizukuHelper.executeAsync(
            LiteralShellCommand.of("settings", "put", "global", "audio_safe_volume_state", stateVal.toString())
                .then(LiteralShellCommand.of("settings", "put", "system", "audio_safe_volume_state", stateVal.toString()))
                .then(LiteralShellCommand.of("settings", "put", "secure", "unsafe_volume_music_active_ms", "0"))
                .then(LiteralShellCommand.of("setprop", "audio.safemedia.bypass", disable.toString()))
                .then(LiteralShellCommand.of("settings", "put", "global", "audio_safe_csd_current_value", bypassVal.toString())),
        )
    }

    fun applyFasterVolumeSwitching(
        enabled: Boolean,
        stepMultiplier: Int,
    ) {
        // Adjusts volume steps and lowers volume panel dismissal delay for snappier switching
        val steps =
            if (enabled) {
                when (stepMultiplier) {
                    3 -> 8
                    else -> 10
                }
            } else {
                15
            }
        ShizukuHelper.executeAsync(
            LiteralShellCommand.of("setprop", "ro.config.media_vol_steps", steps.toString())
                .then(LiteralShellCommand.of("settings", "put", "secure", "volume_dialog_timeout", if (enabled) "1500" else "3000")),
        )
    }

    fun onVolumeKeyPressed(direction: Int): Boolean {
        val sc = _soundConfig.value
        if (!sc.fasterVolumeSwitching) return false
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        // Boost each press by extra step(s) so switching from low to high or vice versa is 2x-3x faster
        val extraSteps = (sc.fasterVolumeStepSize - 1).coerceIn(1, 3)
        scope.launch {
            synchronized(perAppVolumeOwnership) {
                if (!_soundConfig.value.fasterVolumeSwitching) return@synchronized
                perAppVolumeOwnership.yieldToManual(activeVolumeRule() != null)
                runCatching {
                    repeat(extraSteps) {
                        am.adjustStreamVolume(
                            AudioManager.STREAM_MUSIC,
                            direction,
                            AudioManager.FLAG_SHOW_UI,
                        )
                    }
                }
            }
        }
        return false // Let system also process the primary press + show native volume UI
    }

    // =========================================================================
    // BATTERY & POWER SAVING
    // =========================================================================

    fun updateBatteryPowerConfig(update: (BatteryPowerConfig) -> BatteryPowerConfig) =
        batteryPowerRuntime.updateBatteryPowerConfig(update)

    internal fun refreshBatteryControlStatus() = batteryPowerRuntime.refreshBatteryControlStatus()

    internal fun requestBatteryControl(control: BatteryControl, enabled: Boolean) =
        batteryPowerRuntime.requestBatteryControl(control, enabled)

    fun applySystemLowPowerMode(enabled: Boolean, onResult: (Boolean) -> Unit = {}) =
        batteryPowerRuntime.applySystemLowPowerMode(enabled, onResult)

    fun onBatteryChanged(levelPercent: Int, isCharging: Boolean) =
        batteryPowerRuntime.onBatteryChanged(levelPercent, isCharging)

    // =========================================================================
    // NOTIFICATION LIGHTING
    // =========================================================================

    fun updateNotificationLightingConfig(update: (NotificationLightingConfig) -> NotificationLightingConfig) =
        notificationLightingRuntime.updateNotificationLightingConfig(update)

    fun retryPerAppLightingRead(): Boolean = notificationLightingRuntime.retryPerAppLightingRead()

    fun addOrUpdatePerAppLighting(rule: PerAppLightingConfig) =
        notificationLightingRuntime.addOrUpdatePerAppLighting(rule)

    fun removePerAppLighting(packageName: String) =
        notificationLightingRuntime.removePerAppLighting(packageName)

    fun triggerNotificationLighting(
        packageName: String? = null,
        extractedColorArgb: Long? = null,
        isPreview: Boolean = false,
        notificationAllowsVibration: Boolean = false,
    ) = notificationLightingRuntime.triggerNotificationLighting(
        packageName, extractedColorArgb, isPreview, notificationAllowsVibration,
    )

    fun clearActiveLightingEvent() = notificationLightingRuntime.clearActiveLightingEvent()

    // =========================================================================
    // SCREEN TINT, SHAKE FLASHLIGHT
    // =========================================================================

    fun updateScreenTintConfig(update: (ScreenTintConfig) -> ScreenTintConfig) {
        val next =
            update(_screenTintConfig.value).let {
                it.copy(intensityPercent = it.intensityPercent.coerceIn(5, 75))
            }
        _screenTintConfig.value = next
        prefs
            .edit()
            .putBoolean(KEY_TINT_ENABLED, next.enabled)
            .putString(KEY_TINT_PRESET, next.preset.name)
            .putInt(KEY_TINT_INTENSITY, next.intensityPercent)
            .apply()
    }

    fun updateShakeFlashlightConfig(update: (ShakeFlashlightConfig) -> ShakeFlashlightConfig) {
        val next =
            update(_shakeFlashlightConfig.value).let {
                it.copy(sensitivity = it.sensitivity.coerceIn(10, 100))
            }
        _shakeFlashlightConfig.value = next
        prefs
            .edit()
            .putBoolean(KEY_SHAKE_FLASHLIGHT_ENABLED, next.enabled)
            .putInt(KEY_SHAKE_FLASHLIGHT_SENSITIVITY, next.sensitivity)
            .putBoolean(KEY_SHAKE_FLASHLIGHT_SCREEN_ON, next.onlyWhenScreenOn)
            .apply()
    }

    fun updateNotificationFilterConfig(update: (NotificationFilterConfig) -> NotificationFilterConfig) =
        notificationHistoryStore.updateNotificationFilterConfig(update)

    fun retrySpamKeywordsRead(): Boolean = notificationHistoryStore.retrySpamKeywordsRead()

    fun addSpamKeyword(keyword: String) = notificationHistoryStore.addSpamKeyword(keyword)

    fun removeSpamKeyword(keyword: String) = notificationHistoryStore.removeSpamKeyword(keyword)

    fun matchesSpamKeyword(
        title: String?,
        text: String?,
        appName: String?,
    ): Boolean = notificationHistoryStore.matchesSpamKeyword(title, text, appName)

    fun recordNotificationHistory(
        packageName: String,
        appName: String,
        title: String,
        text: String,
        autoDismissed: Boolean,
    ) = notificationHistoryStore.recordNotificationHistory(packageName, appName, title, text, autoDismissed)

    internal fun markNotificationAutoDismissed(id: String, packageName: String) =
        notificationHistoryStore.markNotificationAutoDismissed(id, packageName)

    fun clearNotificationHistory() = notificationHistoryStore.clearNotificationHistory()

    internal fun retryNotificationHistoryRead(): Boolean = notificationHistoryStore.retryNotificationHistoryRead()

    internal fun retryNotificationHistoryPurge(): Boolean = notificationHistoryStore.retryNotificationHistoryPurge()

    fun deleteNotificationHistoryItem(id: String) = notificationHistoryStore.deleteNotificationHistoryItem(id)

    // =========================================================================
    // SERIALIZATION
    // =========================================================================

    private fun serializeRoutines(list: List<BrightnessThemeRoutine>): String {
        val arr = JSONArray()
        for (r in list) {
            val o = JSONObject()
            o.put("id", r.id)
            o.put("name", r.name)
            o.put("enabled", r.enabled)
            o.put("startHour", r.startHour)
            o.put("startMinute", r.startMinute)
            o.put("endHour", r.endHour)
            o.put("endMinute", r.endMinute)
            o.put("brightnessPercent", r.brightnessPercent)
            o.put("themeAction", r.themeAction.name)
            o.put("restoreBrightnessPercent", r.restoreBrightnessPercent)
            o.put("restoreThemeAction", r.restoreThemeAction.name)
            arr.put(o)
        }
        return arr.toString()
    }

    private fun serializeVolumeRules(list: List<PerAppVolumeRule>): String {
        val arr = JSONArray()
        for (r in list) {
            val o = JSONObject()
            o.put("packageName", r.packageName)
            o.put("appLabel", r.appLabel)
            o.put("volumePercent", r.volumePercent)
            o.put("enabled", r.enabled)
            arr.put(o)
        }
        return arr.toString()
    }

    companion object {
        private const val KEY_BRIGHTNESS_ROUTINES = "brightness_theme_routines"
        private const val KEY_NL_INTENSITY = "nl_intensity"
        private const val KEY_NL_SCHEDULE_ENABLED = "nl_schedule_enabled"
        private const val KEY_NL_START_H = "nl_start_h"
        private const val KEY_NL_START_M = "nl_start_m"
        private const val KEY_NL_END_H = "nl_end_h"
        private const val KEY_NL_END_M = "nl_end_m"
        private const val KEY_NL_APPS_ENABLED = "nl_apps_enabled"
        private const val KEY_NL_APPS_SET = "nl_apps_set"
        private const val KEY_PER_APP_VOLUMES = "per_app_volume_rules"
        private const val KEY_PER_APP_VOL_ENABLED = "per_app_vol_enabled"
        private const val KEY_FASTER_VOL_SWITCHING = "faster_vol_switching"
        private const val KEY_FASTER_VOL_STEP = "faster_vol_step"
        private const val KEY_DISABLE_SAFE_VOL = "disable_safe_vol"


        private const val KEY_DUO_STATUS_ENABLED = "duo_status_enabled"
        private const val KEY_DUO_STATUS_SIZE_DP = "duo_status_size_dp"
        private const val KEY_DUO_STATUS_X_DP = "duo_status_x_dp"
        private const val KEY_DUO_STATUS_Y_DP = "duo_status_y_dp"
        private const val KEY_DUO_SHOW_BATTERY_NUMBER = "duo_show_battery_number"
        private const val KEY_DUO_SHOW_NETWORK_ICON = "duo_show_network_icon"
        private const val KEY_DUO_SHOW_SIGNAL_DOTS = "duo_show_signal_dots"


        private const val KEY_TINT_ENABLED = "screen_tint_enabled"
        private const val KEY_TINT_PRESET = "screen_tint_preset"
        private const val KEY_TINT_INTENSITY = "screen_tint_intensity"

        private const val KEY_SHAKE_FLASHLIGHT_ENABLED = "shake_flashlight_enabled"
        private const val KEY_SHAKE_FLASHLIGHT_SENSITIVITY = "shake_flashlight_sensitivity"
        private const val KEY_SHAKE_FLASHLIGHT_SCREEN_ON = "shake_flashlight_screen_on"

        @Volatile
        private var instance: SystemToolsManager? = null

        fun getInstance(context: Context): SystemToolsManager =
            instance ?: synchronized(this) {
                instance ?: SystemToolsManager(context.applicationContext).also { instance = it }
            }
    }
}
