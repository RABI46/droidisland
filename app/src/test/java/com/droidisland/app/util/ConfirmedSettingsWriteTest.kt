package com.droidisland.app.util

import org.junit.Assert.*
import org.junit.Test

class ConfirmedSettingsWriteTest {
    @Test
    fun confirmedDirectWriteDoesNotRunFallback() {
        var fallbackCalls = 0
        assertTrue(confirmSettingsWrite({ true }, { fallbackCalls++; true }, { true }))
        assertEquals(0, fallbackCalls)
    }

    @Test
    fun rejectedDirectWriteUsesOnlyConfirmedFallback() {
        var stored = 1
        assertTrue(confirmSettingsWrite({ false }, { stored = 2; true }, { stored == 2 }))
        assertEquals(2, stored)
    }

    @Test
    fun successfulReturnWithoutMatchingReadBackIsFailure() {
        assertFalse(confirmSettingsWrite({ true }, { true }, { false }))
    }

    @Test
    fun exceptionCanFallBackButFailedFallbackIsStillFailure() {
        assertFalse(confirmSettingsWrite({ error("direct failed") }, { false }, { true }))
        var readBackAttempt = 0
        assertTrue(confirmSettingsWrite({ true }, { true }, { readBackAttempt++ > 0 }))
    }

    @Test
    fun failedObservationIsUnknownRatherThanVisibleOrPreviouslyHidden() {
        assertEquals(true, observeStatusBarHidden { "battery,wifi,clock" })
        assertNull(observeStatusBarHidden { throw SecurityException("synthetic read failure") })
        assertEquals(false, observeStatusBarHidden { null })
        assertEquals(false, observeStatusBarHidden { "battery,wifi" })
    }

    @Test
    fun unknownObservationCannotInventANewRestorationSnapshot() {
        assertFalse(statusBarWriteMayProceed(null, backupPending = false))
        assertTrue(statusBarWriteMayProceed(null, backupPending = true))
        assertTrue(statusBarWriteMayProceed(false, backupPending = false))
        assertTrue(statusBarWriteMayProceed(true, backupPending = false))
    }

    @Test
    fun hiddenDetectionAcceptsDuoWithoutClockAndUsesExactSlots() {
        assertTrue(statusBarBlacklistIndicatesHidden("battery,wifi,clock"))
        assertTrue(statusBarBlacklistIndicatesHidden("battery,wifi,notification_icons"))
        assertFalse(statusBarBlacklistIndicatesHidden("bluetooth_battery,wifi,notification_icons"))
        assertFalse(statusBarBlacklistIndicatesHidden("battery,wifi"))
        assertFalse(statusBarBlacklistIndicatesHidden(null))
    }
}
