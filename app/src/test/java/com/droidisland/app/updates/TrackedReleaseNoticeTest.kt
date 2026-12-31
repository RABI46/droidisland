package com.droidisland.app.updates

import org.junit.Assert.*
import org.junit.Test

class TrackedReleaseNoticeTest {
    private val baseline = TrackedGithubApp("fixture", "owner", "repo", "Fixture", latestTag = "v1", lastNotifiedTag = "v1")

    @Test
    fun rejectedDispatchDoesNotAdvanceTagAndCanRetryWithoutInstalledPackage() {
        assertTrue(baseline.shouldNotifyTrackedRelease("v2", true, hasUpdate = false, retryAllowed = true))
        val failed = baseline.copy(latestTag = "v2").recordTrackedReleaseNotice("v2", true, false, true)
        assertEquals("v1", failed.lastNotifiedTag)
        assertEquals("v2", failed.pendingNotificationTag)
        assertTrue(failed.shouldNotifyTrackedRelease("v2", true, hasUpdate = false, retryAllowed = true))
        val accepted = failed.recordTrackedReleaseNotice("v2", true, true, true)
        assertEquals("v2", accepted.lastNotifiedTag)
        assertEquals("", accepted.pendingNotificationTag)
        assertFalse(accepted.shouldNotifyTrackedRelease("v2", true, hasUpdate = true, retryAllowed = true))
    }

    @Test
    fun optedOutOrExplicitlySilentChecksDoNotCreatePendingAlerts() {
        val disabled = baseline.copy(notifyNewReleases = false)
        assertFalse(disabled.shouldNotifyTrackedRelease("v2", true, true, true))
        assertEquals("", disabled.recordTrackedReleaseNotice("v2", false, false, true).pendingNotificationTag)
        assertFalse(baseline.shouldNotifyTrackedRelease("v2", false, true, true))
        assertEquals("", baseline.recordTrackedReleaseNotice("v2", false, false, true).pendingNotificationTag)
    }

    @Test
    fun pendingAlertDoesNotRetryAfterUpdateOrOptOut() {
        val pending = baseline.copy(latestTag = "v2", pendingNotificationTag = "v2")
        assertFalse(pending.shouldNotifyTrackedRelease("v2", true, hasUpdate = false, retryAllowed = false))
        assertEquals("", pending.recordTrackedReleaseNotice("v2", false, false, false).pendingNotificationTag)
        assertEquals("", pending.copy(notifyNewReleases = false).recordTrackedReleaseNotice("v2", false, false, true).pendingNotificationTag)
        assertFalse(baseline.shouldNotifyTrackedRelease("v1", true, true, true))
    }
}
