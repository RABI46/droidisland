package com.droidisland.app.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CallNotificationPhaseTest {
    private fun ongoing(
        phase: CallNotificationPhase? = null,
        titles: List<String> = listOf("Raccrocher"),
        text: String = "",
        subText: String = "",
        isCallCategory: Boolean = true,
    ) = isOngoingCallDetails(phase, titles, isCallCategory, true, text, subText)

    @Test fun androidOngoingCallWinsOverAnUnrelatedCustomActionLabel() {
        assertTrue(ongoing(CallNotificationPhase.ONGOING, listOf("Hang up", "Auto-answer settings")))
    }

    @Test fun ringingAndScreeningCallsStayOutEvenIfTheyHaveHangUp() {
        assertFalse(ongoing(CallNotificationPhase.INCOMING))
        assertFalse(ongoing(CallNotificationPhase.SCREENING))
    }

    @Test fun frenchLegacyRingingIsNotAnOngoingCall() {
        assertFalse(ongoing(titles = listOf("Répondre", "Refuser")))
        assertFalse(ongoing(titles = emptyList(), text = "Appel entrant"))
        assertFalse(ongoing(titles = emptyList(), subText = "Appel entrant"))
    }

    @Test fun legacyOngoingCallStillRecognized() {
        assertTrue(ongoing())
    }

    @Test fun callTypeAloneDoesNotMakeAnUnrelatedNotificationACall() {
        assertFalse(ongoing(CallNotificationPhase.ONGOING, titles = emptyList(), isCallCategory = false))
    }
}
