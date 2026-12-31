package com.droidisland.app.util

/** Android distinguishes a notification by the full tag and integer ID together. */
internal data class NativeNotificationIdentity(val tag: String, val id: Int)

private const val TASK_PROGRESS_PREFIX = "task_live_progress_"
private const val TASK_PROGRESS_ID = 80_000
private const val TRACKED_RELEASE_PREFIX = "tracked_github_release_"
private const val TRACKED_RELEASE_ID = 92_000

internal const val TASK_PROGRESS_PUBLICATION_EXTRA = "com.droidisland.app.task_progress_publication"

internal fun taskProgressIdentity(logicalId: String): NativeNotificationIdentity =
    NativeNotificationIdentity(TASK_PROGRESS_PREFIX + logicalId.ifBlank { "default" }, TASK_PROGRESS_ID)

internal fun ordinaryTaskNotificationIdentity(publication: String): NativeNotificationIdentity =
    NativeNotificationIdentity("task_notification_" + publication, 80_001)

internal fun trackedReleaseIdentity(trackedId: String): NativeNotificationIdentity =
    NativeNotificationIdentity(TRACKED_RELEASE_PREFIX + trackedId, TRACKED_RELEASE_ID)

/** Only our new exact tagged progress notifications can be safely mapped back to island state. */
internal fun taskProgressKeyFromNative(
    tag: String?,
    id: Int,
    channel: String?,
    ownPackage: Boolean,
    expectedChannel: String,
): String? =
    tag?.takeIf {
        ownPackage && id == TASK_PROGRESS_ID && channel == expectedChannel &&
            it.startsWith(TASK_PROGRESS_PREFIX) && it.length > TASK_PROGRESS_PREFIX.length
    }

internal fun taskProgressRemovalMatches(currentKey: String, currentPublication: String?, removedKey: String, removedPublication: String?): Boolean =
    currentKey == removedKey && !currentPublication.isNullOrBlank() && currentPublication == removedPublication
