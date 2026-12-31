package com.droidisland.app.island

import com.droidisland.app.model.IslandFeature
import com.droidisland.app.model.IslandPriority
import com.droidisland.app.model.IslandScene
import com.droidisland.app.model.IslandSettings
import com.droidisland.app.model.canonicalFeatureOrder

/** Choose from already-eligible activities; IslandPresentation remains the eligibility owner. */
internal class IslandActivitySelection(
    settings: IslandSettings,
    presentation: IslandPresentation,
    installationPreview: Boolean,
    navigationProgress: Boolean,
    popIn: Boolean,
) {
    val orderedPriorities: List<IslandPriority> =
        buildList {
            for (feature in canonicalFeatureOrder(settings.featurePriorities)) {
                val active =
                    when (feature) {
                        IslandFeature.CALL -> presentation.call
                        IslandFeature.MEDIA -> presentation.media
                        IslandFeature.PROGRESS -> presentation.progress
                        IslandFeature.RECORDING -> presentation.recording
                        IslandFeature.TIMER -> presentation.clock != null
                        IslandFeature.NOTIFICATION -> presentation.notification
                        IslandFeature.FLASHLIGHT -> presentation.flashlight
                        IslandFeature.PERSISTENT_CHARGING -> presentation.persistentCharging
                        IslandFeature.ALARM -> presentation.alarm
                        IslandFeature.FPS -> presentation.fps
                        IslandFeature.RAM -> presentation.ram
                        IslandFeature.WEATHER -> presentation.weather
                        IslandFeature.NETWORK_SPEED -> presentation.networkSpeed
                    }
                if (active) add(feature.priority)
            }
            if (installationPreview && presentation.notification && !presentation.call) {
                remove(IslandPriority.POP_NOTIFICATION)
                add(0, IslandPriority.POP_NOTIFICATION)
            }
            if (settings.activeScene == IslandScene.TRIP && presentation.progress && navigationProgress) {
                remove(IslandPriority.PROGRESS)
                add(0, IslandPriority.PROGRESS)
                if (presentation.call) {
                    remove(IslandPriority.CALL)
                    add(0, IslandPriority.CALL)
                }
            }
        }

    val multiPriorities: List<IslandPriority> =
        orderedPriorities
            .distinct()
            .sortedBy {
                when {
                    it == IslandPriority.CALL -> 0
                    popIn && it == IslandPriority.POP_NOTIFICATION -> 1
                    else -> 2
                }
            }

    private val allowsMultiple =
        !presentation.temporaryCharging && !presentation.unlock && !presentation.bluetooth &&
            !presentation.ringer && !presentation.airplane && !presentation.clipboard && !presentation.taskConfirmation

    val dual = allowsMultiple && orderedPriorities.size >= 2
    val primary = orderedPriorities.firstOrNull() ?: IslandPriority.IDLE
    val secondary: IslandPriority? =
        when {
            !dual -> null
            popIn && presentation.notification && primary != IslandPriority.POP_NOTIFICATION -> IslandPriority.POP_NOTIFICATION
            else -> orderedPriorities.getOrNull(1)
        }

    fun useMultiMode(
        entryCount: Int,
        progressCount: Int,
    ): Boolean = allowsMultiple && (entryCount >= 3 || progressCount >= 2)
}

internal enum class ExpansionReconciliation {
    KEEP,
    CLEAR_SELECTION,
    COLLAPSE,
}

/** The renderer's eligible priorities, not raw producer activity, own expansion survival. */
internal fun reconcileExpandedActivity(
    selected: IslandPriority?,
    eligible: List<IslandPriority>,
): ExpansionReconciliation =
    when {
        eligible.isEmpty() -> ExpansionReconciliation.COLLAPSE
        selected == null || selected in eligible -> ExpansionReconciliation.KEEP
        selected == IslandPriority.CALL ||
            selected == IslandPriority.MEDIA ||
            selected == IslandPriority.FLASHLIGHT ||
            selected == IslandPriority.SCREEN_RECORDING ||
            selected == IslandPriority.TIMER -> ExpansionReconciliation.COLLAPSE
        else -> ExpansionReconciliation.CLEAR_SELECTION
    }
