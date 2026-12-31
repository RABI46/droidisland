package com.droidisland.app.util

import org.junit.Assert.*
import org.junit.Test

class NativeNotificationIdentityTest {
    private val channel = "droidtools_tasks_live_progress"

    @Test
    fun ordinaryPublicationsDoNotShareProgressOrReleaseIdentity() {
        val first = ordinaryTaskNotificationIdentity("Aa")
        val second = ordinaryTaskNotificationIdentity("BB")
        assertNotEquals(first, second)
        assertNotEquals(first, taskProgressIdentity("Aa"))
        assertNotEquals(first, trackedReleaseIdentity("Aa"))
        assertEquals(first, ordinaryTaskNotificationIdentity("Aa"))
    }

    @Test
    fun fullTagsDistinguishGuaranteedLegacyHashCollision() {
        assertEquals("task_live_progress_Aa".hashCode(), "task_live_progress_BB".hashCode())
        val first = taskProgressIdentity("Aa")
        val second = taskProgressIdentity("BB")
        assertNotEquals(first, second)
        assertEquals(first.id, second.id)
        assertEquals(first, taskProgressIdentity("Aa"))
        val posted = mutableSetOf(first, second)
        posted.remove(first)
        assertEquals(setOf(second), posted)
    }

    @Test
    fun releaseNotificationsHaveDistinctFullIdentityAndNamespace() {
        assertEquals("Aa".hashCode(), "BB".hashCode())
        assertNotEquals(trackedReleaseIdentity("Aa"), trackedReleaseIdentity("BB"))
        assertNotEquals(taskProgressIdentity("Aa"), trackedReleaseIdentity("Aa"))
        assertEquals(trackedReleaseIdentity("Aa"), trackedReleaseIdentity("Aa"))
    }

    @Test
    fun nativeRemovalMapsOnlyOwnExactNewProgressNotification() {
        val identity = taskProgressIdentity("Aa")
        assertEquals(identity.tag, taskProgressKeyFromNative(identity.tag, identity.id, channel, true, channel))
        assertNull(taskProgressKeyFromNative(null, identity.id, channel, true, channel))
        assertNull(taskProgressKeyFromNative(identity.tag, identity.id + 1, channel, true, channel))
        assertNull(taskProgressKeyFromNative(identity.tag, identity.id, "other_channel", true, channel))
        assertNull(taskProgressKeyFromNative(identity.tag, identity.id, channel, false, channel))
        assertNull(taskProgressKeyFromNative(trackedReleaseIdentity("Aa").tag, identity.id, channel, true, channel))
        assertNull(taskProgressKeyFromNative("task_live_progress_", identity.id, channel, true, channel))
        assertEquals(taskProgressIdentity("default"), taskProgressIdentity(""))
    }

    @Test
    fun delayedRemovalCannotEraseNewerPublicationOfSameKey() {
        val first = taskProgressIdentity("Aa").tag
        val second = taskProgressIdentity("BB").tag
        assertTrue(taskProgressRemovalMatches(first, "old", first, "old"))
        assertFalse(taskProgressRemovalMatches(first, "new", first, "old"))
        assertFalse(taskProgressRemovalMatches(second, "old", first, "old"))
        assertFalse(taskProgressRemovalMatches(first, null, first, null))
        assertFalse(taskProgressRemovalMatches(first, "new", first, null))
    }
}
