package com.droidisland.app.util

internal enum class NotificationRemovalScope { ALL, MATCHING, INVALID_TARGET }

/** A missing or interpolated-away target must never expand a deletion to every notification. */
internal fun notificationRemovalScope(target: String, removeAll: Boolean): NotificationRemovalScope =
    when {
        removeAll -> NotificationRemovalScope.ALL
        target.isBlank() -> NotificationRemovalScope.INVALID_TARGET
        else -> NotificationRemovalScope.MATCHING
    }
