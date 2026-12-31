package com.droidisland.app.tools

import org.junit.Assert.*
import org.junit.Test

class ForegroundObservationTest {
    private val own = "example.owner"
    private val app = "example.target"

    @Test
    fun transientWindowsRetainAppButExplicitLossReleasesIt() {
        assertEquals(app, retainForegroundObservation(null, app, own))
        assertEquals(app, retainForegroundObservation(app, own, own))
        assertEquals(app, retainForegroundObservation(app, "com.android.systemui", own))
        assertNull(retainForegroundObservation(app, null, own))
        assertNull(retainForegroundObservation(app, "", own))
        assertNull(retainForegroundObservation(null, "com.android.systemui", own))
        assertEquals("example.next", retainForegroundObservation(app, "example.next", own))
    }

    @Test
    fun disconnectedObservationReleasesBothOwnedValues() {
        var foreground: String? = null
        var volume = 7
        var night = 0
        val volumeOwner = PerAppVolumeOwnership()
        val nightOwner = NightLightOwnership<Int>()
        fun observe(observation: String?) {
            foreground = retainForegroundObservation(foreground, observation, own)
            val active = foreground == app
            volumeOwner.reconcile(2.takeIf { active }, volume) { requested -> volume = requested; true }
            val demand = NightLightDemand(schedule = false, app = active)
            nightOwner.plan(demand, 1, night)?.let { requested ->
                night = requested
                nightOwner.complete(requested, true)
            }
        }
        observe(app)
        observe("com.android.systemui")
        assertEquals(2, volume)
        assertEquals(1, night)
        observe(null)
        assertEquals(7, volume)
        assertEquals(0, night)
        observe(own)
        assertEquals(7, volume)
        assertEquals(0, night)
    }

    @Test
    fun disconnectDoesNotRestoreOverAnExternalVolumeAdjustment() {
        val owner = PerAppVolumeOwnership()
        var volume = 7
        owner.reconcile(2, volume) { requested -> volume = requested; true }
        volume = 5
        val released = retainForegroundObservation(app, null, own)
        owner.reconcile(2.takeIf { released == app }, volume) { requested -> volume = requested; true }
        assertEquals(5, volume)
    }

    @Test
    fun screenOffInvalidatesEvenWithoutKeyguardAndDoesNotEndScheduleOwner() {
        val owner = NightLightOwnership<Int>()
        var actual = 0
        fun reconcile(schedule: Boolean, app: Boolean) {
            owner.plan(NightLightDemand(schedule, app), 1, actual)?.let {
                actual = it
                owner.complete(it, true)
            }
        }
        val visible = com.droidisland.app.service.DeviceVisibility(true, false)
        val screenOff = com.droidisland.app.service.DeviceVisibility(false, false)
        assertTrue(visible.unlocked)
        assertTrue(screenOff.lockedForPrivacy)
        assertTrue(com.droidisland.app.service.DeviceVisibility(null, false).lockedForPrivacy)
        assertFalse(com.droidisland.app.service.DeviceVisibility(null, false).confirmedLocked)
        assertTrue(screenOff.confirmedLocked)
        assertTrue(com.droidisland.app.service.DeviceVisibility(true, null).lockedForPrivacy)
        var foreground = retainForegroundObservation(null, app, own)
        reconcile(schedule = true, app = foreground == app)
        assertEquals(1, actual)
        foreground = retainForegroundObservation(foreground, app.takeIf { screenOff.unlocked }, own)
        assertNull(foreground)
        reconcile(schedule = true, app = foreground == app)
        assertEquals(1, actual)
        // Unlocking into a transient window cannot recreate an invalidated app owner.
        foreground = retainForegroundObservation(foreground, "com.android.systemui", own)
        assertNull(foreground)
        reconcile(schedule = false, app = foreground == app)
        assertEquals(0, actual)
    }
}
