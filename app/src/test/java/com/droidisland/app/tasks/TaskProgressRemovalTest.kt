package com.droidisland.app.tasks

import com.droidisland.app.island.live.ProgressRegistry
import com.droidisland.app.model.NotificationInfo
import com.droidisland.app.util.NotificationRemovalScope
import org.junit.Assert.*
import org.junit.Test

class TaskProgressRemovalTest {
    private fun registry() =
        ProgressRegistry<NotificationInfo>(10, { it.key }, { it.isNavigation }).apply {
            put(NotificationInfo("task_live_progress_1", "test", "Test", "Download", "First"))
            put(NotificationInfo("task_live_progress_2", "test", "Test", "Download", "Second"))
            put(NotificationInfo("third", "test", "Test", "Other", "Keep"))
        }

    @Test
    fun removeAllClearsEveryIndependentProgressEntry() {
        val registry = registry()
        registry.removeIf(taskProgressRemovalPredicate(NotificationRemovalScope.ALL, ""))
        assertTrue(registry.snapshot(false).isEmpty())
    }

    @Test
    fun matchingNonCurrentSyntheticProgressClearsAllMatchesAndPreservesUnrelated() {
        val registry = registry()
        assertEquals("third", registry.snapshot(false).first().key)
        registry.removeIf(taskProgressRemovalPredicate(NotificationRemovalScope.MATCHING, " download "))
        assertEquals(listOf("third"), registry.snapshot(false).map { it.key })
    }

    @Test
    fun blankOrInvalidMatchingNeverRemovesAnEntry() {
        val registry = registry()
        registry.removeIf(taskProgressRemovalPredicate(NotificationRemovalScope.MATCHING, "  "))
        registry.removeIf(taskProgressRemovalPredicate(NotificationRemovalScope.INVALID_TARGET, "download"))
        assertEquals(3, registry.snapshot(false).size)
    }
}
