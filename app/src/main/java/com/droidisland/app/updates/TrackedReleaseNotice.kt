package com.droidisland.app.updates

internal fun TrackedGithubApp.shouldNotifyTrackedRelease(
    tag: String,
    sendNotifications: Boolean,
    hasUpdate: Boolean,
    retryAllowed: Boolean,
): Boolean =
    sendNotifications && notifyNewReleases && tag.isNotBlank() && tag != lastNotifiedTag &&
        ((latestTag.isNotBlank() && tag != latestTag) || hasUpdate || (retryAllowed && pendingNotificationTag == tag))

/** Rejected dispatch remains pending only for an opted-in, still eligible release. */
internal fun TrackedGithubApp.recordTrackedReleaseNotice(
    tag: String,
    attempted: Boolean,
    accepted: Boolean,
    retryAllowed: Boolean,
): TrackedGithubApp {
    val posted = attempted && accepted
    return copy(
        lastNotifiedTag = if (posted) tag else lastNotifiedTag,
        pendingNotificationTag =
            if (notifyNewReleases && retryAllowed && !posted && tag != lastNotifiedTag &&
                (attempted || pendingNotificationTag == tag)
            ) {
                tag
            } else {
                ""
            },
    )
}
