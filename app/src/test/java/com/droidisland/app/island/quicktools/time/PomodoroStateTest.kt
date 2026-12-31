package com.droidisland.app.island.quicktools.time

import org.junit.Assert.*
import org.junit.Test

class PomodoroStateTest {
    private val config = PomodoroConfig(2, 1, 3)

    @Test fun focusAndBreakAdvanceAtExactDeadline() {
        val session = PomodoroSession.start(config, 1000)
        assertEquals(PomodoroPhase.FOCUS, session.at(120999).phase)
        assertEquals(PomodoroPhase.BREAK, session.at(121000).phase)
        assertEquals(60000L, session.at(121000).remaining(121000))
        val next = session.at(181000)
        assertEquals(PomodoroPhase.FOCUS, next.phase)
        assertEquals(2, next.round)
    }

    @Test fun resumesAcrossBackgroundGapAndStopsAfterLastFocus() {
        val session = PomodoroSession.start(config, 1000)
        assertEquals(3, session.at(361000).round)
        val done = session.at(481000)
        assertEquals(PomodoroPhase.COMPLETE, done.phase)
        assertEquals(0L, done.remaining(Long.MAX_VALUE))
    }

    @Test fun pauseFreezesTimeAndResumeShiftsDeadline() {
        val session = PomodoroSession.start(config, 1000).toggle(31000)
        assertTrue(session.isPaused)
        assertEquals(90000L, session.at(1_000_000).remaining(1_000_000))
        val resumed = session.toggle(1_000_000)
        assertFalse(resumed.isPaused)
        assertEquals(PomodoroPhase.FOCUS, resumed.at(1_089_999).phase)
        assertEquals(PomodoroPhase.BREAK, resumed.at(1_090_000).phase)
    }

    @Test fun pauseAtDeadlineActsOnNewPhase() {
        val session = PomodoroSession.start(config, 1000).toggle(121000)
        assertEquals(PomodoroPhase.BREAK, session.phase)
        assertTrue(session.isPaused)
        assertEquals(60000L, session.remaining(200000))
    }

    @Test fun invalidSettingsAreRejected() {
        assertTrue(runCatching { PomodoroConfig(0, 5, 4) }.isFailure)
        assertTrue(runCatching { PomodoroConfig(25, 61, 4) }.isFailure)
        assertTrue(runCatching { PomodoroConfig(25, 5, 0) }.isFailure)
    }
}
