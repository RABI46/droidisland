package com.droidisland.app.island

import com.droidisland.app.model.IslandSettings
import org.junit.Assert.*
import org.junit.Test

class IslandAnimationPresetsTest {
    @Test fun smoothIsTheExistingDefault() {
        val settings = IslandSettings()
        assertEquals(settings, IslandAnimationPreset.SMOOTH.applyTo(settings))
        assertEquals(IslandAnimationPreset.SMOOTH, IslandAnimationPreset.selectedFor(settings))
    }

    @Test fun presetsPreserveTheIndependentSpeedAndOtherSettings() {
        val original = IslandSettings(animationSpeed = 1.4f, widthDp = 201, showNotifications = true)
        IslandAnimationPreset.entries.forEach { preset ->
            val result = preset.applyTo(original)
            assertEquals(1.4f, result.animationSpeed, 0f)
            assertEquals(201, result.widthDp)
            assertTrue(result.showNotifications)
            assertEquals(preset, IslandAnimationPreset.selectedFor(result))
        }
    }

    @Test fun curvesHaveDistinctBoundedDynamics() {
        val smooth = IslandAnimationPreset.SMOOTH.applyTo(IslandSettings())
        val quick = IslandAnimationPreset.SNAPPY.applyTo(smooth)
        val bounce = IslandAnimationPreset.BOUNCY.applyTo(smooth)
        assertTrue(quick.expandStiffness > smooth.expandStiffness)
        assertTrue(quick.expandDamping > smooth.expandDamping)
        assertTrue(bounce.expandDamping < smooth.expandDamping)
        IslandAnimationPreset.entries.map { it.applyTo(smooth) }.forEach { s ->
            assertTrue(listOf(s.expandDamping, s.appearDamping, s.splitDamping).all { it in 0.3f..1f })
            assertTrue(listOf(s.expandStiffness, s.appearStiffness, s.splitStiffness).all { it in 150f..700f })
        }
    }

    @Test fun manualEditsAreNotMisrepresentedAsAPreset() {
        val edited = IslandAnimationPreset.BOUNCY.applyTo(IslandSettings()).copy(appearDamping = 0.99f)
        assertNull(IslandAnimationPreset.selectedFor(edited))
    }
}
