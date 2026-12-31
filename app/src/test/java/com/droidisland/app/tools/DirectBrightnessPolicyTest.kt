package com.droidisland.app.tools

import org.junit.Assert.*
import org.junit.Test

class DirectBrightnessPolicyTest {
    @Test fun taskKeepsTruncatingPercentAndMayRequestManualMode() {
        val plan = requireNotNull(directBrightnessPlan(DirectBrightnessRequest.TaskPercent(50), brightnessSetting(200, 1)))
        assertEquals(127, brightnessRaw(plan.target))
        assertEquals(0, brightnessMode(plan.target))
        assertFalse(plan.preserveManualMode)
        assertNull(plan.expected)
        assertEquals(0, brightnessRaw(requireNotNull(directBrightnessPlan(DirectBrightnessRequest.TaskPercent(0), null)).target))
    }

    @Test fun quickSliderRequiresObservedManualModeAndNeverWritesZero() {
        assertNull(directBrightnessPlan(DirectBrightnessRequest.QuickSliderRaw(100), null))
        assertNull(directBrightnessPlan(DirectBrightnessRequest.QuickSliderRaw(100), brightnessSetting(100, 1)))
        val observed = brightnessSetting(100, 0)
        val plan = requireNotNull(directBrightnessPlan(DirectBrightnessRequest.QuickSliderRaw(0), observed))
        assertEquals(observed, plan.expected)
        assertTrue(plan.preserveManualMode)
        assertEquals(1, brightnessRaw(plan.target))
    }

    @Test fun eitherPendingOwnerBlocksManualReservation() {
        assertTrue(manualBrightnessMayStart(false, false, true))
        assertFalse(manualBrightnessMayStart(true, false, true))
        assertFalse(manualBrightnessMayStart(false, true, true))
        assertFalse(manualBrightnessMayStart(false, false, false))
    }

    @Test fun manualYieldPreventsBothAutomaticRestorePaths() {
        val routine = BrightnessRoutineDemand("evening", 100, 300)
        val routineOwner = BrightnessRoutineOwnership()
        routineOwner.complete(requireNotNull(routineOwner.plan(routine, 250)), true, 100)
        routineOwner.yieldToManual(routine)
        assertNull(routineOwner.plan(routine, 100))
        assertNull(routineOwner.plan(null, 100))

        var checkpoint = "v1:200:100"
        var canPersist = false
        val battery = BatterySettingLease(load = { checkpoint }, save = { value ->
            if (canPersist) checkpoint = value
            canPersist
        })
        assertTrue(battery.hasOwnership)
        assertFalse(battery.yieldToManual(true))
        assertTrue(battery.hasOwnership) // The manager must reject manual writes here.
        canPersist = true
        val recovered = BatterySettingLease(load = { checkpoint }, save = { checkpoint = it; true })
        assertTrue(recovered.yieldToManual(true))
        assertEquals("v1:yield", checkpoint)
        assertNull(recovered.plan(100, false) { it })
    }

    @Test fun acceptedWithoutReadbackIsNotConfirmed() {
        assertEquals(BrightnessRequestOutcome.REJECTED, brightnessRequestOutcome(false, false))
        assertEquals(BrightnessRequestOutcome.UNVERIFIED, brightnessRequestOutcome(true, false))
        assertEquals(BrightnessRequestOutcome.CONFIRMED, brightnessRequestOutcome(true, true))
    }
}
