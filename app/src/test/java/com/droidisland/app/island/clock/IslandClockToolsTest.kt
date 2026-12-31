package com.droidisland.app.island.clock

import org.junit.Assert.*
import org.junit.Test

class IslandClockToolsTest {
    @Test fun lapsAndPauseOnlyCountRunningTime() {
        val first = LapStopwatch().toggle(1000).markLap(6000)
        val paused = first.toggle(6500)
        assertEquals(5500L, paused.elapsedMs(70000))
        assertEquals(listOf(5000L), paused.markLap(70000).lapDurations())
        val second = paused.toggle(80000).markLap(83500)
        assertEquals(listOf(5000L, 4000L), second.lapDurations())
        assertEquals(9000L, second.elapsedMs(83500))
        assertTrue(LapStopwatch().lapDurations().isEmpty())
    }

    @Test fun timerPresetsAndRestartUseOnlyValidDurations() {
        assertEquals(listOf(60000L, 300000L, 600000L), listOf("1", "5", "10").map(::parseTimerDurationMs))
        assertNull(parseTimerDurationMs("0"))
        assertNull(parseTimerDurationMs("abc"))
        val timer = LocalCountdown().start(60000, 2000).pauseOrResume(12000)
        assertEquals(50000L, timer.remainingAt(20000))
        assertEquals(60000L, timer.restart(21000).remainingAt(21000))
        assertEquals(0L, timer.restart(21000).remainingAt(81001))
    }

    @Test fun chargingUsesObservedStartAndClearsItWhenUnplugged() {
        val observed = updateChargeSession(null, true, true, 42, 1000)
        val updated = updateChargeSession(observed, true, false, 68, 1081000)
        assertEquals(42, updated?.pluggedAtPercent)
        assertEquals(68, updated?.currentPercent)
        assertEquals(18L, updated?.observedMinutes(1081000))
        assertNull(updateChargeSession(updated, false, false, null, 1081001))
        val midway = updateChargeSession(null, true, false, 68, 1000)
        assertNull(midway?.pluggedAtPercent)
        assertFalse(midway!!.observedPlugIn)
        assertNull(updateChargeSession(null, true, true, 110, 1000)?.currentPercent)
    }

    @Test fun detectedTimerTakesPriorityWithoutReplacingLocalState() {
        val timer = LocalCountdown().start(60000, 2000)
        assertEquals(ClockTarget.EXTERNAL_TIMER, clockTarget(true, true, timer.active, true))
        assertEquals(ClockTarget.LOCAL_TIMER, clockTarget(true, false, timer.active, true))
        assertEquals(ClockTarget.STOPWATCH, clockTarget(false, true, timer.active, true))
        assertEquals(60000L, timer.remainingAt(2000))
    }

    @Test fun alarmCountdownIsBoundedAndUsesFreshClock() {
        assertEquals(445L, alarmCountdownMinutes(26_700_000, 0))
        assertEquals(444L, alarmCountdownMinutes(26_700_000, 60_000))
        assertNull(alarmCountdownMinutes(null, 0))
        assertNull(alarmCountdownMinutes(1, 1))
        assertNull(alarmCountdownMinutes(43_200_001, 0))
    }

    @Test fun scheduledAlarmDoesNotShowZeroMinutesBeforeRinging() {
        assertEquals(1L, alarmCountdownMinutes(1, 0))
        assertEquals(1L, alarmCountdownMinutes(59_999, 0))
        assertEquals(2L, alarmCountdownMinutes(60_001, 0))
    }
}
