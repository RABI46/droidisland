package com.droidisland.app.island

import com.droidisland.app.model.IslandPriority
import kotlin.math.abs

internal enum class ExpandedSwipeAction {
    MEDIA,
    NOTIFICATION,
    PROGRESS,
}

internal fun expandedSwipeDelta(priority: IslandPriority, dragAmount: Float): Float =
    when (priority) {
        IslandPriority.FLASHLIGHT -> 0f
        IslandPriority.CALL,
        IslandPriority.SCREEN_RECORDING,
        IslandPriority.FPS,
        IslandPriority.RAM,
        IslandPriority.WEATHER,
        IslandPriority.NETWORK_SPEED,
        -> dragAmount * 0.18f
        else -> dragAmount
    }

internal fun expandedSwipeAction(priority: IslandPriority, offset: Float): ExpandedSwipeAction? {
    if (abs(offset) <= 160f) return null
    return when (priority) {
        IslandPriority.MEDIA -> ExpandedSwipeAction.MEDIA
        IslandPriority.POP_NOTIFICATION -> ExpandedSwipeAction.NOTIFICATION
        IslandPriority.PROGRESS -> ExpandedSwipeAction.PROGRESS
        else -> null
    }
}

internal fun shouldCollapseAfterSwipe(
    action: ExpandedSwipeAction,
    primary: Boolean,
    activeCount: Int,
    dismissed: Boolean,
): Boolean = action != ExpandedSwipeAction.MEDIA && primary && activeCount <= 1 && dismissed
