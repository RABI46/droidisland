package com.droidisland.app.island.clock

import com.droidisland.app.island.quicktools.time.PomodoroCheckpoint
import com.droidisland.app.island.quicktools.time.PomodoroConfig
import com.droidisland.app.island.quicktools.time.PomodoroPhase
import com.droidisland.app.island.quicktools.time.PomodoroSession
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Properties

class ClockPersistenceTest {
    private val saved = ClockCheckpoint(7, 10_000L)
    private val sameBoot = ClockCheckpoint(7, 30_000L)
    private val reboot = ClockCheckpoint(8, 30_000L)

    @Test fun stopwatchResumesAndPreservesLapsInSameBoot() {
        val original = LapStopwatch().toggle(1_000L).markLap(3_000L)
        val restored = restoreStopwatch(original.checkpoint(saved.elapsedMs), saved, sameBoot)
        assertTrue(restored.active)
        assertNotNull(restored.startedAt)
        assertEquals(29_000L, restored.elapsedMs(sameBoot.elapsedMs))
        assertEquals(listOf(2_000L), restored.lapDurations())
        assertEquals(listOf(2_000L, 28_000L), restored.markLap(31_000L).lapDurations())
    }

    @Test fun stopwatchPausesAtCheckpointIfBootCannotBeVerified() {
        val original = LapStopwatch().toggle(1_000L).markLap(3_000L)
        val snapshot = original.checkpoint(saved.elapsedMs)
        for (now in listOf(reboot, ClockCheckpoint(null, 30_000L), ClockCheckpoint(7, 9_000L))) {
            val restored = restoreStopwatch(snapshot, saved, now)
            assertTrue(restored.active)
            assertNull(restored.startedAt)
            assertEquals(9_000L, restored.elapsedMs(now.elapsedMs))
            assertEquals(listOf(2_000L), restored.lapDurations())
        }
    }

    @Test fun pausedStopwatchDoesNotResumeAndResetRemainsInactive() {
        val paused = LapStopwatch().toggle(1_000L).toggle(4_000L)
        val restored = restoreStopwatch(paused.checkpoint(saved.elapsedMs), saved, sameBoot)
        assertEquals(3_000L, restored.elapsedMs(sameBoot.elapsedMs))
        assertNull(restored.startedAt)
        assertFalse(restoreStopwatch(LapStopwatch().checkpoint(saved.elapsedMs), saved, sameBoot).active)
    }

    @Test fun activeCountdownContinuesAfterProcessDeathButExpiresOnce() {
        val original = LocalCountdown().start(60_000L, 1_000L)
        val checkpoint = original.checkpoint(saved.elapsedMs)
        val restored = restoreCountdown(checkpoint, saved, sameBoot)
        assertEquals(31_000L, restored.remainingAt(sameBoot.elapsedMs))
        assertEquals(61_000L, restored.deadline)
        val expired = restoreCountdown(checkpoint, saved, ClockCheckpoint(7, 70_000L))
        assertTrue(expired.active)
        assertNull(expired.deadline)
        assertEquals(0L, expired.remainingAt(70_000L))
        assertEquals(expired, expired.pauseOrResume(70_000L))
    }

    @Test fun timerPausesAfterRebootAndRemembersPreviousDuration() {
        val original = LocalCountdown().start(60_000L, 1_000L)
        val restored = restoreCountdown(original.checkpoint(saved.elapsedMs), saved, reboot)
        assertNull(restored.deadline)
        assertEquals(51_000L, restored.pausedMs)
        assertEquals(60_000L, restored.lastDurationMs)
        val stopped = original.stop()
        val stoppedRestored = restoreCountdown(stopped.checkpoint(saved.elapsedMs), saved, reboot)
        assertFalse(stoppedRestored.active)
        assertEquals(60_000L, stoppedRestored.lastDurationMs)
    }

    @Test fun pausedCountdownRemainsPausedEvenOnSameBoot() {
        val original = LocalCountdown().start(60_000L, 1_000L).pauseOrResume(8_000L)
        val restored = restoreCountdown(original.checkpoint(saved.elapsedMs), saved, sameBoot)
        assertNull(restored.deadline)
        assertEquals(53_000L, restored.remainingAt(sameBoot.elapsedMs))
    }

    @Test fun pomodoroCatchesUpPhasesAndRoundsOnSameBoot() {
        val config = PomodoroConfig(1, 1, 3)
        val session = PomodoroSession.start(config, 1_000L)
        val restored =
            PomodoroSession.restore(
                config,
                session.checkpoint(saved.elapsedMs),
                saved,
                ClockCheckpoint(7, 122_000L),
            )!!
        assertEquals(PomodoroPhase.FOCUS, restored.phase)
        assertEquals(2, restored.round)
        assertEquals(59_000L, restored.remaining(122_000L))
        val finished =
            PomodoroSession.restore(
                config,
                session.checkpoint(saved.elapsedMs),
                saved,
                ClockCheckpoint(7, 1_000_000L),
            )!!
        assertEquals(PomodoroPhase.COMPLETE, finished.phase)
        assertNull(finished.deadline)
    }

    @Test fun pomodoroDoesNotRunAcrossUnverifiedBootAndPreservesPause() {
        val config = PomodoroConfig(1, 1, 3)
        val session = PomodoroSession.start(config, 1_000L)
        val restored = PomodoroSession.restore(config, session.checkpoint(saved.elapsedMs), saved, reboot)!!
        assertTrue(restored.isPaused)
        assertEquals(51_000L, restored.remaining(100_000L))
        val paused = session.toggle(9_000L)
        val restoredPause = PomodoroSession.restore(config, paused.checkpoint(saved.elapsedMs), saved, sameBoot)!!
        assertTrue(restoredPause.isPaused)
        assertEquals(52_000L, restoredPause.remaining(100_000L))
    }

    @Test fun snapshotsRoundTripThroughDiskFormat() {
        val timer = LocalCountdown().start(60_000L, 1_000L)
        val stopwatch = LapStopwatch().toggle(1_000L).markLap(3_000L)
        val clocks = SavedClocks(saved, stopwatch.checkpoint(saved.elapsedMs), timer.checkpoint(saved.elapsedMs))
        val config = PomodoroConfig(50, 10, 4)
        val pomodoro = SavedPomodoro(saved, config, PomodoroSession.start(config, 1_000L).checkpoint(saved.elapsedMs))

        fun roundTrip(p: Properties): Properties {
            val bytes = ByteArrayOutputStream().also { p.store(it, null) }.toByteArray()
            return Properties().apply { load(ByteArrayInputStream(bytes)) }
        }
        assertEquals(clocks, ClockSnapshotCodec.decodeClocks(roundTrip(ClockSnapshotCodec.encodeClocks(clocks))))
        assertEquals(pomodoro, ClockSnapshotCodec.decodePomodoro(roundTrip(ClockSnapshotCodec.encodePomodoro(pomodoro))))
        assertEquals(
            pomodoro.copy(session = null),
            ClockSnapshotCodec.decodePomodoro(roundTrip(ClockSnapshotCodec.encodePomodoro(pomodoro.copy(session = null)))),
        )
        assertNull(ClockSnapshotCodec.decodeClocks(Properties()))
        assertNull(ClockSnapshotCodec.decodePomodoro(Properties()))
    }

    @Test fun corruptSnapshotIsRejectedRatherThanCreatingFakeSession() {
        assertFalse(restoreStopwatch(StopwatchCheckpoint(true, true, 100L, listOf(200L)), saved, sameBoot).active)
        assertFalse(restoreCountdown(CountdownCheckpoint(60_000L, true, true, 70_000L), saved, sameBoot).active)
        assertNull(PomodoroSession.restore(PomodoroConfig(), PomodoroCheckpoint(PomodoroPhase.FOCUS, 99, 1, true), saved, sameBoot))
    }
}
