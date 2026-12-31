package com.droidisland.app.island.quicktools.power

import org.junit.Assert.*
import org.junit.Test

class ChargeSleepPolicyTest {
    @Test fun thresholdCrossingWithValidatedBatteryAndActualCharging() {
        assertTrue(evaluateChargeAlert(true, true, true, 80, 80, false).shouldNotify)
        assertTrue(evaluateChargeAlert(true, true, true, 91, 80, false).shouldNotify)
        assertFalse(evaluateChargeAlert(true, true, true, 79, 80, false).shouldNotify)
        assertFalse(evaluateChargeAlert(true, true, false, 85, 80, false).shouldNotify)
        assertFalse(evaluateChargeAlert(true, true, true, null, 80, false).shouldNotify)
        assertFalse(evaluateChargeAlert(true, true, true, 101, 80, false).shouldNotify)
        assertFalse(evaluateChargeAlert(false, true, true, 90, 80, false).shouldNotify)
    }

    @Test fun unplugResetsThereIsNoSecondNotificationWhileStillConnected() {
        assertFalse(evaluateChargeAlert(true, true, true, 91, 80, true).shouldNotify)
        assertTrue(evaluateChargeAlert(true, true, false, 79, 80, true).sent)
        assertFalse(evaluateChargeAlert(true, false, false, 81, 80, true).sent)
    }

    @Test fun onlyApprovedSleepDurationsAreAcceptedWithMonotonicDeadline() {
        assertEquals(901_000L, sleepDeadline(1_000L, 15))
        assertEquals(1_801_000L, sleepDeadline(1_000L, 30))
        assertEquals(3_601_000L, sleepDeadline(1_000L, 60))
        assertNull(sleepDeadline(1_000L, 24))
        assertNull(sleepDeadline(Long.MAX_VALUE, 15))
    }

    @Test fun sleepOnlyExpiresAtDeadlineAndClearingPreventsExpiry() {
        assertFalse(sleepExpired(900_000L, 899_999L))
        assertTrue(sleepExpired(900_000L, 900_000L))
        assertTrue(sleepExpired(900_000L, 1_000_000L))
        assertFalse(sleepExpired(null, 1_000_000L))
    }
}
