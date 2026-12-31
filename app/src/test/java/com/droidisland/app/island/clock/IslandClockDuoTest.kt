package com.droidisland.app.island.clock

import org.junit.Assert.*
import org.junit.Test

class IslandClockDuoTest {
    @Test fun activeLocalClocksShareTheExpandedCardWithoutChangingCompactChoice() {
        val compact = clockTarget(true, false, localTimer = true, stopwatch = true)
        assertEquals(ClockTarget.LOCAL_TIMER, compact)
        assertTrue(showExpandedClockDuo(compact, stopwatchActive = true, enabled = true))
    }

    @Test fun externalTimerKeepsPriorityOverLocalDuo() {
        val compact = clockTarget(true, true, localTimer = true, stopwatch = true)
        assertEquals(ClockTarget.EXTERNAL_TIMER, compact)
        assertFalse(showExpandedClockDuo(compact, stopwatchActive = true, enabled = true))
    }

    @Test fun disabledOptionOrOnlyOneClockNeverUsesTheDuo() {
        assertFalse(showExpandedClockDuo(ClockTarget.LOCAL_TIMER, stopwatchActive = true, enabled = false))
        assertFalse(showExpandedClockDuo(ClockTarget.LOCAL_TIMER, stopwatchActive = false, enabled = true))
        assertFalse(showExpandedClockDuo(ClockTarget.STOPWATCH, stopwatchActive = true, enabled = true))
        assertFalse(showExpandedClockDuo(null, stopwatchActive = false, enabled = true))
        val disabledTimer = clockTarget(false, true, localTimer = true, stopwatch = true)
        assertEquals(ClockTarget.STOPWATCH, disabledTimer)
        assertFalse(showExpandedClockDuo(disabledTimer, stopwatchActive = true, enabled = true))
    }

    @Test fun stoppingTheCountdownReturnsToTheStopwatch() {
        val stopwatch = LapStopwatch().toggle(1_000).markLap(6_000)
        val stoppedTimer = LocalCountdown().start(60_000, 2_000).stop()
        val compact = clockTarget(true, false, stoppedTimer.active, stopwatch.active)
        assertEquals(ClockTarget.STOPWATCH, compact)
        assertFalse(showExpandedClockDuo(compact, stopwatch.active, enabled = true))
        assertEquals(listOf(5_000L), stopwatch.lapDurations())
    }
}
