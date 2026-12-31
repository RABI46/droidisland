package com.droidisland.app.island

import com.droidisland.app.model.IslandPriority

/** Original dp profiles shared by the root primary card, secondary card and multi-activity panel. */
internal fun expandedCardHeightDp(
    priority: IslandPriority?,
    scale: Float,
    notificationBaseDp: Float,
    showClockDuo: Boolean,
    stopwatch: Boolean,
    hasLyrics: Boolean,
    primaryCard: Boolean,
): Float {
    fun scaled(base: Float, minimum: Float): Float = (base * scale).coerceAtLeast(minimum)

    return when (priority) {
        IslandPriority.CHARGING -> scaled(160f, 154f)
        IslandPriority.TIMER -> when {
            showClockDuo -> scaled(194f, 150f)
            stopwatch -> scaled(156f, 120f)
            else -> scaled(78f, 68f)
        }
        IslandPriority.CALL,
        IslandPriority.SCREEN_RECORDING,
        IslandPriority.FPS,
        IslandPriority.RAM,
        IslandPriority.WEATHER,
        IslandPriority.NETWORK_SPEED,
        IslandPriority.ALARM,
        -> scaled(78f, 68f)
        IslandPriority.PROGRESS -> scaled(146f, 140f)
        IslandPriority.POP_NOTIFICATION -> scaled(notificationBaseDp, 136f)
        IslandPriority.FLASHLIGHT -> scaled(98f, 84f)
        IslandPriority.MEDIA -> if (primaryCard) {
            // Preserve the original separate scaling and minima for the primary lyrics row.
            ((195f * scale) + (if (hasLyrics) 24f * scale else 0f)).coerceAtLeast(155f)
        } else {
            scaled(if (hasLyrics) 202f else 180f, 150f)
        }
        IslandPriority.IDLE, null -> if (primaryCard) scaled(195f, 155f) else scaled(180f, 150f)
    }
}
