package com.droidisland.app.droidbar

import com.droidisland.app.model.DroidbarEdgeSide
import com.droidisland.app.model.DroidbarElementShape
import com.droidisland.app.model.DroidbarLayoutMode
import com.droidisland.app.model.IslandSettings
import com.droidisland.app.model.resolveDroidbarLayoutMode
import com.droidisland.app.tasks.TaskShortcut

internal data class DroidbarAppearance(
    val backgroundOpacity: Float,
    val cornerRadiusDp: Int,
    val elementShape: DroidbarElementShape,
    val hapticsEnabled: Boolean,
)

internal data class DroidbarLayout(
    val edgeSide: DroidbarEdgeSide,
    val mode: DroidbarLayoutMode,
    val maxHeightDp: Int,
    val yOffsetDp: Int,
)

/** One entry represents one actual normal-mode control tile, in the existing display order. */
internal enum class DroidbarControl {
    FLASHLIGHT,
    RING_MODE,
    SCREENSHOT,
    WIFI,
    MOBILE_DATA,
    ASSISTANT,
    PLAY_PAUSE,
    NEXT_TRACK,
    SCREEN_LOCK,
    POWER_MENU,
    AUTO_ROTATE,
    DND,
    AIRPLANE_MODE,
    BLUETOOTH,
}

internal sealed interface DroidbarAppSelection {
    data object MostUsed : DroidbarAppSelection

    data class Custom(val packages: List<String>) : DroidbarAppSelection
}

internal data class DroidbarRenderConfig(
    val appearance: DroidbarAppearance,
    val layout: DroidbarLayout,
    val controls: List<DroidbarControl>,
    val apps: DroidbarAppSelection,
    val shortcutIds: Set<String>,
) {
    fun visibleShortcuts(shortcuts: List<TaskShortcut>): List<TaskShortcut> =
        shortcuts.filter { it.invalidSourceJson == null && (it.showInDroidbar || it.id in shortcutIds) }

    /** Contextual controls replace normal controls; the scene tile is always present. */
    fun controlCount(
        contextualCount: Int?,
        showContextSwitch: Boolean,
    ): Int = (contextualCount ?: controls.size) + (if (showContextSwitch) 1 else 0) + 1
}

/** Rendering projection only: neither persistence, backup keys nor scene handling changes here. */
internal fun IslandSettings.toDroidbarRenderConfig(): DroidbarRenderConfig =
    DroidbarRenderConfig(
        appearance =
            DroidbarAppearance(
                backgroundOpacity = droidbarBackgroundOpacity.coerceIn(0f, 1f),
                cornerRadiusDp = droidbarCornerRadiusDp.coerceIn(0, 36),
                elementShape = droidbarElementShape,
                hapticsEnabled = droidbarHapticsEnabled,
            ),
        layout =
            DroidbarLayout(
                edgeSide = droidbarEdgeSide,
                mode = resolveDroidbarLayoutMode(droidbarLayoutMode, droidbarThreeColumnGridEnabled),
                maxHeightDp = droidbarMaxHeightDp,
                yOffsetDp = droidbarYOffsetDp,
            ),
        controls =
            buildList {
                if (droidbarShowFlashlight) add(DroidbarControl.FLASHLIGHT)
                if (droidbarShowRingMode) add(DroidbarControl.RING_MODE)
                if (droidbarShowScreenshot) add(DroidbarControl.SCREENSHOT)
                if (droidbarShowWifi) add(DroidbarControl.WIFI)
                if (droidbarShowMobileData) add(DroidbarControl.MOBILE_DATA)
                if (droidbarShowAssistant) add(DroidbarControl.ASSISTANT)
                if (droidbarShowMediaControls) {
                    add(DroidbarControl.PLAY_PAUSE)
                    add(DroidbarControl.NEXT_TRACK)
                }
                if (droidbarShowScreenLock) add(DroidbarControl.SCREEN_LOCK)
                if (droidbarShowPowerMenu) add(DroidbarControl.POWER_MENU)
                if (droidbarShowAutoRotate) add(DroidbarControl.AUTO_ROTATE)
                if (droidbarShowDnd) add(DroidbarControl.DND)
                if (droidbarShowAirplaneMode) add(DroidbarControl.AIRPLANE_MODE)
                if (droidbarShowBluetooth) add(DroidbarControl.BLUETOOTH)
            },
        apps =
            if (droidbarUseMostUsedApps) {
                DroidbarAppSelection.MostUsed
            } else {
                DroidbarAppSelection.Custom(droidbarCustomApps.toList())
            },
        shortcutIds = droidbarShortcutIds.toSet(),
    )
