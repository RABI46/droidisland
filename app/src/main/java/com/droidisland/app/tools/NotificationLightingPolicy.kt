package com.droidisland.app.tools

internal data class ResolvedNotificationLighting(
    val style: NotificationLightingStyle,
    val colorArgb: Long,
    val isRainbow: Boolean,
    val durationMs: Long,
    val animationSpeed: Float,
    val vibration: LightingVibration,
)

/** Resolve only the matching, explicitly enabled application profile; legacy rules inherit timing. */
internal fun resolveNotificationLighting(
    config: NotificationLightingConfig,
    packageName: String?,
    extractedColorArgb: Long?,
): ResolvedNotificationLighting {
    val rule = config.perAppConfigs.firstOrNull { it.packageName == packageName && it.enabled }
    val duration = rule?.durationSeconds?.coerceIn(2, 12) ?: config.durationSeconds.coerceIn(1, 15)
    val speed =
        rule?.animationSpeed?.takeIf { it.isFinite() }?.coerceIn(0.5f, 2f)
            ?: config.animationSpeed.takeIf { it.isFinite() }?.coerceIn(0.4f, 2.5f)
            ?: 1f
    return ResolvedNotificationLighting(
        style = rule?.style ?: config.style,
        colorArgb =
            rule?.colorArgb ?: when {
                config.colorMode == LightingColorMode.DYNAMIC_APP && extractedColorArgb != null -> extractedColorArgb
                else -> config.customColorArgb
            },
        isRainbow = rule == null && config.colorMode == LightingColorMode.RAINBOW,
        durationMs = duration * 1000L,
        animationSpeed = speed,
        vibration = rule?.vibration ?: LightingVibration.NONE,
    )
}

/** A supplemental alert is never allowed to override system silence, DND or discreet mode. */
internal fun shouldVibrateLighting(
    choice: LightingVibration,
    notificationAllowsVibration: Boolean,
    systemAllowsVibration: Boolean,
    discreet: Boolean,
): Boolean =
    choice != LightingVibration.NONE &&
        notificationAllowsVibration && systemAllowsVibration && !discreet

/** Popup timing is opt-in per app and independent of whether edge lighting is enabled. */
internal fun resolveNotificationPopupDurationMs(
    config: NotificationLightingConfig,
    packageName: String,
    discreet: Boolean,
): Long? =
    if (discreet) {
        null
    } else {
        config.perAppConfigs
            .firstOrNull {
                it.enabled && it.packageName == packageName
            }?.durationSeconds
            ?.coerceIn(2, 12)
            ?.times(1000L)
    }

/** Screen eligibility for real notifications; explicit previews bypass this and never vibrate. */
internal fun lightingScreenAllows(
    config: NotificationLightingConfig,
    isInteractive: Boolean,
    isLocked: Boolean,
): Boolean =
    if (isLocked) config.showOnLockScreen else !isInteractive || config.showWhenScreenOn
