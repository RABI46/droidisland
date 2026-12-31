package com.droidisland.app.tools

import org.junit.Assert.*
import org.junit.Test

class NightLightOwnershipTest {
    private val none = NightLightDemand(false, false)
    private val schedule = NightLightDemand(true, false)
    private val app = NightLightDemand(false, true)
    private val both = NightLightDemand(true, true)

    @Test
    fun scheduleAndAppReleaseOnlyAfterLastOwner() {
        val owner = NightLightOwnership<Int>()
        assertEquals(1, owner.plan(schedule, 1, 0))
        owner.complete(1, true)
        assertNull(owner.plan(both, 1, 1))
        assertNull(owner.plan(app, 1, 1))
        assertEquals(0, owner.plan(none, 1, 1))
        owner.complete(0, true)
        assertNull(owner.plan(none, 1, 0))
    }

    @Test
    fun appThenSchedulePreservesOriginallyEnabledStateAndTemperature() {
        val activation = NightLightOwnership<Int>()
        val temperature = NightLightOwnership<Int>()
        assertNull(activation.plan(app, 1, 1))
        assertEquals(2600, temperature.plan(app, 2600, 3400))
        temperature.complete(2600, true)
        assertNull(temperature.plan(both, 2600, 2600))
        assertNull(temperature.plan(schedule, 2600, 2600))
        assertNull(activation.plan(none, 1, 1))
        assertEquals(3400, temperature.plan(none, 2600, 2600))
    }

    @Test
    fun unavailableObservationAndRejectedWriteCannotClaimOwnership() {
        val owner = NightLightOwnership<Int>()
        assertNull(owner.plan(schedule, 1, null))
        assertEquals(1, owner.plan(schedule, 1, 0))
        owner.complete(1, false)
        assertEquals(1, owner.plan(schedule, 1, 0))
        owner.complete(1, false)
        // If the value nevertheless changed, it was not confirmed by our write.
        assertNull(owner.plan(schedule, 1, 1))
        assertNull(owner.plan(none, 1, 1))
    }

    @Test
    fun explicitOrExternalManualChangeYieldsUntilAllDemandEnds() {
        val owner = NightLightOwnership<Int>()
        assertEquals(1, owner.plan(schedule, 1, 0))
        owner.complete(1, true)
        owner.yieldToManual(both)
        assertNull(owner.plan(app, 1, 0))
        assertNull(owner.plan(none, 1, 0))
        assertEquals(1, owner.plan(app, 1, 0))
        owner.complete(1, true)
        assertNull(owner.plan(app, 1, 0))
        assertNull(owner.plan(both, 1, 0))
        assertNull(owner.plan(none, 1, 0))
    }

    @Test
    fun releaseWithUnknownOrRejectedRestoreRetainsBaselineForRetry() {
        val owner = NightLightOwnership<Int>()
        assertEquals(1, owner.plan(both, 1, 0))
        owner.complete(1, true)
        assertNull(owner.plan(none, 1, null))
        assertEquals(0, owner.plan(none, 1, 1))
        owner.complete(0, false)
        assertEquals(0, owner.plan(none, 1, 1))
        owner.complete(0, true)
        assertNull(owner.plan(none, 1, 0))
    }

    @Test
    fun externalTemperatureChangeIsNotRestoredOver() {
        val owner = NightLightOwnership<Int>()
        assertEquals(2600, owner.plan(schedule, 2600, 3400))
        owner.complete(2600, true)
        assertNull(owner.plan(none, 2600, 3000))
        assertEquals(2600, owner.plan(app, 2600, 3000))
    }

    @Test
    fun temperaturePreservesExistingBoundedWarmthScale() {
        assertEquals(4082, nightLightTemperatureForPercent(-1))
        assertEquals(3339, nightLightTemperatureForPercent(50))
        assertEquals(2596, nightLightTemperatureForPercent(101))
    }
}
