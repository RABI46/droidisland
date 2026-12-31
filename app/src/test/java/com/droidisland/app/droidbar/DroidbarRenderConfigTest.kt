package com.droidisland.app.droidbar

import com.droidisland.app.model.DroidbarEdgeSide
import com.droidisland.app.model.DroidbarElementShape
import com.droidisland.app.model.DroidbarLayoutMode
import com.droidisland.app.model.IslandScene
import com.droidisland.app.model.IslandSettings
import com.droidisland.app.model.forActiveScene
import com.droidisland.app.tasks.TaskShortcut
import org.junit.Assert.*
import org.junit.Test

class DroidbarRenderConfigTest {
    @Test
    fun defaultsKeepSixControlsInTheirExistingOrderAndSceneTile() {
        val config = IslandSettings().toDroidbarRenderConfig()
        assertEquals(
            listOf(
                DroidbarControl.FLASHLIGHT,
                DroidbarControl.RING_MODE,
                DroidbarControl.SCREENSHOT,
                DroidbarControl.WIFI,
                DroidbarControl.MOBILE_DATA,
                DroidbarControl.ASSISTANT,
            ),
            config.controls,
        )
        assertEquals(7, config.controlCount(null, false))
        assertEquals(8, config.controlCount(null, true))
        assertSame(DroidbarAppSelection.MostUsed, config.apps)
    }

    @Test
    fun everyEnabledFlagProducesItsOwnTileIncludingBothMediaControls() {
        val settings =
            IslandSettings(
                droidbarShowMediaControls = true,
                droidbarShowScreenLock = true,
                droidbarShowPowerMenu = true,
                droidbarShowAutoRotate = true,
                droidbarShowDnd = true,
                droidbarShowAirplaneMode = true,
                droidbarShowBluetooth = true,
            )
        val config = settings.toDroidbarRenderConfig()
        assertEquals(DroidbarControl.entries.toList(), config.controls)
        assertEquals(15, config.controlCount(null, false))
        assertEquals(5, config.controlCount(3, true))
        assertEquals(1, config.controlCount(0, false))
        val disabled =
            settings.copy(
                droidbarShowFlashlight = false,
                droidbarShowRingMode = false,
                droidbarShowScreenshot = false,
                droidbarShowWifi = false,
                droidbarShowMobileData = false,
                droidbarShowAssistant = false,
                droidbarShowScreenLock = false,
                droidbarShowPowerMenu = false,
                droidbarShowAutoRotate = false,
                droidbarShowDnd = false,
                droidbarShowAirplaneMode = false,
                droidbarShowBluetooth = false,
            ).toDroidbarRenderConfig()
        assertEquals(listOf(DroidbarControl.PLAY_PAUSE, DroidbarControl.NEXT_TRACK), disabled.controls)
        assertEquals(3, disabled.controlCount(null, false))
    }

    @Test
    fun appearanceLayoutAndLegacyGridVariantAreProjectedWithoutChangingSettings() {
        val settings =
            IslandSettings(
                droidbarBackgroundOpacity = 0.25f,
                droidbarCornerRadiusDp = 31,
                droidbarElementShape = DroidbarElementShape.FLOWER,
                droidbarHapticsEnabled = false,
                droidbarEdgeSide = DroidbarEdgeSide.LEFT,
                droidbarLayoutMode = DroidbarLayoutMode.GRID_3,
                droidbarMaxHeightDp = 420,
                droidbarYOffsetDp = -15,
                droidbarThreeColumnGridEnabled = false,
            )
        val config = settings.toDroidbarRenderConfig()
        assertEquals(DroidbarAppearance(0.25f, 31, DroidbarElementShape.FLOWER, false), config.appearance)
        assertEquals(DroidbarLayout(DroidbarEdgeSide.LEFT, DroidbarLayoutMode.LIST, 420, -15), config.layout)
        assertEquals(DroidbarLayoutMode.GRID_3, settings.droidbarLayoutMode)
        assertEquals(DroidbarLayoutMode.GRID_3, settings.copy(droidbarThreeColumnGridEnabled = true).toDroidbarRenderConfig().layout.mode)
        for (mode in listOf(DroidbarLayoutMode.LIST, DroidbarLayoutMode.GRID_2, DroidbarLayoutMode.HORIZONTAL)) {
            assertEquals(mode, settings.copy(droidbarLayoutMode = mode).toDroidbarRenderConfig().layout.mode)
        }
    }

    @Test
    fun customAppVariantPreservesOrderAndLegacyShortcutSelectionPreservesRepositoryOrder() {
        val settings =
            IslandSettings(
                droidbarUseMostUsedApps = false,
                droidbarCustomApps = listOf("two", "one", "two"),
                droidbarShortcutIds = listOf("legacy", "broken", "legacy"),
            )
        val config = settings.toDroidbarRenderConfig()
        assertEquals(DroidbarAppSelection.Custom(listOf("two", "one", "two")), config.apps)
        val ordinary = TaskShortcut(id = "ordinary", name = "Visible", showInDroidbar = true)
        val legacy = TaskShortcut(id = "legacy", name = "Legacy")
        val unrelated = TaskShortcut(id = "unrelated", name = "Hidden")
        val broken = TaskShortcut(id = "broken", name = "Broken", invalidSourceJson = "{}")
        assertEquals(listOf(ordinary, legacy), config.visibleShortcuts(listOf(ordinary, unrelated, broken, legacy)))
        assertSame(DroidbarAppSelection.MostUsed, settings.copy(droidbarUseMostUsedApps = true).toDroidbarRenderConfig().apps)
    }

    @Test
    fun sceneIsSeparateAndOnlyEffectiveDroidbarPreferencesAffectRendererProjection() {
        val settings = IslandSettings()
        val normal = settings.toDroidbarRenderConfig()
        val irrelevant = settings.copy(showMedia = false, widthDp = 250, blockedPackages = setOf("hidden"))
        assertEquals(normal, irrelevant.toDroidbarRenderConfig())
        assertEquals(normal, settings.copy(activeScene = IslandScene.TRIP).forActiveScene().toDroidbarRenderConfig())
        assertEquals(normal, settings.copy(activeScene = IslandScene.WORK).forActiveScene().toDroidbarRenderConfig())
        val night = settings.copy(activeScene = IslandScene.NIGHT).forActiveScene().toDroidbarRenderConfig()
        assertFalse(night.appearance.hapticsEnabled)
        assertEquals(normal.copy(appearance = normal.appearance.copy(hapticsEnabled = false)), night)
    }
}
