package com.droidisland.app.island.quicktools

import com.droidisland.app.model.ActiveCallState
import com.droidisland.app.model.NotificationInfo

internal val islandPausePresets = listOf(15, 30, 60)
private const val maxPauseMs = 3_600_000L

internal fun islandPauseDeadline(now: Long, minutes: Int): Long? {
    if (minutes !in islandPausePresets || now < 0L) return null
    val duration = minutes * 60_000L
    return if (now <= Long.MAX_VALUE - duration) now + duration else null
}

internal fun islandPauseRemaining(now: Long, deadline: Long): Long =
    if (now < 0L || deadline <= now) 0L else (deadline - now).coerceAtMost(maxPauseMs)

internal fun displayIslandNotification(item: NotificationInfo?, discreet: Boolean, placeholder: String): NotificationInfo? =
    if (!discreet) item else item?.copy(
        title = placeholder, text = "", appName = "", packageName = "", iconBitmap = null,
        contentIntent = null, actions = emptyList(), conversationId = null,
        liveActivityDetails = null
    )

internal fun displayIslandCall(call: ActiveCallState, discreet: Boolean, placeholder: String): ActiveCallState =
    if (!discreet || !call.isActive) call else call.copy(callerName = placeholder)
