package com.droidisland.app.ui.main

import com.droidisland.app.model.IslandScene
import com.droidisland.app.model.IslandSettings
import com.droidisland.app.model.forActiveScene
import org.junit.Assert.*
import org.junit.Test

class CameraPlacementTest {
    @Test fun mapsCameraCentersToTheSamePhysicalAnchorAsTheOverlay() {
        for ((x, mode) in listOf(24f to CutoutModeOption.LEFT, 179f to CutoutModeOption.CENTER, 328f to CutoutModeOption.RIGHT)) {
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

    @Test fun sceneSwitchingAlwaysStartsFromPersonalPreferences() {
        val personal = IslandSettings(showNotifications = true, showInLandscape = false, droidbarHapticsEnabled = true)
        val night = personal.copy(activeScene = IslandScene.NIGHT).forActiveScene()
        assertFalse(night.showNotifications)
        assertFalse(night.droidbarHapticsEnabled)
        assertTrue(personal.copy(activeScene = IslandScene.TRIP).forActiveScene().showInLandscape)
        assertEquals(personal, personal.forActiveScene())
    }
}
