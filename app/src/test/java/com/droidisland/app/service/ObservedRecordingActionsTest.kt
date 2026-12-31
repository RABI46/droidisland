package com.droidisland.app.service

import com.droidisland.app.island.completeAcceptedAction
import org.junit.Assert.*
import org.junit.Test

class ObservedRecordingActionsTest {
    @Test fun explicitDirectionsRecognizedButUnknownActionsNotRepurposed() {
        assertEquals(RecordingCommand.STOP, recordingCommand("Arrêter l’enregistrement"))
        assertEquals(RecordingCommand.PAUSE, recordingCommand("Pause screen recording"))
        assertEquals(RecordingCommand.RESUME, recordingCommand("Reprendre"))
        assertNull(recordingCommand("Open settings"))
        assertNull(recordingCommand("Stop notifications"))
        assertNull(recordingCommand(null))
    }

    @Test fun onlySourceDirectionCanChangeObservedPauseState() {
        assertTrue(observedRecordingPaused(setOf(RecordingCommand.RESUME), false))
        assertFalse(observedRecordingPaused(setOf(RecordingCommand.PAUSE), true))
        assertTrue(observedRecordingPaused(setOf(RecordingCommand.STOP), true))
        assertFalse(observedRecordingPaused(setOf(RecordingCommand.PAUSE, RecordingCommand.RESUME), false))
        assertTrue(observedRecordingPaused(emptySet(), true))
    }

    @Test fun failedOrAbsentLocalOperationDoesNotPublishOrCollapse() {
        var published = 0
        var collapsed = 0
        var failures = 0
        assertFalse(completeAcceptedAction({ applyConfirmedRecorderOperation(null, { published++ }) }) { collapsed++ })
        assertFalse(completeAcceptedAction({ applyConfirmedRecorderOperation({ throw IllegalStateException() }, { published++ }) { failures++ } }) { collapsed++ })
        assertEquals(0, published)
        assertEquals(0, collapsed)
        assertEquals(1, failures)
        assertTrue(completeAcceptedAction({ applyConfirmedRecorderOperation({}, { published++ }) }) { collapsed++ })
        assertEquals(1, published)
        assertEquals(1, collapsed)
    }

    @Test fun externalRecordingOrTorchRequestNeverCompletesUiWhenRejected() {
        var sent = 0
        var collapsed = 0
        assertFalse(completeAcceptedAction({ dispatchExternalAction(false, { sent++ }) }) { collapsed++ })
        assertFalse(completeAcceptedAction({ dispatchExternalAction(true, null) }) { collapsed++ })
        assertFalse(completeAcceptedAction({ dispatchExternalAction(true, { throw SecurityException() }) }) { collapsed++ })
        assertEquals(0, sent)
        assertEquals(0, collapsed)
        assertTrue(completeAcceptedAction({ dispatchExternalAction(true, { sent++ }) }) { collapsed++ })
        assertEquals(1, sent)
        assertEquals(1, collapsed)
    }
}
