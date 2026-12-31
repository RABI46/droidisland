package com.droidisland.app.updates

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackedPackageSyncTest {
    private val sample = TrackedGithubApp(id = "repo-id", owner = "owner", repo = "sample", displayName = "sample")

    @Test
    fun concurrentExplicitLinkAndRemovalCannotBeOverwrittenByStaleDetection() {
        val removed = sample.copy(id = "removed", repo = "removed")
        val linked = sample.copy(
            detectedPackageName = "fixture.chosen",
            displayName = "Chosen",
            packageLinkedExplicitly = true,
        )
        val plan = planPackageSync(
            listOf(linked),
            listOf(
                PackageSyncObservation(sample, "fixture.guess", "Guessed", "1.0"),
                PackageSyncObservation(removed, "fixture.removed", "Removed", "1.0"),
            ),
        )
        assertEquals(listOf(linked), plan.apps)
        assertEquals(2, plan.skippedCount)
        assertEquals(0, plan.updatedCount)
        assertTrue(plan.observedVersions.isEmpty())
        assertFalse(samePackageDetectionInputs(sample, linked))
    }

    @Test
    fun explicitLinkRemainsAuthoritativeAndRoundTripsInStorage() {
        val explicit = sample.copy(detectedPackageName = "fixture.chosen", packageLinkedExplicitly = true)
        val plan = planPackageSync(
            listOf(explicit),
            listOf(PackageSyncObservation(explicit, "fixture.other", "Other", "2")),
        )
        assertEquals(listOf(explicit), plan.apps)
        assertEquals(0, plan.updatedCount)
        assertTrue(plan.observedVersions.isEmpty())
        assertEquals(explicit, decodeTrackedApps(encodeTrackedApps(listOf(explicit))).single())
        assertFalse(decodeTrackedApps("""[{"id":"x","owner":"a","repo":"b"}]""").single().packageLinkedExplicitly)
    }

    @Test
    fun mergePreservesConcurrentNotificationPreferenceAndConfirmsOnlyCommittedChanges() {
        val current = sample.copy(notifyNewReleases = false, pendingNotificationTag = "")
        val plan = planPackageSync(
            listOf(current),
            listOf(PackageSyncObservation(sample, "fixture.sample", "Sample app", "1")),
        )
        val expected = current.copy(detectedPackageName = "fixture.sample", displayName = "Sample app")
        assertEquals(listOf(expected), plan.apps)
        var raw = encodeTrackedApps(listOf(current))
        var accepts = false
        var notifications = 0
        val storage = TrackedAppsStorage({ raw }, { candidate ->
            if (accepts) raw = candidate
            accepts
        })
        assertEquals(PackageSyncResult.SaveFailed, commitPackageSync(plan, storage::replace) { _, _ -> notifications++ })
        assertEquals(0, notifications)
        assertEquals(listOf(current), decodeTrackedApps(raw))
        // Explicit recovery is necessary after the first failed commit.
        accepts = true
        assertTrue(storage.retryFailedWrite())
        val noChange = planPackageSync(listOf(expected), listOf(PackageSyncObservation(expected, "fixture.sample", null, "1")))
        assertEquals(
            PackageSyncResult.Completed(0, 0),
            commitPackageSync(noChange, { error("no-change must not write") }) { _, _ -> notifications++ },
        )
        assertEquals(1, notifications)
        assertEquals(listOf(expected), decodeTrackedApps(raw))
    }

    @Test
    fun rankingUsesOriginalWeightsThresholdAndFirstTie() {
        val candidates = linkedMapOf(
            "fixture.unrelated" to "Unrelated",
            "fixture.partial" to "Sample Plus",
            "fixture.exact" to "Sample",
            "fixture.second" to "Sample",
        )
        assertEquals("fixture.exact", rankCandidatePackages(sample, candidates))
        assertEquals("fixture.partial", rankCandidatePackages(sample, mapOf("fixture.partial" to "Sample Plus")))
        assertNull(rankCandidatePackages(sample, mapOf("fixture.other" to "Unrelated")))
        assertEquals("org.sample.beta", rankCandidatePackages(sample, linkedMapOf("fixture.partial" to "Sample Plus", "org.sample.beta" to "")))
        val apk = sample.copy(repo = "different", displayName = "Other", apkFileName = "Drawing-tool-arm64.apk")
        assertEquals("org.drawingtool", rankCandidatePackages(apk, mapOf("org.drawingtool" to "")))
    }
}
