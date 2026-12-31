package com.droidisland.app.tools

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LightingEventLifetimeTest {
    private fun event(durationMs: Long = 1_000L) = ActiveLightingEvent(
        id = 42L,
        style = NotificationLightingStyle.OUTLINE,
        colorArgb = 0xFF112233L,
        cornerRadiusDp = 12,
        thicknessDp = 6f,
        durationMs = durationMs,
        animationSpeed = 1f,
        repeatCount = 1,
    )

    @Test
    fun replacingEventCancelsOldExpirationEvenWithIdenticalInputId() = runTest {
        val lifetime = LightingEventLifetime(this)
        lifetime.publish(event())
        val first = lifetime.activeEvent.value!!
        advanceTimeBy(500)
        lifetime.publish(event())
        val second = lifetime.activeEvent.value!!
        assertNotEquals(first.id, second.id)
        advanceTimeBy(750)
        runCurrent()
        assertEquals(second, lifetime.activeEvent.value)
        advanceTimeBy(500)
        runCurrent()
        assertNull(lifetime.activeEvent.value)
    }

    @Test
    fun explicitClearCancelsPendingExpirationAndDoesNotAffectReplacement() = runTest {
        val lifetime = LightingEventLifetime(this)
        lifetime.publish(event())
        lifetime.clear()
        assertNull(lifetime.activeEvent.value)
        lifetime.publish(event(2_000))
        val replacement = lifetime.activeEvent.value
        advanceTimeBy(1_250)
        runCurrent()
        assertEquals(replacement, lifetime.activeEvent.value)
        advanceTimeBy(1_000)
        runCurrent()
        assertNull(lifetime.activeEvent.value)
    }

    @Test
    fun scopeCancellationClearsOwnedEvent() = runTest {
        val scope = TestScope(testScheduler)
        val lifetime = LightingEventLifetime(scope)
        lifetime.publish(event())
        scope.cancel()
        runCurrent()
        assertNull(lifetime.activeEvent.value)
    }

    @Test
    fun screenPolicyKeepsLockAndInteractiveOptionsIndependent() {
        val config = NotificationLightingConfig(showWhenScreenOn = false, showOnLockScreen = true)
        assertFalse(lightingScreenAllows(config, isInteractive = true, isLocked = false))
        assertTrue(lightingScreenAllows(config, isInteractive = true, isLocked = true))
        assertTrue(lightingScreenAllows(config, isInteractive = false, isLocked = false))
        val noLock = config.copy(showWhenScreenOn = true, showOnLockScreen = false)
        assertFalse(lightingScreenAllows(noLock, isInteractive = false, isLocked = true))
        assertTrue(lightingScreenAllows(noLock, isInteractive = true, isLocked = false))
    }
}
