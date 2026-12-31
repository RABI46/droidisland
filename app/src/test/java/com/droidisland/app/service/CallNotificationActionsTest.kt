package com.droidisland.app.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CallNotificationActionsTest {
    @Test fun frenchHangUpIsSelectedEvenWithSpeakerLast() {
        assertEquals(0, findHangUpAction(listOf("Raccrocher", "Haut-parleur")))
    }

    @Test fun frenchApostrophesAndAccentsAreAccepted() {
        assertEquals(0, findHangUpAction(listOf("Mettre fin à l’appel", "Micro")))
        assertEquals(0, findHangUpAction(listOf("Terminer l'appel", "Micro")))
    }

    @Test fun explicitEnglishHangUpBeatsUnrelatedSendAction() {
        assertEquals(0, findHangUpAction(listOf("End call", "Send message")))
    }

    @Test fun unrecognizedActionsNeverBecomeHangUp() {
        assertNull(findHangUpAction(listOf("Preferences", "Speaker")))
        assertNull(findHangUpAction(listOf("Send message")))
        assertNull(findHangUpAction(listOf(null)))
    }

    @Test fun englishHangUpStillWorks() {
        assertEquals(1, findHangUpAction(listOf("Mute", "Hang up")))
    }

    @Test fun explicitAudioActionsReflectObservedDirection() {
        assertEquals(CallAudioAction.MUTE, callAudioAction("Mute"))
        assertEquals(CallAudioAction.UNMUTE, callAudioAction("Unmute"))
        assertEquals(CallAudioAction.SPEAKER_OFF, callAudioAction("Désactiver le haut-parleur"))
        assertEquals(CallAudioAction.SPEAKER_ON, callAudioAction("Activer le haut-parleur"))
        assertTrue(CallAudioAction.UNMUTE.highlighted)
        assertTrue(CallAudioAction.SPEAKER_OFF.highlighted)
        assertFalse(CallAudioAction.AUDIO_ROUTE.highlighted)
        assertNull(callAudioAction("Mute notifications"))
    }

    @Test fun microphoneActionTakesPriorityAndUnknownIsNotSelected() {
        assertEquals(1, findCallAudioAction(listOf("Speaker", "Unmute")))
        assertEquals(0, findCallAudioAction(listOf("Haut-parleur", "Hang up")))
        assertNull(findCallAudioAction(listOf("Mute notifications", "Hang up")))
    }

    @Test fun missingOrFailedDispatchIsNotAccepted() {
        assertFalse(dispatchExternalAction(true, null))
        var failureReported = false
        assertFalse(dispatchExternalAction(true, { error("rejected") }) { failureReported = true })
        assertTrue(failureReported)
        var dispatched = false
        assertTrue(dispatchExternalAction(true, { dispatched = true }))
        assertTrue(dispatched)
    }
}
