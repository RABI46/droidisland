package com.droidisland.app.island

import com.droidisland.app.model.NotificationAction
import com.droidisland.app.model.NotificationInfo

internal enum class NotificationCardKind { NOTIFICATION, PROGRESS }

/** An opaque reference to one button in one listener publication; never carries a PendingIntent. */
internal data class NotificationButtonRequest(
    val key: String,
    val packageName: String,
    val publication: Any,
    val actionIndex: Int,
    val kind: NotificationCardKind,
    val replyText: String? = null,
)

internal fun notificationButtonRequest(
    notification: NotificationInfo?,
    action: NotificationAction,
    kind: NotificationCardKind,
    replyText: String? = null,
): NotificationButtonRequest? {
    val item = notification ?: return null
    val token = item.listenerActionToken ?: return null
    if (item.packageName.isBlank() || action.actionIntent == null) return null
    if (action.isReply != (replyText != null)) return null
    if (replyText != null && (replyText.isBlank() || kind != NotificationCardKind.NOTIFICATION)) return null
    val index = item.actions.indexOfFirst { it === action }
    if (index < 0) return null
    return NotificationButtonRequest(item.key, item.packageName, token, index, kind, replyText)
}

/** A same-key republication is a different target, even when title/action text is identical. */
internal fun currentNotificationButtonCard(
    request: NotificationButtonRequest,
    ordinary: List<NotificationInfo>,
    progress: List<NotificationInfo>,
): NotificationInfo? {
    return findNotificationPublication(
        request.key, request.packageName, request.kind, ordinary, progress,
    ) { it.listenerActionToken === request.publication }?.takeIf {
        val expectsReply = request.replyText != null
        it.actions.getOrNull(request.actionIndex)?.isReply == expectsReply &&
            (!expectsReply || (request.kind == NotificationCardKind.NOTIFICATION && request.replyText?.isNotBlank() == true))
    }
}

private fun findNotificationPublication(
    key: String,
    packageName: String,
    kind: NotificationCardKind,
    ordinary: List<NotificationInfo>,
    progress: List<NotificationInfo>,
    samePublication: (NotificationInfo) -> Boolean,
): NotificationInfo? {
    val candidates = when (kind) {
        NotificationCardKind.NOTIFICATION -> ordinary
        NotificationCardKind.PROGRESS -> progress
    }
    return candidates.firstOrNull {
        it.key == key && it.packageName == packageName && samePublication(it)
    }
}

internal sealed interface NotificationContentPublication {
    data class Listener(val token: Any) : NotificationContentPublication
    data class LocalTask(val token: String) : NotificationContentPublication
}

internal enum class NotificationOpenOrder { CONTENT_FIRST, APP_FIRST }

/** No executable intent crosses the UI boundary; only the identity and requested launch order. */
internal data class NotificationContentRequest(
    val key: String,
    val packageName: String,
    val publication: NotificationContentPublication,
    val kind: NotificationCardKind,
    val order: NotificationOpenOrder,
    val dismissOnAccepted: Boolean,
)

internal fun notificationContentRequest(
    item: NotificationInfo?,
    kind: NotificationCardKind,
    order: NotificationOpenOrder,
    dismissOnAccepted: Boolean = false,
): NotificationContentRequest? {
    item ?: return null
    if (item.packageName.isBlank()) return null
    val token = item.listenerActionToken
    val publication = when {
        token != null -> NotificationContentPublication.Listener(token)
        kind == NotificationCardKind.PROGRESS && !item.taskProgressPublication.isNullOrBlank() ->
            NotificationContentPublication.LocalTask(item.taskProgressPublication)
        else -> return null // Installation previews and redacted content do not launch anything.
    }
    return NotificationContentRequest(
        item.key, item.packageName, publication, kind, order,
        dismissOnAccepted && kind == NotificationCardKind.NOTIFICATION,
    )
}

internal fun currentNotificationContentCard(
    request: NotificationContentRequest,
    ordinary: List<NotificationInfo>,
    progress: List<NotificationInfo>,
): NotificationInfo? = findNotificationPublication(
    request.key, request.packageName, request.kind, ordinary, progress,
) { item ->
    when (val publication = request.publication) {
        is NotificationContentPublication.Listener -> item.listenerActionToken === publication.token
        is NotificationContentPublication.LocalTask ->
            request.kind == NotificationCardKind.PROGRESS && item.listenerActionToken == null &&
                item.taskProgressPublication == publication.token
    }
}

/** Recheck visibility/authorization and exact identity after observation, before launch and completion. */
internal fun completeNotificationContentOpen(
    request: NotificationContentRequest,
    expected: NotificationInfo,
    allowed: () -> Boolean,
    current: () -> NotificationInfo?,
    launch: () -> Boolean,
    dismiss: () -> Unit,
): Boolean {
    if (!allowed() || current() !== expected) return false
    val accepted = launch()
    if (accepted && request.dismissOnAccepted && current() === expected) dismiss()
    return accepted
}
