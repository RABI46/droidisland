package com.droidisland.app.ui.main

import com.droidisland.app.model.IslandScene
import com.droidisland.app.model.CutoutMode
import com.droidisland.app.model.IslandSettings
import com.droidisland.app.model.forActiveScene
import org.junit.Assert.*
import org.junit.Test

class CameraPlacementTest {
    @Test fun mapsCameraCentersToTheSamePhysicalAnchorAsTheOverlay() {
        for ((x, mode) in listOf(24f to CutoutMode.LEFT, 179f to CutoutMode.CENTER, 328f to CutoutMode.RIGHT)) {
            val p = CameraPlacement.fromCenter(x, 24f, width = 360f, height = 32)
            assertEquals(mode, p.mode)
            assertEquals(x, p.centerX(360f), 0.01f)
            assertEquals(8, p.top)
        }
    }

    @Test fun dragUsesExistingBackupAndSliderLimits() {
        val p = CameraPlacement.fromCenter(500f, 130f, width = 1000f, height = 30)
        assertEquals(60, p.top)
        assertEquals(0, CameraPlacement.fromCenter(500f, 0f, 1000f, 30).top)
        assertEquals(50, CameraPlacement.fromCenter(180f, 20f, 1000f, 30).offsetX)
    }

    @Test fun calibratorClampsEntirePillToScreen() {
        for (x in listOf(-40f, 0f, 28f, 180f, 330f, 400f)) {
            val p = CameraPlacement.fit(x, 100f, 360f, 120f, 180, 36)!!
            val left = p.leftX(360f, 180, 36)
            assertTrue(left >= 0f)
            assertTrue(left + 180 <= 360f)
            assertTrue(p.top + 36 <= 120f)
        }
    }

    @Test fun calibratorRejectsScreenTooSmallForPill() {
        assertNull(CameraPlacement.fit(80f, 18f, 100f, 80f, 180, 36))
        assertNull(CameraPlacement.fit(180f, 18f, 360f, 24f, 180, 36))
    }

    @Test fun fineNudgesStayOnSafeAnchorAndRetainBounds() {
        val p = CameraPlacement.fit(28f, 30f, 360f, 120f, 180, 36)!!
        assertEquals(CutoutMode.LEFT, p.mode)
        val moved = p.nudge(1, -1, 360f, 120f, 180, 36)!!
        assertEquals(p.offsetX + 1, moved.offsetX)
        assertEquals(p.top - 1, moved.top)
        val edge = moved.nudge(-500, -500, 360f, 120f, 180, 36)!!
        assertTrue(edge.leftX(360f, 180, 36) >= 0f)
        assertEquals(0, edge.top)
    }

    @Test fun sceneSwitchingAlwaysStartsFromPersonalPreferences() {
        val personal = IslandSettings(showNotifications = true, showInLandscape = false, droidbarHapticsEnabled = true)
        val night = personal.copy(activeScene = IslandScene.NIGHT).forActiveScene()
        assertFalse(night.showNotifications)
        assertFalse(night.droidbarHapticsEnabled)
        assertTrue(personal.copy(activeScene = IslandScene.TRIP).forActiveScene().showInLandscape)
        assertEquals(personal, personal.forActiveScene())
    }
}
