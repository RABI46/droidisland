package com.droidisland.app.island

import com.droidisland.app.island.clock.ClockTarget
import com.droidisland.app.island.clock.LocalCountdown
import com.droidisland.app.model.ActiveTimerState
import com.droidisland.app.model.IslandPriority
import com.droidisland.app.model.NotificationInfo
import org.junit.Assert.*
import org.junit.Test

class CompactActivityTest {
    private val ordinary = NotificationInfo("ordinary", "messages", "Messages", "Private title", "Body")
    private val progress = NotificationInfo("progress", "delivery", "Delivery", "Downloading", "", progress = 37, maxProgress = 100)

    @Test
    fun ordinaryAndProgressProjectOnlyTheirOwnVisualPayload() {
        val message = compactNotificationActivity(IslandPriority.POP_NOTIFICATION, ordinary, progress)
        val transfer = compactNotificationActivity(IslandPriority.PROGRESS, ordinary, progress)
        assertEquals(CompactActivity.Notification("Private title", null), message)
        assertEquals(CompactActivity.Progress(0.37f, false, null), transfer)
        assertEquals(IslandPriority.POP_NOTIFICATION, message.priority)
        assertEquals(IslandPriority.PROGRESS, transfer.priority)
    }

    @Test
    fun missingPayloadDoesNotFallbackToTheOtherNotificationKind() {
        assertEquals(CompactActivity.Notification(null, null), compactNotificationActivity(IslandPriority.POP_NOTIFICATION, null, progress))
        assertEquals(CompactActivity.Progress(0f, false, null), compactNotificationActivity(IslandPriority.PROGRESS, ordinary, null))
    }

    @Test
    fun swappedDualSlotsUseTheirVisualPrioritiesForPayloadSelection() {
        val primary = IslandPriority.PROGRESS
        val secondary = IslandPriority.POP_NOTIFICATION
        assertEquals(primary to secondary, compactActivityPriorities(primary, secondary, dual = true, swapped = false))
        val (visualMain, visualAux) = compactActivityPriorities(primary, secondary, dual = true, swapped = true)
        assertEquals(CompactActivity.Notification("Private title", null), compactNotificationActivity(visualMain, ordinary, progress))
        assertEquals(CompactActivity.Progress(0.37f, false, null), compactNotificationActivity(requireNotNull(visualAux), ordinary, progress))
        assertEquals(primary to secondary, compactActivityPriorities(primary, secondary, dual = false, swapped = true))
        assertEquals(primary to null, compactActivityPriorities(primary, null, dual = true, swapped = true))
    }

    @Test
    fun multiSlotKeepsItsOwnProgressInsteadOfAnotherActiveProgress() {
        val perEntry = progress.copy(key = "second-progress", progress = 72, isIndeterminate = true)
        val firstSlot = compactNotificationActivity(IslandPriority.PROGRESS, null, progress)
        val secondSlot = compactNotificationActivity(IslandPriority.PROGRESS, null, perEntry)
        assertEquals(CompactActivity.Progress(0.37f, false, null), firstSlot)
        assertEquals(CompactActivity.Progress(0.72f, true, null), secondSlot)
    }

    @Test
    fun timerSelectionDistinguishesLiveLocalCountdownStopwatchAndExternalTimer() {
        val external = ActiveTimerState(isFinished = true)
        assertEquals(CompactActivity.ExternalTimer(external), compactTimerActivity(null, external))
        assertEquals(CompactActivity.ExternalTimer(external), compactTimerActivity(ClockTarget.EXTERNAL_TIMER, external))
        assertSame(CompactActivity.LocalCountdown, compactTimerActivity(ClockTarget.LOCAL_TIMER, external))
        assertSame(CompactActivity.Stopwatch, compactTimerActivity(ClockTarget.STOPWATCH, external))
        assertEquals(IslandPriority.TIMER, CompactActivity.Stopwatch.priority)
    }
}
