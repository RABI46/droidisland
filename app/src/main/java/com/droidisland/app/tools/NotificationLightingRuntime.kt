package com.droidisland.app.tools

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioManager
import android.os.Build
import androidx.annotation.StringRes
import com.droidisland.app.R
import com.droidisland.app.island.quicktools.IslandToolModes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

enum class NotificationLightingStyle(
    @StringRes val displayNameRes: Int,
) {
    SIMPLE_EDGE_GLOW(R.string.lighting_style_simple_edge_glow),
    OUTLINE(R.string.lighting_style_outline),
    TOP_FULL_PULSE(R.string.lighting_style_top_full_pulse),
    DROPLET(R.string.lighting_style_droplet),
    CORNER_BEAMS(R.string.lighting_style_corner_beams),
    NEON_CHASE(R.string.lighting_style_neon_chase),
    DUAL_SIDE_WAVE(R.string.lighting_style_dual_side_wave),
    STARBURST_PARTICLES(R.string.lighting_style_starburst),
    HORIZON_RIPPLE(R.string.lighting_style_horizon_ripple),
    LASER_SCAN(R.string.lighting_style_laser_scan),
}

enum class LightingColorMode(
    @StringRes val displayNameRes: Int,
) {
    CUSTOM(R.string.lighting_color_custom),
    DYNAMIC_APP(R.string.lighting_color_app_icon),
    RAINBOW(R.string.lighting_color_spectrum),
}

enum class LightingVibration(
    @StringRes val displayNameRes: Int,
) {
    NONE(R.string.notifications_vibration_none),
    SHORT(R.string.notifications_vibration_short),
    DOUBLE(R.string.notifications_vibration_double),
}

data class PerAppLightingConfig(
    val packageName: String,
    val appLabel: String,
    val enabled: Boolean = true,
    val colorArgb: Long = 0xFF64D2FF,
    val style: NotificationLightingStyle? = null, // null = use global default style
    val durationSeconds: Int? = null,
    val animationSpeed: Float? = null,
    val vibration: LightingVibration = LightingVibration.NONE,
)

data class NotificationLightingConfig(
    val enabled: Boolean = false,
    val style: NotificationLightingStyle = NotificationLightingStyle.SIMPLE_EDGE_GLOW,
    val colorMode: LightingColorMode = LightingColorMode.CUSTOM,
    val customColorArgb: Long = 0xFF64D2FF,
    val cornerRadiusDp: Int = 28,
    val thicknessDp: Float = 8f,
    val durationSeconds: Int = 4,
    val animationSpeed: Float = 1.0f,
    val repeatCount: Int = 2,
    val showWhenScreenOn: Boolean = true,
    val showOnLockScreen: Boolean = true,
    val perAppConfigs: List<PerAppLightingConfig> = emptyList(),
    val perAppConfigsAvailable: Boolean = true,
)

data class ActiveLightingEvent(
    val id: Long = System.currentTimeMillis(),
    val style: NotificationLightingStyle,
    val colorArgb: Long,
    val isRainbow: Boolean = false,
    val cornerRadiusDp: Int,
    val thicknessDp: Float,
    val durationMs: Long,
    val animationSpeed: Float,
    val repeatCount: Int,
)

/** Owns exactly one lighting event and its expiration in the host scope. */
internal class LightingEventLifetime(private val scope: CoroutineScope) {
    private val _activeEvent = MutableStateFlow<ActiveLightingEvent?>(null)
    val activeEvent: StateFlow<ActiveLightingEvent?> = _activeEvent.asStateFlow()
    private var expiration: Job? = null
    private var nextId = 0L

    @Synchronized
    fun publish(event: ActiveLightingEvent) {
        val owned = event.copy(id = ++nextId)
        val previous = expiration
        _activeEvent.value = owned
        previous?.cancel()
        expiration = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                delay(owned.durationMs + 250L)
            } finally {
                expire(owned.id)
            }
        }
    }

    @Synchronized
    private fun expire(id: Long) {
        if (_activeEvent.value?.id == id) {
            _activeEvent.value = null
            expiration = null
        }
    }

    @Synchronized
    fun clear() {
        _activeEvent.value = null
        expiration?.cancel()
        expiration = null
    }
}

/** Notification lighting preferences, display policy, event lifetime and vibration ownership. */
internal class NotificationLightingRuntime(
    private val context: Context,
    private val prefs: SharedPreferences,
    scope: CoroutineScope,
) {
    private val _notificationLightingConfig = MutableStateFlow(NotificationLightingConfig(perAppConfigsAvailable = false))
    val notificationLightingConfig: StateFlow<NotificationLightingConfig> = _notificationLightingConfig.asStateFlow()

    private val perAppStorage = AutomationRuleStorage(
        read = { prefs.getString(KEY_LIGHT_PER_APP, null)?.let(::decodePerAppLighting) ?: emptyList() },
        write = { rules: List<PerAppLightingConfig> ->
            prefs.edit().putString(KEY_LIGHT_PER_APP, serializePerAppLighting(rules)).apply()
        },
    )

    @Synchronized
    fun retryPerAppLightingRead(): Boolean {
        val success = perAppStorage.retryRead()
        _notificationLightingConfig.value = _notificationLightingConfig.value.copy(
            perAppConfigs = perAppStorage.rules.value.orEmpty(),
            perAppConfigsAvailable = success,
        )
        if (!success) lifetime.clear()
        return success
    }

    private val lifetime = LightingEventLifetime(scope)
    val activeLightingEvent: StateFlow<ActiveLightingEvent?> = lifetime.activeEvent

    @Synchronized
    fun loadFromPrefs() {
        // Load Notification Lighting Config
        val lightingStyle =
            runCatching {
                NotificationLightingStyle.valueOf(
                    prefs.getString(KEY_LIGHT_STYLE, NotificationLightingStyle.SIMPLE_EDGE_GLOW.name)
                        ?: NotificationLightingStyle.SIMPLE_EDGE_GLOW.name,
                )
            }.getOrDefault(NotificationLightingStyle.SIMPLE_EDGE_GLOW)
        val lightingColorMode =
            runCatching {
                LightingColorMode.valueOf(
                    prefs.getString(KEY_LIGHT_COLOR_MODE, LightingColorMode.CUSTOM.name)
                        ?: LightingColorMode.CUSTOM.name,
                )
            }.getOrDefault(LightingColorMode.CUSTOM)
        perAppStorage.retryRead()

        _notificationLightingConfig.value =
            NotificationLightingConfig(
                enabled = prefs.getBoolean(KEY_LIGHT_ENABLED, false),
                style = lightingStyle,
                colorMode = lightingColorMode,
                customColorArgb = prefs.getLong(KEY_LIGHT_CUSTOM_COLOR, 0xFF64D2FFL),
                cornerRadiusDp = prefs.getInt(KEY_LIGHT_CORNER_RADIUS, 28),
                thicknessDp = prefs.getFloat(KEY_LIGHT_THICKNESS, 8f),
                durationSeconds = prefs.getInt(KEY_LIGHT_DURATION, 4),
                animationSpeed = prefs.getFloat(KEY_LIGHT_SPEED, 1.0f),
                repeatCount = prefs.getInt(KEY_LIGHT_REPEAT, 2),
                showWhenScreenOn = prefs.getBoolean(KEY_LIGHT_SCREEN_ON, true),
                showOnLockScreen = prefs.getBoolean(KEY_LIGHT_LOCK_SCREEN, true),
                perAppConfigs = perAppStorage.rules.value.orEmpty(),
                perAppConfigsAvailable = perAppStorage.rules.value != null,
            )
    }

    @Synchronized
    fun updateNotificationLightingConfig(update: (NotificationLightingConfig) -> NotificationLightingConfig): Boolean {
        val previous = _notificationLightingConfig.value
        val requested = update(previous)
        val accepted = if (requested.perAppConfigs != previous.perAppConfigs) {
            perAppStorage.update { requested.perAppConfigs }
        } else true
        val next = requested.copy(
            perAppConfigs = perAppStorage.rules.value.orEmpty(),
            perAppConfigsAvailable = perAppStorage.rules.value != null,
        )
        _notificationLightingConfig.value = next
        if (!next.perAppConfigsAvailable) lifetime.clear()
        prefs
            .edit()
            .putBoolean(KEY_LIGHT_ENABLED, next.enabled)
            .putString(KEY_LIGHT_STYLE, next.style.name)
            .putString(KEY_LIGHT_COLOR_MODE, next.colorMode.name)
            .putLong(KEY_LIGHT_CUSTOM_COLOR, next.customColorArgb)
            .putInt(KEY_LIGHT_CORNER_RADIUS, next.cornerRadiusDp)
            .putFloat(KEY_LIGHT_THICKNESS, next.thicknessDp)
            .putInt(KEY_LIGHT_DURATION, next.durationSeconds)
            .putFloat(KEY_LIGHT_SPEED, next.animationSpeed)
            .putInt(KEY_LIGHT_REPEAT, next.repeatCount)
            .putBoolean(KEY_LIGHT_SCREEN_ON, next.showWhenScreenOn)
            .putBoolean(KEY_LIGHT_LOCK_SCREEN, next.showOnLockScreen)
            .apply()
        return accepted
    }

    @Synchronized
    fun addOrUpdatePerAppLighting(rule: PerAppLightingConfig): Boolean {
        if (!_notificationLightingConfig.value.perAppConfigsAvailable) return false
        return updateNotificationLightingConfig { current ->
            val list = current.perAppConfigs.toMutableList()
            val idx = list.indexOfFirst { it.packageName == rule.packageName }
            if (idx >= 0) list[idx] = rule else list.add(rule)
            current.copy(perAppConfigs = list)
        }
    }

    @Synchronized
    fun removePerAppLighting(packageName: String): Boolean {
        if (!_notificationLightingConfig.value.perAppConfigsAvailable) return false
        return updateNotificationLightingConfig { current ->
            current.copy(perAppConfigs = current.perAppConfigs.filterNot { it.packageName == packageName })
        }
    }

    @Synchronized
    fun triggerNotificationLighting(
        packageName: String? = null,
        extractedColorArgb: Long? = null,
        isPreview: Boolean = false,
        notificationAllowsVibration: Boolean = false,
    ) {
        val cfg = _notificationLightingConfig.value
        if (!isPreview && (!cfg.enabled || !cfg.perAppConfigsAvailable)) return

        if (!isPreview) {
            IslandToolModes.initialize(context)
            val mode = IslandToolModes.state.value
            if (mode.discreet || mode.hideIsland()) return
            val pm = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
            val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager
            val isInteractive = pm?.isInteractive ?: true
            val isLocked = km?.isKeyguardLocked ?: false
            if (!lightingScreenAllows(cfg, isInteractive, isLocked)) return
        }

        val resolved = resolveNotificationLighting(cfg, packageName, extractedColorArgb)
        val durationMs = resolved.durationMs
        val event =
            ActiveLightingEvent(
                style = resolved.style,
                colorArgb = resolved.colorArgb,
                isRainbow = resolved.isRainbow,
                cornerRadiusDp = cfg.cornerRadiusDp.coerceIn(0, 64),
                thicknessDp = cfg.thicknessDp.coerceIn(2f, 28f),
                durationMs = durationMs,
                animationSpeed = resolved.animationSpeed,
                repeatCount = cfg.repeatCount.coerceIn(1, 5),
            )
        lifetime.publish(event)
        if (!isPreview && resolved.vibration != LightingVibration.NONE) {
            maybeVibrateLighting(resolved.vibration, notificationAllowsVibration)
        }
    }

    private var lastLightingVibrationElapsed = -1L

    @Synchronized
    private fun maybeVibrateLighting(
        choice: LightingVibration,
        notificationAllowsVibration: Boolean,
    ) {
        runCatching {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager
            val systemAllows =
                audio != null && manager != null &&
                    audio.ringerMode != AudioManager.RINGER_MODE_SILENT &&
                    manager.currentInterruptionFilter == android.app.NotificationManager.INTERRUPTION_FILTER_ALL
            val mode = IslandToolModes.state.value
            if (!shouldVibrateLighting(
                    choice,
                    notificationAllowsVibration,
                    systemAllows,
                    mode.discreet || mode.hideIsland(),
                )
            ) {
                return
            }
            val now = android.os.SystemClock.elapsedRealtime()
            if (lastLightingVibrationElapsed >= 0L && now - lastLightingVibrationElapsed < 1800L) return
            val vibrator =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? android.os.VibratorManager)?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    (context.getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator)
                } ?: return
            if (!vibrator.hasVibrator()) return
            val effect =
                when (choice) {
                    LightingVibration.SHORT -> android.os.VibrationEffect.createOneShot(90L, android.os.VibrationEffect.DEFAULT_AMPLITUDE)
                    LightingVibration.DOUBLE -> android.os.VibrationEffect.createWaveform(longArrayOf(0L, 80L, 100L, 80L), -1)
                    LightingVibration.NONE -> return
                }
            @Suppress("DEPRECATION")
            vibrator.vibrate(
                effect,
                android.media.AudioAttributes
                    .Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
                    .build(),
            )
            lastLightingVibrationElapsed = now
        }
    }

    fun clearActiveLightingEvent() = lifetime.clear()

    private fun serializePerAppLighting(list: List<PerAppLightingConfig>): String {
        val arr = JSONArray()
        for (r in list) {
            val o = JSONObject()
            o.put("packageName", r.packageName)
            o.put("appLabel", r.appLabel)
            o.put("enabled", r.enabled)
            o.put("colorArgb", r.colorArgb)
            o.put("style", r.style?.name ?: "")
            r.durationSeconds?.let { o.put("durationSeconds", it.coerceIn(2, 12)) }
            r.animationSpeed?.takeIf { it.isFinite() }?.let { o.put("animationSpeed", it.coerceIn(0.5f, 2f).toDouble()) }
            o.put("vibration", r.vibration.name)
            arr.put(o)
        }
        return arr.toString()
    }

    companion object {
        private const val KEY_LIGHT_ENABLED = "light_enabled"
        private const val KEY_LIGHT_STYLE = "light_style"
        private const val KEY_LIGHT_COLOR_MODE = "light_color_mode"
        private const val KEY_LIGHT_CUSTOM_COLOR = "light_custom_color"
        private const val KEY_LIGHT_CORNER_RADIUS = "light_corner_radius"
        private const val KEY_LIGHT_THICKNESS = "light_thickness"
        private const val KEY_LIGHT_DURATION = "light_duration"
        private const val KEY_LIGHT_SPEED = "light_speed"
        private const val KEY_LIGHT_REPEAT = "light_repeat"
        private const val KEY_LIGHT_SCREEN_ON = "light_screen_on"
        private const val KEY_LIGHT_LOCK_SCREEN = "light_lock_screen"
        private const val KEY_LIGHT_PER_APP = "light_per_app"
    }
}
