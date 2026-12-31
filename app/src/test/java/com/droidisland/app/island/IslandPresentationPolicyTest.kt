package com.droidisland.app.island

import com.droidisland.app.island.clock.ClockTarget
import com.droidisland.app.model.IslandSettings
import org.junit.Assert.*
import org.junit.Test

class IslandPresentationPolicyTest {
    private val defaults = IslandSettings()

    @Test
    fun titlelessPlayingMediaOccupiesVisibleTouchableCompactWindow() {
        val playing = IslandPresentationSignals(mediaPlaying = true)
        val presentation = IslandPresentation(defaults, playing)
        assertTrue(presentation.media)
        assertTrue(presentation.occupied)
        assertTrue(presentation.compactVisible)
        assertTrue(presentation.compactTouchable)
        assertFalse(IslandPresentation(defaults.copy(showMedia = false), playing).compactVisible)
    }

    @Test
    fun pausedMediaRequiresTitleAndPauseSetting() {
        val paused = IslandPresentationSignals(mediaHasTitle = true)
        assertTrue(IslandPresentation(defaults, paused).media)
        assertFalse(IslandPresentation(defaults.copy(dismissMediaOnPause = true), paused).media)
        assertFalse(IslandPresentation(defaults, IslandPresentationSignals()).media)
        assertTrue(IslandPresentation(defaults.copy(dismissMediaOnPause = true), paused.copy(mediaPlaying = true)).media)
    }

    @Test
    fun installationPreviewIsVisibleWithNotificationsDisabled() {
        val settings = defaults.copy(showNotifications = false)
        assertFalse(IslandPresentation(settings, IslandPresentationSignals(notification = true)).occupied)
        val preview = IslandPresentation(settings, IslandPresentationSignals(installationPreview = true))
        assertTrue(preview.notification)
        assertTrue(preview.compactVisible)
        assertTrue(preview.compactTouchable)
        assertFalse(IslandPresentation(settings, IslandPresentationSignals(installationPreview = true, locked = true)).compactVisible)
    }

    @Test
    fun orientationAndModeGateBothWindowAndTouchEvenWithActiveContent() {
        val active = IslandPresentationSignals(mediaPlaying = true, alertAllowed = true)
        val hidden = listOf(
            IslandPresentation(defaults, active.copy(landscape = true)),
            IslandPresentation(defaults, active.copy(locked = true)),
            IslandPresentation(defaults, active.copy(modeHidden = true)),
            IslandPresentation(defaults.copy(isEnabled = false), active),
        )
        for (presentation in hidden) {
            assertFalse(presentation.allowed)
            assertFalse(presentation.compactVisible)
            assertFalse(presentation.compactTouchable)
            assertFalse(presentation.expandedTouchable)
        }
        assertTrue(IslandPresentation(defaults.copy(showInLandscape = true), active.copy(landscape = true)).compactTouchable)
    }

    @Test
    fun expandedLandscapeRetainsFullScreenGuardButNeverOverridesLockOrPause() {
        val expanded = IslandPresentationSignals(expanded = true, landscape = true, mediaPlaying = true, alertAllowed = true)
        val presentation = IslandPresentation(defaults, expanded)
        assertTrue(presentation.allowed)
        assertTrue(presentation.expandedTouchable)
        assertFalse(presentation.compactVisible)
        assertFalse(presentation.compactTouchable)
        assertFalse(presentation.compactAlert)
        assertFalse(IslandPresentation(defaults, expanded.copy(locked = true)).expandedTouchable)
        assertFalse(IslandPresentation(defaults, expanded.copy(modeHidden = true)).expandedTouchable)
    }

    @Test
    fun discreetModeDoesNotDisplaceActivityButRequestsPrivacyRedaction() {
        val active = IslandPresentationSignals(notification = true, call = true)
        val settings = defaults.copy(showNotifications = true)
        val normal = IslandPresentation(settings, active)
        val discreet = IslandPresentation(settings, active.copy(discreet = true))
        assertFalse(normal.redactPrivateContent)
        assertTrue(discreet.redactPrivateContent)
        assertEquals(normal.call, discreet.call)
        assertEquals(normal.notification, discreet.notification)
        assertEquals(normal.compactTouchable, discreet.compactTouchable)
    }

    @Test
    fun persistentWidgetsAndChargeOccupyWithoutOtherActivities() {
        val noActivity = IslandPresentationSignals()
        for (settings in listOf(defaults.copy(showFps = true), defaults.copy(showRam = true), defaults.copy(showWeather = true), defaults.copy(showNetworkSpeed = true))) {
            val presentation = IslandPresentation(settings, noActivity)
            assertTrue(presentation.hasPersistent)
            assertTrue(presentation.compactTouchable)
        }
        assertTrue(IslandPresentation(defaults, noActivity.copy(alarm = true)).hasPersistent)
        val charging = IslandPresentation(defaults.copy(persistentCharging = true, showCharging = false), noActivity.copy(temporaryCharging = true, persistentCharging = true))
        assertFalse(charging.temporaryCharging)
        assertTrue(charging.persistentCharging)
        assertTrue(charging.compactTouchable)
    }

    @Test
    fun idlePillAndStandaloneAlertAreVisibleButClickThrough() {
        val idle = IslandPresentation(defaults.copy(alwaysShowPill = true), IslandPresentationSignals())
        assertTrue(idle.compactVisible)
        assertFalse(idle.compactTouchable)
        val alert = IslandPresentation(defaults, IslandPresentationSignals(alertAllowed = true))
        assertTrue(alert.compactVisible)
        assertTrue(alert.compactAlert)
        assertFalse(alert.compactPill)
        assertFalse(alert.compactTouchable)
    }

    @Test
    fun timerAndTransientStatusRespectExistingEligibilityAndPrecedence() {
        val clocks = IslandPresentationSignals(externalTimer = true, localTimer = true, stopwatch = true)
        assertEquals(ClockTarget.EXTERNAL_TIMER, IslandPresentation(defaults, clocks).clock)
        assertEquals(ClockTarget.STOPWATCH, IslandPresentation(defaults.copy(showTimer = false), clocks).clock)
        val statuses = IslandPresentationSignals(temporaryCharging = true, unlock = true, bluetooth = true, ringer = true)
        val charging = IslandPresentation(defaults, statuses)
        assertTrue(charging.temporaryCharging)
        assertFalse(charging.unlock || charging.bluetooth || charging.ringer)
        val unlocked = IslandPresentation(defaults.copy(showCharging = false), statuses)
        assertTrue(unlocked.unlock)
        assertFalse(unlocked.bluetooth || unlocked.ringer)
    }
}
