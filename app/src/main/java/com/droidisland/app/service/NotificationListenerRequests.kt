package com.droidisland.app.service

import com.droidisland.app.island.OwnedActionSlot
import com.droidisland.app.util.NotificationRemovalScope

/** Requests accepted by the current connected listener, never a concrete service instance. */
internal class NotificationListenerRequests {
    private data class Actions(
        val refreshMedia: () -> Unit,
        val remove: (String, Boolean) -> Unit,
    )

    private val current = OwnedActionSlot<Actions>()

    fun bind(owner: Any, refreshMedia: () -> Unit, remove: (String, Boolean) -> Unit) =
        current.bind(owner, Actions(refreshMedia, remove))

    fun release(owner: Any) = current.release(owner)

    /** The listener rechecks its identity, connection and policy before any platform read. */
    fun refreshMedia() {
        current.actions?.refreshMedia?.invoke()
    }

    /** Request only; the listener retains authorization and the platform may reject dismissal. */
    fun remove(target: String, scope: NotificationRemovalScope) {
        val actions = current.actions ?: return
        when (scope) {
            NotificationRemovalScope.INVALID_TARGET -> return
            NotificationRemovalScope.ALL -> actions.remove("", true)
            NotificationRemovalScope.MATCHING -> {
                if (target.isBlank()) return
                actions.remove(target, false)
            }
        }
    }
}

internal val notificationListenerRequests = NotificationListenerRequests()
