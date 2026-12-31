package com.droidisland.app.service

import com.droidisland.app.model.ActiveTimerState
import org.junit.Assert.*
import org.junit.Test

class ExternalTimerObservationTest {
    private val nowWall = 100_000L
    private val nowElapsed = 1_000L
    private val clock = "com.example.clock"

    private fun resolve(evidence: TimerNotificationEvidence, previous: ActiveTimerState = ActiveTimerState()) =
        resolveExternalTimerObservation(evidence, previous, nowWall, nowElapsed)

    @Test fun runningElapsedBasePrecedesWallAndTextEvidence() {
        val evidence = TimerNotificationEvidence(
            packageName = clock,
            title = "Timer",
            remainingExtraTexts = listOf("00:30"),
            remoteViews = TimerRemoteViewsData(chronometerBaseElapsedMs = 5_000L, parsedDurationMs = 20_000L),
            isCountdown = true,
            whenWallMs = 160_000L,
        )
        val resolved = resolve(evidence)
        assertEquals(4_000L, resolved.remainingMs)
        assertEquals(5_000L, resolved.endTimeElapsedMs)
        assertFalse(resolved.isPaused)
        assertFalse(resolved.isFinished)
    }

    @Test fun flaggedWallDeadlinePrecedesClockHintAndRemoteText() {
        val evidence = TimerNotificationEvidence(
            packageName = "com.example.other",
            title = "Timer",
            remoteViews = TimerRemoteViewsData(parsedDurationMs = 20_000L),
            showChronometer = true,
            whenWallMs = 103_000L,
        )
        assertEquals(3_000L, resolve(evidence).remainingMs)
        assertEquals(4_000L, resolve(evidence).endTimeElapsedMs)
        assertEquals(3_000L, resolve(evidence.copy(packageName = clock, showChronometer = false)).remainingMs)
        assertEquals(20_000L, resolve(evidence.copy(showChronometer = false)).remainingMs)
        assertEquals(20_000L, resolve(evidence.copy(packageName = clock, showChronometer = false, whenWallMs = nowWall + 500)).remainingMs)
    }

    @Test fun pausedRemoteTextPrecedesElapsedBaseAndExtraText() {
        val evidence = TimerNotificationEvidence(
            packageName = clock,
            title = "Kitchen",
            remainingExtraTexts = listOf("00:12", "00:20"),
            remoteViews = TimerRemoteViewsData(chronometerBaseElapsedMs = 5_000L, parsedDurationMs = 9_000L),
            hasResumeAction = true,
            isCountdown = true,
            whenWallMs = 150_000L,
        )
        val paused = resolve(evidence)
        assertTrue(paused.isPaused)
        assertFalse(paused.isFinished)
        assertEquals("Kitchen", paused.label)
        assertEquals(9_000L, paused.remainingMs)
        assertEquals(0L, paused.endTimeElapsedMs)
        assertEquals(4_000L, resolve(evidence.copy(remoteViews = evidence.remoteViews.copy(parsedDurationMs = null))).remainingMs)
        assertEquals(12_000L, resolve(evidence.copy(remoteViews = TimerRemoteViewsData())).remainingMs)
    }

    @Test fun previousStateFallbackRequiresSameActiveUnfinishedPackage() {
        val evidence = TimerNotificationEvidence(packageName = clock, title = "Timer")
        val previous = ActiveTimerState(isActive = true, remainingMs = 9_000, endTimeElapsedMs = 9_000, packageName = clock)
        assertEquals(8_000L, resolve(evidence, previous).remainingMs)
        assertEquals(0L, resolve(evidence, previous.copy(packageName = "another")).remainingMs)
        assertEquals(0L, resolve(evidence, previous.copy(isFinished = true)).remainingMs)
        assertEquals(0L, resolve(evidence, previous.copy(isActive = false)).remainingMs)
    }

    @Test fun finishedAndLabelEvidenceRemainIndependentOfActionAcceptance() {
        val evidence = TimerNotificationEvidence(
            packageName = clock,
            title = "00:00",
            remoteViews = TimerRemoteViewsData(labelCandidate = "Tea"),
        )
        val finished = resolve(evidence)
        assertTrue(finished.isFinished)
        assertEquals("Tea", finished.label)
        assertEquals(0L, finished.endTimeElapsedMs)
        assertTrue(resolve(evidence.copy(title = "Timer", remoteViews = TimerRemoteViewsData(isNegativeOvertime = true))).isFinished)
        assertFalse(resolve(evidence.copy(hasResumeAction = true)).isFinished)
        assertEquals("Timer", resolve(evidence.copy(remoteViews = TimerRemoteViewsData())).label)
    }

    @Test fun actionSelectionKeepsOriginalTitleOrderAndEndPreference() {
        val selected = timerNotificationActions(listOf(
            "Pause" to "pause1",
            "Cancel" to "end1",
            "Reset" to "end2",
            "Start" to "resume1",
            "Resume" to "resume2",
            "Pause" to "pause2",
            "Stop" to "end3",
            "Dismiss" to "end4",
            "Delete" to "end5",
        ))
        assertEquals("pause2", selected.pause)
        assertEquals("resume2", selected.resume)
        assertEquals("end5", selected.end)
        assertEquals("end1", timerNotificationActions(listOf("Cancel" to "end1", "Reset" to "end2")).end)
        assertNull(timerNotificationActions(listOf("Add 1 min" to "other")).pause)
    }
}
