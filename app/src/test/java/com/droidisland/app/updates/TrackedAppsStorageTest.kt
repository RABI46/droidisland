package com.droidisland.app.updates

import org.junit.Assert.*
import org.junit.Test

class TrackedAppsStorageTest {
    private val sample = TrackedGithubApp(
        id = "person_repo", owner = "person", repo = "repo", displayName = "Sample",
        latestTag = "v2", lastNotifiedTag = "v1", pendingNotificationTag = "v2",
    )

    @Test
    fun absentStoreIsWritableAndPreservesNotificationState() {
        var raw: String? = null
        val storage = TrackedAppsStorage({ raw }, { raw = it; true })
        assertEquals(TrackedAppsStorageState.Ready(emptyList()), storage.state)
        assertTrue(storage.replace(listOf(sample)))
        assertEquals(listOf(sample), decodeTrackedApps(raw!!))
        assertEquals(TrackedAppsStorageState.Ready(listOf(sample)), storage.retry())
    }

    @Test
    fun malformedStoreCannotBeOverwrittenUntilSuccessfulRetry() {
        var raw = """[{"id":"""
        var writes = 0
        val storage = TrackedAppsStorage({ raw }, { writes++; raw = it; true })
        assertEquals(TrackedAppsStorageState.Unavailable(TrackedAppsStorageFailure.MALFORMED), storage.state)
        assertFalse(storage.replace(listOf(sample)))
        assertEquals("""[{"id":""", raw)
        assertEquals(0, writes)
        raw = encodeTrackedApps(listOf(sample))
        assertFalse(storage.replace(emptyList()))
        assertEquals(TrackedAppsStorageState.Ready(listOf(sample)), storage.retry())
        assertTrue(storage.replace(emptyList()))
        assertEquals(1, writes)
    }

    @Test
    fun invalidRecordDoesNotBecomeEmptyOrPartiallyLoadedList() {
        for (raw in listOf(
            "{}",
            "[] garbage",
            "[{}]",
            """[{"id":"x","owner":"a","repo":"b","pendingNotificationTag":42}]""",
            """[{"id":"x","owner":"a","repo":"b"},null]""",
        )) {
            val storage = TrackedAppsStorage({ raw }, { fail("Unexpected write"); false })
            assertEquals(TrackedAppsStorageState.Unavailable(TrackedAppsStorageFailure.MALFORMED), storage.state)
            assertFalse(storage.replace(emptyList()))
        }
    }

    @Test
    fun failedReadAndSubsequentCorruptionAreReadOnly() {
        var raw = encodeTrackedApps(listOf(sample))
        var failRead = true
        val storage = TrackedAppsStorage(
            { if (failRead) throw ClassCastException("wrong preference type") else raw },
            { fail("Unexpected write"); false },
        )
        assertEquals(TrackedAppsStorageState.Unavailable(TrackedAppsStorageFailure.READ), storage.state)
        assertFalse(storage.replace(emptyList()))
        failRead = false
        assertEquals(TrackedAppsStorageState.Ready(listOf(sample)), storage.retry())
        raw = "["
        assertFalse(storage.replace(emptyList()))
        assertEquals("[", raw)
        assertEquals(TrackedAppsStorageState.Unavailable(TrackedAppsStorageFailure.MALFORMED), storage.state)
    }

    @Test
    fun olderRecordWithoutPendingTagRetainsLegacyDefaults() {
        val raw = """[{"id":"x","owner":"a","repo":"b","lastNotifiedTag":"v1"}]"""
        val app = decodeTrackedApps(raw).single()
        assertEquals("b", app.displayName)
        assertEquals("v1", app.lastNotifiedTag)
        assertEquals("", app.pendingNotificationTag)
        assertTrue(app.notifyNewReleases)
    }

    @Test
    fun rejectedCommitWithUpdatedMemoryCacheCanOnlyRecoverAfterExplicitConfirmedSave() {
        var raw: String? = encodeTrackedApps(listOf(sample))
        var attempts = 0
        var persisted = false
        val storage = TrackedAppsStorage({ raw }, { candidate ->
            attempts++
            // Models SharedPreferences memory update before an unsuccessful disk commit.
            raw = candidate
            persisted
        })
        assertFalse(storage.replace(emptyList()))
        assertEquals(TrackedAppsStorageState.Unavailable(TrackedAppsStorageFailure.WRITE), storage.state)
        assertFalse(storage.replace(listOf(sample)))
        assertEquals(1, attempts)
        assertTrue(decodeTrackedApps(raw!!).isEmpty())
        assertEquals(TrackedAppsStorageState.Unavailable(TrackedAppsStorageFailure.WRITE), storage.retry())
        assertEquals(1, attempts)
        assertFalse(storage.retryFailedWrite())
        assertEquals(2, attempts)
        persisted = true
        assertTrue(storage.retryFailedWrite())
        assertEquals(3, attempts)
        assertEquals(TrackedAppsStorageState.Ready(emptyList()), storage.state)
    }

    @Test
    fun previousSaveRetryRejectsUnexpectedListAndPreservesReadErrors() {
        var raw: String? = encodeTrackedApps(listOf(sample))
        var attempts = 0
        val storage = TrackedAppsStorage({ raw }, { attempts++; false })
        assertFalse(storage.replace(emptyList()))
        raw = "["
        assertEquals(TrackedAppsStorageState.Unavailable(TrackedAppsStorageFailure.MALFORMED), storage.retry())
        assertFalse(storage.retryFailedWrite())
        assertEquals(1, attempts)
        val unrelated = listOf(sample.copy(id = "other", repo = "other"))
        raw = encodeTrackedApps(unrelated)
        assertEquals(TrackedAppsStorageState.Unavailable(TrackedAppsStorageFailure.WRITE), storage.retry())
        assertFalse(storage.retryFailedWrite())
        assertEquals(1, attempts)
        assertEquals(unrelated, decodeTrackedApps(raw!!))
    }

    @Test
    fun writeExceptionBlocksFurtherWritesUntilRetry() {
        var raw = encodeTrackedApps(listOf(sample))
        var attempts = 0
        val storage = TrackedAppsStorage({ raw }, { attempts++; throw IllegalStateException("write failed") })
        assertFalse(storage.replace(emptyList()))
        assertEquals(TrackedAppsStorageState.Unavailable(TrackedAppsStorageFailure.WRITE), storage.state)
        assertFalse(storage.replace(emptyList()))
        assertEquals(1, attempts)
        assertEquals(listOf(sample), decodeTrackedApps(raw))
        assertEquals(TrackedAppsStorageState.Unavailable(TrackedAppsStorageFailure.WRITE), storage.retry())
        assertEquals(1, attempts)
        assertFalse(storage.retryFailedWrite())
        assertEquals(2, attempts)
    }
}
