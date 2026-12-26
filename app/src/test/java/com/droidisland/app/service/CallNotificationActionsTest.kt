package com.droidisland.app.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
}
