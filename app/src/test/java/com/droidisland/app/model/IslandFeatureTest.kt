package com.droidisland.app.model

import org.junit.Assert.*
import org.junit.Test

class IslandFeatureTest {
    @Test
    fun serializedNamesAndOrderStayCompatible() {
        assertEquals(
            listOf(
                "CALL",
                "MEDIA",
                "PROGRESS",
                "RECORDING",
                "TIMER",
                "NOTIFICATION",
                "FLASHLIGHT",
                "PERSISTENT_CHARGING",
                "ALARM",
                "FPS",
                "RAM",
                "WEATHER",
                "NETWORK_SPEED",
            ),
            DEFAULT_FEATURE_PRIORITIES.map { it.name },
        )
        val order = decodeFeatureOrder(listOf("TIMER", "TIMER", "unknown"))
        assertEquals(IslandFeature.TIMER, order.first())
        assertEquals(DEFAULT_FEATURE_PRIORITIES.toSet(), order.toSet())
        assertEquals(DEFAULT_FEATURE_PRIORITIES.size, order.size)
    }

    @Test
    fun everyFeatureCanBeEnabledAndDisabledWithoutChangingOtherSettings() {
        for (feature in IslandFeature.entries) {
            val original = IslandSettings(widthDp = 201, heightDp = 42)
            val toggled = feature.withEnabled(original, !feature.enabled(original))
            assertEquals(!feature.enabled(original), feature.enabled(toggled))
            assertEquals(original, feature.withEnabled(toggled, feature.enabled(original)))
        }
    }
}
