package com.droidisland.app.island.clock

import com.droidisland.app.island.quicktools.time.PomodoroCheckpoint
import com.droidisland.app.island.quicktools.time.PomodoroConfig
import com.droidisland.app.island.quicktools.time.PomodoroPhase
import java.io.ByteArrayInputStream
import java.io.FileNotFoundException
import java.io.IOException
import java.util.Properties
import org.junit.Assert.*
import org.junit.Test

class ClockRecoveryTest {
    private val savedAt = ClockCheckpoint(7, 10_000L)
    private val now = ClockCheckpoint(7, 70_000L)
    private val validClock = SavedClocks(
        savedAt,
        LapStopwatch().toggle(1_000L).markLap(3_000L).checkpoint(savedAt.elapsedMs),
        LocalCountdown().start(60_000L, 1_000L).checkpoint(savedAt.elapsedMs),
    )

    @Test fun onlyPositivelyMissingFileStartsFresh() {
        fun read(absent: Boolean) = readClockCheckpoint({ throw FileNotFoundException() }, { absent })
        assertEquals(CheckpointRead.Missing, read(true))
        assertEquals(CheckpointRead.Unavailable, read(false))
        assertEquals(CheckpointRead.Unavailable, readClockCheckpoint({ throw IOException() }, { true }))
        assertEquals(CheckpointRead.Unavailable, readClockCheckpoint({ throw SecurityException() }, { true }))
    }

    @Test fun oversizedOrMalformedFileIsCorruptRatherThanMissing() {
        assertEquals(CheckpointRead.Corrupt, readClockCheckpoint({ ByteArrayInputStream(ByteArray(262_145)) }, { false }))
        assertEquals(CheckpointRead.Corrupt, readClockCheckpoint({ ByteArrayInputStream("boot=\\uZZZZ".toByteArray()) }, { false }))
        val loaded = readClockCheckpoint({ ByteArrayInputStream("version=1\n".toByteArray()) }, { false })
        assertEquals("1", (loaded as CheckpointRead.Present).properties.getProperty("version"))
    }

    @Test fun readFailureBlocksNormalizationAndAllLaterWrites() {
        for (result in listOf(CheckpointRead.Corrupt, CheckpointRead.Unavailable)) {
            val recovery = ClockRecovery()
            var writes = 0
            recovery.initialize<String>(result, { error("Must not decode") }, { error("Must not apply") }) { writes++; true }
            assertFalse(recovery.persist { writes++; true })
            // A second initialization cannot quietly erase a previously unread checkpoint.
            recovery.initialize<String>(CheckpointRead.Missing, { "new" }, {}) { writes++; true }
            assertEquals(0, writes)
            assertEquals(if (result == CheckpointRead.Corrupt) ClockPersistenceStatus.CORRUPT else ClockPersistenceStatus.READ_FAILED, recovery.status.value)
        }
    }

    @Test fun semanticallyInvalidClockRejectsWholeCheckpointWithoutPartialRestore() {
        val corrupt = validClock.copy(countdown = CountdownCheckpoint(60_000L, true, true, 70_000L))
        val properties = ClockSnapshotCodec.encodeClocks(corrupt)
        assertNull(restoreClockSnapshot(properties, now))
        val recovery = ClockRecovery()
        var writes = 0
        var applied = false
        recovery.initialize(CheckpointRead.Present(properties), { restoreClockSnapshot(it, now) }, { applied = true }) { writes++; true }
        assertFalse(applied)
        assertFalse(recovery.persist { writes++; true })
        assertEquals(0, writes)
        assertEquals(ClockPersistenceStatus.CORRUPT, recovery.status.value)
    }

    @Test fun invalidPomodoroSessionIsNotConfusedWithNoSession() {
        val config = PomodoroConfig()
        val empty = SavedPomodoro(savedAt, config, null)
        assertEquals(RestoredPomodoro(config, null), restorePomodoroSnapshot(ClockSnapshotCodec.encodePomodoro(empty), now))
        val invalid = empty.copy(session = PomodoroCheckpoint(PomodoroPhase.FOCUS, config.rounds + 1, 1000L, true))
        assertNull(restorePomodoroSnapshot(ClockSnapshotCodec.encodePomodoro(invalid), now))
        val recovery = ClockRecovery()
        var writes = 0
        recovery.initialize(CheckpointRead.Present(ClockSnapshotCodec.encodePomodoro(invalid)), { restorePomodoroSnapshot(it, now) }, { error("Must not apply invalid session") }) { writes++; true }
        assertFalse(recovery.persist { writes++; true })
        assertEquals(0, writes)
        assertEquals(ClockPersistenceStatus.CORRUPT, recovery.status.value)
    }

    @Test fun validRestoreNormalizesExpiredTimerAndRebootCannotReviveIt() {
        val recovery = ClockRecovery()
        var normalized: Properties? = null
        var current: RestoredClocks? = null
        recovery.initialize(CheckpointRead.Present(ClockSnapshotCodec.encodeClocks(validClock)), { restoreClockSnapshot(it, now) }, { current = it }) {
            val restored = requireNotNull(current)
            normalized = ClockSnapshotCodec.encodeClocks(SavedClocks(now, restored.stopwatch.checkpoint(now.elapsedMs), restored.countdown.checkpoint(now.elapsedMs)))
            true
        }
        assertEquals(ClockPersistenceStatus.READY, recovery.status.value)
        assertEquals(0L, requireNotNull(current).countdown.remainingAt(now.elapsedMs))
        val reboot = restoreClockSnapshot(requireNotNull(normalized), ClockCheckpoint(8, 2000L))!!
        assertEquals(0L, reboot.countdown.remainingAt(2000L))
        assertTrue(reboot.countdown.active)
        assertNull(reboot.stopwatch.startedAt)
    }

    @Test fun freshStoreInitializesAndWriteFailureCanBeRetried() {
        val recovery = ClockRecovery()
        var writes = 0
        recovery.initialize<String>(CheckpointRead.Missing, { error("No snapshot") }, { error("No snapshot") }) { writes++; false }
        assertEquals(ClockPersistenceStatus.WRITE_FAILED, recovery.status.value)
        assertTrue(recovery.persist { writes++; true })
        assertEquals(2, writes)
        assertEquals(ClockPersistenceStatus.READY, recovery.status.value)
    }

    @Test fun writeBeforeInitializationCannotSilentlySucceed() {
        val recovery = ClockRecovery()
        assertThrows(IllegalStateException::class.java) { recovery.persist { error("Write attempted before initialization") } }
    }
}
