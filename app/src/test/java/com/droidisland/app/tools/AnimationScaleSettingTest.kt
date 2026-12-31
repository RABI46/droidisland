package com.droidisland.app.tools

import org.junit.Assert.*
import org.junit.Test

class AnimationScaleSettingTest {
    @Test fun onlyThreeExistingSettingsInDisplayOrder() {
        assertEquals(
            listOf("window_animation_scale", "transition_animation_scale", "animator_duration_scale"),
            AnimationScaleSetting.entries.map { it.platformKey },
        )
        assertEquals(3, AnimationScaleSetting.entries.map { it.label }.toSet().size)
    }

    @Test fun confirmedTargetUsesSameTenthsAndLimitsForEverySetting() {
        assertEquals(1f, requestedAnimationScale(1f)!!, 0f)
        assertEquals(1.2f, requestedAnimationScale(1.24f)!!, 0f)
        assertEquals(1.3f, requestedAnimationScale(1.26f)!!, 0f)
        assertEquals(0f, requestedAnimationScale(-1f)!!, 0f)
        assertEquals(5f, requestedAnimationScale(6f)!!, 0f)
        assertNull(requestedAnimationScale(Float.NaN))
        assertNull(requestedAnimationScale(Float.POSITIVE_INFINITY))
    }
}
