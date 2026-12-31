package com.droidisland.app.island

import com.droidisland.app.model.IslandSettings

/** Snapshots of the existing persisted spring parameters. The independent speed slider
 * and Android's Compose motion duration scale remain in effect. Manual curve edits are
 * supported and simply stop matching any named preset. */
internal enum class IslandAnimationPreset(
    private val expand: Pair<Float, Float>,
    private val appear: Pair<Float, Float>,
    private val split: Pair<Float, Float>,
) {
    SMOOTH(0.74f to 380f, 0.60f to 280f, 0.63f to 320f),
    SNAPPY(0.96f to 650f, 0.92f to 600f, 0.92f to 650f),
    BOUNCY(0.48f to 420f, 0.48f to 340f, 0.45f to 400f),
    ;

    fun applyTo(settings: IslandSettings): IslandSettings =
        settings.copy(
            expandDamping = expand.first,
            expandStiffness = expand.second,
            appearDamping = appear.first,
            appearStiffness = appear.second,
            splitDamping = split.first,
            splitStiffness = split.second,
        )

    companion object {
        fun selectedFor(settings: IslandSettings): IslandAnimationPreset? = entries.firstOrNull { it.applyTo(settings) == settings }
    }
}
