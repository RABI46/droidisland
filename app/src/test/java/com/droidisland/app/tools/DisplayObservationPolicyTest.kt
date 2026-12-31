package com.droidisland.app.tools

import org.junit.Assert.*
import org.junit.Test

class DisplayObservationPolicyTest {
    @Test
    fun unknownOrInvalidBrightnessDoesNotBecomeARealPercentage() {
        assertNull(observedBrightnessPercent(null))
        assertNull(observedBrightnessPercent(-1))
        assertNull(observedBrightnessPercent(256))
        assertEquals(0, observedBrightnessPercent(0))
        assertEquals(50, observedBrightnessPercent(128))
        assertEquals(100, observedBrightnessPercent(255))
    }

    @Test
    fun timeoutSelectionRequiresActualObservationAndValidIndex() {
        val steps = listOf(15_000, 30_000, 60_000)
        assertNull(observedScreenTimeout(null))
        assertNull(observedScreenTimeout(-1))
        assertEquals(45_000, observedScreenTimeout(45_000))
        assertNull(closestTimeoutIndex(steps, null))
        assertEquals(1, closestTimeoutIndex(steps, 35_000))
        assertEquals(2, closestTimeoutIndex(steps, Int.MAX_VALUE))
        assertNull(timeoutValueAtIndex(steps, -1))
        assertNull(timeoutValueAtIndex(steps, steps.size))
        assertEquals(60_000, timeoutValueAtIndex(steps, 2))
    }

    @Test
    fun animationReadsRejectMissingAndNonFiniteValuesButRetainActualScale() {
        assertNull(observedAnimationScale(null))
        assertNull(observedAnimationScale(Float.NaN))
        assertNull(observedAnimationScale(Float.POSITIVE_INFINITY))
        assertNull(observedAnimationScale(-1f))
        assertEquals(0f, observedAnimationScale(0f))
        assertEquals(5f, observedAnimationScale(5f))
    }

    @Test
    fun alwaysOnDisplayUsesFallbackOnlyForAbsentPrimary() {
        assertEquals(true, observeAod("1") { error("unexpected fallback") }?.enabled)
        assertEquals(false, observeAod("0") { error("unexpected fallback") }?.enabled)
        assertNull(observeAod("bad") { error("unexpected fallback") }?.enabled)
        assertEquals(true, observeAod(null) { "1" }?.enabled)
        assertEquals(false, observeAod("-1") { "0" }?.enabled)
        assertNull(observeAod(null) { null }?.enabled)
        assertNull(observeAod(null) { "2" }?.enabled)
    }

    @Test
    fun writeConfirmationRequiresTheSameObservedAuthority() {
        val primary = observeAod("0") { error("must not read OEM") }!!
        val oem = observeAod(null) { "0" }!!
        assertEquals(AodAuthority.SECURE, primary.authority)
        assertEquals(AodAuthority.OEM, oem.authority)
        assertFalse(confirmsAodWrite(oem.authority, true, observeAod("1") { "1" }))
        assertFalse(confirmsAodWrite(primary.authority, true, observeAod(null) { "1" }))
        assertTrue(confirmsAodWrite(oem.authority, true, observeAod("-1") { "1" }))
        assertFalse(confirmsAodWrite(oem.authority, true, oem))
        assertFalse(confirmsAodWrite(oem.authority, true, null))
        assertNull(observeAod(null) { "bad" })
        assertNull(observeAod("bad") { error("must not use fallback") })
    }

    @Test
    fun nightLightObservationNeverTreatsUnknownAsOff() {
        assertNull(observedNightLightActivation(null))
        assertNull(observedNightLightActivation(-1))
        assertNull(observedNightLightActivation(2))
        assertEquals(false, observedNightLightActivation(0))
        assertEquals(true, observedNightLightActivation(1))
    }
}
