package com.droidisland.app.island

import com.droidisland.app.model.IslandPriority
import com.droidisland.app.model.NotificationInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class IslandActivityTest {
    private val dispatcher = StandardTestDispatcher()

    private fun message(id: String) = NotificationInfo(id, "chat", "Chat", id, "Text", conversationId = id)

    @Before fun setup() {
        Dispatchers.setMain(dispatcher)
        IslandStateManager.autoDismissNotifications = true
        IslandStateManager.autoDismissNotificationSeconds = 3
    }

    @After fun resetState() {
        IslandStateManager.collapse()
        IslandStateManager.autoDismissNotifications = false
        IslandStateManager.setDeviceLocked(false)
        IslandStateManager.updateNotification(null)
        IslandStateManager.updateProgress(null)
        IslandStateManager.prioritizeNavigation(false)
        dispatcher.scheduler.advanceUntilIdle()
        Dispatchers.resetMain()
    }

    @Test fun removingNewestMessageDoesNotLeaveAnotherPermanentlyVisible() =
        runTest(dispatcher) {
            IslandStateManager.updateNotification(message("A"))
            IslandStateManager.updateNotification(message("B"))
            IslandStateManager.removeNotification("B")
            assertEquals("A", IslandStateManager.activeNotification.value?.key)
            advanceTimeBy(3_001)
            assertNull(IslandStateManager.activeNotification.value)
            assertTrue(IslandStateManager.conversations.value.isEmpty())
        }

    @Test fun replyingAndCollapsingResumesCountdownForRemainingConversation() =
        runTest(dispatcher) {
            IslandStateManager.updateNotification(message("A"))
            IslandStateManager.updateNotification(message("B"))
            IslandStateManager.expand(IslandPriority.POP_NOTIFICATION)
            advanceTimeBy(6_000)
            assertEquals(listOf("B", "A"), IslandStateManager.conversations.value.map { it.key })
            IslandStateManager.removeNotification("A")
            IslandStateManager.collapse()
            advanceTimeBy(3_000)
            runCurrent()
            assertNull(IslandStateManager.activeNotification.value)
        }

    @Test fun lockingClearsTheWholeBurstAndIgnoresMessagesWhileLocked() =
        runTest(dispatcher) {
            IslandStateManager.updateNotification(message("A"))
            IslandStateManager.updateNotification(message("B"))
            IslandStateManager.setDeviceLocked(true)
            IslandStateManager.updateNotification(message("C"))
            IslandStateManager.setDeviceLocked(false)
            assertNull(IslandStateManager.activeNotification.value)
            assertTrue(IslandStateManager.conversations.value.isEmpty())
        }

    @Test fun ordinaryNotificationBecomingProgressIsShownOnlyOnce() =
        runTest(dispatcher) {
            IslandStateManager.updateNotification(message("A"))
            IslandStateManager.updateProgress(
                message("A").copy(
                    progress = 1,
                    maxProgress = 100,
                    conversationId = null,
                ),
            )
            assertNull(IslandStateManager.activeNotification.value)
            assertTrue(IslandStateManager.conversations.value.isEmpty())
            assertEquals(listOf("A"), IslandStateManager.activeProgressActivities.value.map { it.key })
        }

    @Test fun notificationBecomingProgressPreservesOtherConversations() =
        runTest(dispatcher) {
            IslandStateManager.updateNotification(message("A"))
            IslandStateManager.updateNotification(message("B"))
            IslandStateManager.updateProgress(
                message("B").copy(
                    progress = 1,
                    maxProgress = 100,
                    conversationId = null,
                ),
            )
            assertEquals("A", IslandStateManager.activeNotification.value?.key)
            assertEquals(listOf("A"), IslandStateManager.conversations.value.map { it.key })
            assertEquals(listOf("B"), IslandStateManager.activeProgressActivities.value.map { it.key })
        }

    @Test fun progressBecomingOrdinaryNotificationIsShownOnlyOnce() =
        runTest(dispatcher) {
            IslandStateManager.updateProgress(
                message("A").copy(
                    progress = 1,
                    maxProgress = 100,
                    conversationId = null,
                ),
            )
            IslandStateManager.updateNotification(message("A"))
            assertEquals("A", IslandStateManager.activeNotification.value?.key)
            assertTrue(IslandStateManager.activeProgressActivities.value.isEmpty())
        }

    @Test fun tripPinsOnlyActiveNavigationAndRestoresMostRecentDownloadOnExit() {
        val route = message("route").copy(isNavigation = true, isIndeterminate = true)
        val download = message("download").copy(progress = 1, maxProgress = 100)
        IslandStateManager.updateProgress(route)
        IslandStateManager.updateProgress(download)
        assertEquals("download", IslandStateManager.activeProgress.value?.key)
        IslandStateManager.prioritizeNavigation(true)
        assertEquals("route", IslandStateManager.activeProgress.value?.key)
        IslandStateManager.prioritizeNavigation(false)
        assertEquals("download", IslandStateManager.activeProgress.value?.key)
        IslandStateManager.prioritizeNavigation(true)
        IslandStateManager.removeNotification("route")
        assertEquals("download", IslandStateManager.activeProgress.value?.key)
    }

    @Test fun weatherExpansionSurvivesCompletionOfTheOnlyRawProgressActivity() {
        IslandStateManager.updateProgress(message("download").copy(progress = 1, maxProgress = 100))
        IslandStateManager.expand(IslandPriority.WEATHER)
        IslandStateManager.removeProgressItem("download")
        assertTrue(IslandStateManager.isExpanded.value)
        val settings = com.droidisland.app.model.IslandSettings(showWeather = true)
        val presentation = IslandPresentation(settings, IslandPresentationSignals(expanded = true))
        val selection = IslandActivitySelection(settings, presentation, false, false, false)
        IslandStateManager.reconcileExpansion(selection.orderedPriorities)
        assertTrue(IslandStateManager.isExpanded.value)
        assertEquals(IslandPriority.WEATHER, IslandStateManager.expandedPriority.value)
    }

    @Test fun selectedProgressClearsSelectionWhenWeatherRemainsAndCollapsesWhenNothingEligible() {
        IslandStateManager.updateProgress(message("download").copy(progress = 1, maxProgress = 100))
        IslandStateManager.expand(IslandPriority.PROGRESS)
        IslandStateManager.removeProgressItem("download")
        IslandStateManager.reconcileExpansion(listOf(IslandPriority.WEATHER))
        assertTrue(IslandStateManager.isExpanded.value)
        assertNull(IslandStateManager.expandedPriority.value)
        IslandStateManager.reconcileExpansion(emptyList())
        assertFalse(IslandStateManager.isExpanded.value)
    }

}
