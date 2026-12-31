package com.droidisland.app.island

import com.droidisland.app.model.IslandPriority
import org.junit.Assert.*
import org.junit.Test

class ExpandedSwipePolicyTest {
    @Test
    fun dismissalThresholdIsStrictAndSymmetricForOnlySupportedCards() {
        assertNull(expandedSwipeAction(IslandPriority.MEDIA, 160f))
        assertNull(expandedSwipeAction(IslandPriority.MEDIA, -160f))
        assertEquals(ExpandedSwipeAction.MEDIA, expandedSwipeAction(IslandPriority.MEDIA, 161f))
        assertEquals(ExpandedSwipeAction.NOTIFICATION, expandedSwipeAction(IslandPriority.POP_NOTIFICATION, -161f))
        assertEquals(ExpandedSwipeAction.PROGRESS, expandedSwipeAction(IslandPriority.PROGRESS, 161f))
        assertNull(expandedSwipeAction(IslandPriority.CALL, 1000f))
    }

    @Test
    fun resistantAndImmovableCardsKeepExistingDragFactors() {
        assertEquals(0f, expandedSwipeDelta(IslandPriority.FLASHLIGHT, 100f), 0.001f)
        for (priority in listOf(
            IslandPriority.CALL, IslandPriority.SCREEN_RECORDING, IslandPriority.FPS,
            IslandPriority.RAM, IslandPriority.WEATHER, IslandPriority.NETWORK_SPEED,
        )) {
            assertEquals(18f, expandedSwipeDelta(priority, 100f), 0.001f)
        }
        assertEquals(-100f, expandedSwipeDelta(IslandPriority.POP_NOTIFICATION, -100f), 0.001f)
    }

    @Test
    fun onlyAcceptedPrimaryNotificationOrProgressDismissalMayCollapse() {
        for (action in listOf(ExpandedSwipeAction.NOTIFICATION, ExpandedSwipeAction.PROGRESS)) {
            assertTrue(shouldCollapseAfterSwipe(action, primary = true, activeCount = 1, dismissed = true))
            assertFalse(shouldCollapseAfterSwipe(action, primary = false, activeCount = 1, dismissed = true))
            assertFalse(shouldCollapseAfterSwipe(action, primary = true, activeCount = 2, dismissed = true))
            assertFalse(shouldCollapseAfterSwipe(action, primary = true, activeCount = 1, dismissed = false))
        }
        assertFalse(shouldCollapseAfterSwipe(ExpandedSwipeAction.MEDIA, primary = true, activeCount = 1, dismissed = true))
    }
}
