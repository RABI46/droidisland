package com.droidisland.app.island

import com.droidisland.app.model.IslandPriority
import org.junit.Assert.assertEquals
import org.junit.Test

class ExpandedCardHeightTest {
    @Test
    fun shortCardsKeepSharedHeightAndMinimumInBothProfiles() {
        val short = listOf(
            IslandPriority.CALL, IslandPriority.SCREEN_RECORDING, IslandPriority.TIMER,
            IslandPriority.FPS, IslandPriority.RAM, IslandPriority.WEATHER,
            IslandPriority.NETWORK_SPEED, IslandPriority.ALARM,
        )
        for (primary in listOf(true, false)) {
            for (priority in short) {
                assertHeight(68f, priority, 0.5f, primary)
                assertHeight(156f, priority, 2f, primary)
            }
        }
    }

    @Test
    fun distinctActivityMinimaAndScalingArePreserved() {
        for (primary in listOf(true, false)) {
            assertHeight(154f, IslandPriority.CHARGING, 0.5f, primary)
            assertHeight(320f, IslandPriority.CHARGING, 2f, primary)
            assertHeight(140f, IslandPriority.PROGRESS, 0.5f, primary)
            assertHeight(292f, IslandPriority.PROGRESS, 2f, primary)
            assertHeight(84f, IslandPriority.FLASHLIGHT, 0.5f, primary)
            assertHeight(196f, IslandPriority.FLASHLIGHT, 2f, primary)
            assertHeight(136f, IslandPriority.POP_NOTIFICATION, 0.5f, primary, notificationBase = 222f)
            assertHeight(444f, IslandPriority.POP_NOTIFICATION, 2f, primary, notificationBase = 222f)
        }
    }

    @Test
    fun timerDuoTakesPrecedenceOverStopwatch() {
        for (primary in listOf(true, false)) {
            assertHeight(194f, IslandPriority.TIMER, 1f, primary, duo = true, stopwatch = true)
            assertHeight(150f, IslandPriority.TIMER, 0.5f, primary, duo = true)
            assertHeight(156f, IslandPriority.TIMER, 1f, primary, stopwatch = true)
            assertHeight(120f, IslandPriority.TIMER, 0.5f, primary, stopwatch = true)
            assertHeight(160f, IslandPriority.CHARGING, 1f, primary, duo = true, stopwatch = true)
        }
    }

    @Test
    fun mediaAndDefaultProfilesRemainIntentionallyDifferent() {
        val scale = 1.1f
        assertHeight(195f * scale + 24f * scale, IslandPriority.MEDIA, scale, true, lyrics = true)
        assertHeight(195f * scale + 0f, IslandPriority.MEDIA, scale, true)
        assertHeight(202f * scale, IslandPriority.MEDIA, scale, false, lyrics = true)
        assertHeight(180f * scale, IslandPriority.MEDIA, scale, false)
        for (priority in listOf(IslandPriority.IDLE, null)) {
            assertHeight(195f * scale, priority, scale, true, lyrics = true)
            assertHeight(180f * scale, priority, scale, false, lyrics = true)
            assertHeight(155f, priority, 0.5f, true)
            assertHeight(150f, priority, 0.5f, false)
        }
        assertHeight(155f, IslandPriority.MEDIA, 0.5f, true, lyrics = true)
        assertHeight(150f, IslandPriority.MEDIA, 0.5f, false, lyrics = true)
    }

    private fun assertHeight(
        expected: Float,
        priority: IslandPriority?,
        scale: Float,
        primary: Boolean,
        notificationBase: Float = 144f,
        duo: Boolean = false,
        stopwatch: Boolean = false,
        lyrics: Boolean = false,
    ) {
        assertEquals(
            expected,
            expandedCardHeightDp(priority, scale, notificationBase, duo, stopwatch, lyrics, primary),
            0f,
        )
    }
}
