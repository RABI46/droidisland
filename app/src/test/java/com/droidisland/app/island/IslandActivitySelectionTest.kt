package com.droidisland.app.island

import com.droidisland.app.model.IslandFeature
import com.droidisland.app.model.IslandPriority
import com.droidisland.app.model.IslandScene
import com.droidisland.app.model.IslandSettings
import org.junit.Assert.*
import org.junit.Test

class IslandActivitySelectionTest {
    private fun selection(
        settings: IslandSettings = IslandSettings(),
        signals: IslandPresentationSignals = IslandPresentationSignals(),
        installationPreview: Boolean = false,
        navigationProgress: Boolean = false,
        popIn: Boolean = false,
    ): IslandActivitySelection =
        IslandActivitySelection(settings, IslandPresentation(settings, signals), installationPreview, navigationProgress, popIn)

    @Test
    fun customOrderAndFeatureEligibilityAreRespected() {
        val settings = IslandSettings(featurePriorities = listOf(IslandFeature.MEDIA, IslandFeature.CALL), showMedia = false)
        val chosen = selection(settings, IslandPresentationSignals(call = true, mediaPlaying = true))
        assertEquals(listOf(IslandPriority.CALL), chosen.orderedPriorities)
        assertEquals(IslandPriority.CALL, chosen.primary)
        assertNull(chosen.secondary)
        assertFalse(chosen.dual)
    }

    @Test
    fun legacyOrderAndMultiPriorityPinningRemainDistinct() {
        val settings =
            IslandSettings(
                featurePriorities = listOf(IslandFeature.MEDIA, IslandFeature.PROGRESS, IslandFeature.CALL, IslandFeature.NOTIFICATION),
                showNotifications = true,
            )
        val chosen =
            selection(settings, IslandPresentationSignals(call = true, mediaPlaying = true, notification = true, progress = true), popIn = true)
        assertEquals(IslandPriority.MEDIA, chosen.primary)
        assertEquals(IslandPriority.POP_NOTIFICATION, chosen.secondary)
        assertEquals(
            listOf(IslandPriority.CALL, IslandPriority.POP_NOTIFICATION, IslandPriority.MEDIA, IslandPriority.PROGRESS),
            chosen.multiPriorities,
        )
        assertTrue(chosen.dual)
    }

    @Test
    fun tripNavigationIsPromotedButStillYieldsToCalls() {
        val settings = IslandSettings(activeScene = IslandScene.TRIP, featurePriorities = listOf(IslandFeature.MEDIA, IslandFeature.PROGRESS))
        val signals = IslandPresentationSignals(mediaPlaying = true, progress = true)
        assertEquals(IslandPriority.PROGRESS, selection(settings, signals, navigationProgress = true).primary)
        assertEquals(IslandPriority.MEDIA, selection(settings, signals, navigationProgress = false).primary)
        val withCall = selection(settings, signals.copy(call = true), navigationProgress = true)
        assertEquals(IslandPriority.CALL, withCall.primary)
        assertEquals(IslandPriority.PROGRESS, withCall.secondary)
    }

    @Test
    fun installationPreviewWinsWithoutARealCallAndSurvivesDisabledOrdinaryNotifications() {
        val settings = IslandSettings(showNotifications = false)
        val signals = IslandPresentationSignals(installationPreview = true, mediaPlaying = true)
        assertEquals(IslandPriority.POP_NOTIFICATION, selection(settings, signals, installationPreview = true).primary)
        assertEquals(IslandPriority.CALL, selection(settings, signals.copy(call = true), installationPreview = true).primary)
    }

    @Test
    fun twoProgressEntriesEnableMultiModeButTransientPresentationSuppressesMultipleActivities() {
        val signals = IslandPresentationSignals(mediaPlaying = true, progress = true)
        val ordinary = selection(signals = signals)
        assertTrue(ordinary.dual)
        assertTrue(ordinary.useMultiMode(2, 2))
        assertTrue(ordinary.useMultiMode(3, 1))
        assertFalse(ordinary.useMultiMode(2, 1))
        for (blocked in listOf(signals.copy(temporaryCharging = true), signals.copy(unlock = true))) {
            val chosen = selection(signals = blocked)
            assertFalse(chosen.dual)
            assertNull(chosen.secondary)
            assertFalse(chosen.useMultiMode(3, 2))
        }
    }

    @Test fun expansionReconciliationRespectsEligiblePersistentAndClockActivities() {
        assertEquals(
            ExpansionReconciliation.KEEP,
            reconcileExpandedActivity(IslandPriority.WEATHER, listOf(IslandPriority.WEATHER)),
        )
        assertEquals(
            ExpansionReconciliation.KEEP,
            reconcileExpandedActivity(IslandPriority.TIMER, listOf(IslandPriority.TIMER)),
        )
        assertEquals(
            ExpansionReconciliation.CLEAR_SELECTION,
            reconcileExpandedActivity(IslandPriority.PROGRESS, listOf(IslandPriority.WEATHER)),
        )
        assertEquals(
            ExpansionReconciliation.COLLAPSE,
            reconcileExpandedActivity(IslandPriority.CALL, listOf(IslandPriority.WEATHER)),
        )
        assertEquals(
            ExpansionReconciliation.COLLAPSE,
            reconcileExpandedActivity(IslandPriority.WEATHER, emptyList()),
        )
    }

}
