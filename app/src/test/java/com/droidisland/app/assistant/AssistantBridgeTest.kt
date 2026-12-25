package com.droidisland.app.assistant

import com.droidisland.app.island.IslandClockTools
import com.droidisland.app.island.quicktools.PomodoroTool
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class AssistantBridgeTest {
    @Before fun init() { IslandClockTools.stopTimer(); IslandClockTools.resetStopwatch(); PomodoroTool.reset() }
    @After fun reset() { IslandClockTools.stopTimer(); IslandClockTools.resetStopwatch(); PomodoroTool.reset() }

    @Test fun existingCountdownIsNotReplacedByAssistant() {
        AssistantBridge.run(AssistantCommand.parse("minuteur 5 minutes"))
        val before = IslandClockTools.countdown.value
        assertTrue(before.active)
        AssistantBridge.run(AssistantCommand.parse("minuteur 8 minutes"))
        assertEquals(before, IslandClockTools.countdown.value)
    }

    @Test fun pauseAndResumeAreIdempotent() {
        AssistantBridge.run(AssistantCommand.parse("minuteur 5 minutes"))
        AssistantBridge.run(AssistantCommand.parse("pause minuteur"))
        val paused = IslandClockTools.countdown.value
        assertNotNull(paused.pausedMs)
        AssistantBridge.run(AssistantCommand.parse("pause minuteur"))
        assertEquals(paused, IslandClockTools.countdown.value)
        AssistantBridge.run(AssistantCommand.parse("reprends le minuteur"))
        assertNull(IslandClockTools.countdown.value.pausedMs)
    }

    @Test fun repeatedStartDoesNotPauseStopwatch() {
        AssistantBridge.run(AssistantCommand.parse("chrono"))
        assertNotNull(IslandClockTools.stopwatch.value.startedAt)
        AssistantBridge.run(AssistantCommand.parse("chrono"))
        assertNotNull(IslandClockTools.stopwatch.value.startedAt)
    }

    @Test fun assistantWorkSignalContainsNoContent() {
        AssistantBridge.setAiBusy(true)
        assertTrue(AssistantBridge.aiBusy.value)
        AssistantBridge.setAiBusy(false)
        assertFalse(AssistantBridge.aiBusy.value)
    }
}
