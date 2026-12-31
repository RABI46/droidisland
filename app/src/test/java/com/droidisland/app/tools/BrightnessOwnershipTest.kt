package com.droidisland.app.tools

import org.junit.Assert.*
import org.junit.Test

class BrightnessOwnershipTest {
    private val routine = BrightnessRoutineDemand("evening", 100, 300)

    @Test
    fun scheduleWaitsForBatteryAndBatteryWaitsForEstablishedSchedule() {
        assertFalse(routineMayWrite(batteryBlocks = true, routineOwns = false))
        assertTrue(routineMayWrite(batteryBlocks = true, routineOwns = true))
        assertTrue(routineMayWrite(batteryBlocks = false, routineOwns = false))
    }

    @Test
    fun failedScheduleAcquireDoesNotOwnOrRestore() {
        val owner = BrightnessRoutineOwnership()
        val attempt = requireNotNull(owner.plan(routine, 250))
        owner.complete(attempt, false, 250)
        assertFalse(owner.hasOwnership)
        assertNull(owner.plan(null, 250))
        assertEquals(attempt, owner.plan(routine, 250))
    }

    @Test
    fun confirmedRoutineRetainsConfiguredRestorationAfterDeletionAndFailure() {
        val owner = BrightnessRoutineOwnership()
        val first = requireNotNull(owner.plan(routine, 250))
        owner.complete(first, true, 100)
        assertTrue(owner.hasOwnership)
        assertNull(owner.plan(routine, 100))
        val restore = requireNotNull(owner.plan(null, 100))
        assertEquals(300, restore.target)
        owner.complete(restore, false, 100)
        assertTrue(owner.hasOwnership)
        assertEquals(restore, owner.plan(null, 100))
        owner.complete(restore, true, 300)
        assertFalse(owner.hasOwnership)
    }

    @Test
    fun externalOrManualChangeDoesNotRestoreOrReacquireWithinDemand() {
        val owner = BrightnessRoutineOwnership()
        owner.complete(requireNotNull(owner.plan(routine, 250)), true, 100)
        assertNull(owner.plan(routine, 180))
        assertTrue(owner.suppressesAutomation)
        assertFalse(owner.hasOwnership)
        assertNull(owner.plan(routine, 180))
        assertNull(owner.plan(null, 180))
        assertFalse(owner.suppressesAutomation)
        assertNotNull(owner.plan(routine, 180))

        owner.yieldToManual(routine)
        assertNull(owner.plan(routine, 100))
        assertNull(owner.plan(null, 100))
    }

    @Test
    fun staleReadbackAndExplicitManualYieldNeverClaimBatteryBaseline() {
        var checkpoint = "v1:empty"
        val lease = BatterySettingLease(load = { checkpoint }, save = { checkpoint = it; true })
        val write = requireNotNull(lease.plan(200, true) { it / 2 })
        assertTrue(lease.begin(write))
        assertFalse(lease.yieldToManual(true))
        assertTrue(lease.complete(write, true, 100))
        assertTrue(lease.yieldToManual(true))
        assertEquals("v1:yield", checkpoint)
        assertFalse(lease.hasOwnership)
        assertNull(lease.plan(100, false) { it })
        assertEquals("v1:empty", checkpoint)
        assertNull(lease.plan(100, false) { it })
    }
}
