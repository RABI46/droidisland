package com.droidisland.app.island

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AcceptedActionTest {
    @Test fun refusedLaunchLeavesNotificationVisible() {
        var completed = 0
        assertFalse(completeAcceptedAction({ false }) { completed++ })
        assertEquals(0, completed)
    }

    @Test fun acceptedLaunchDismissesExactlyOnce() {
        var completed = 0
        assertTrue(completeAcceptedAction({ true }) { completed++ })
        assertEquals(1, completed)
    }
}
