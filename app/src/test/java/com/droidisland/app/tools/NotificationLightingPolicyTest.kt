package com.droidisland.app.tools

import org.junit.Assert.*
import org.junit.Test

class NotificationLightingPolicyTest {
    private val config =
        NotificationLightingConfig(
            enabled = true,
            durationSeconds = 4,
            perAppConfigs =
                listOf(
                    PerAppLightingConfig(
                        "com.chat",
                        "Chat",
                        colorArgb = 0xFF112233L,
                        style = NotificationLightingStyle.OUTLINE,
                        durationSeconds = 9,
                        animationSpeed = 1.5f,
                        vibration = LightingVibration.DOUBLE,
                    ),
                    PerAppLightingConfig("com.old", "Old"),
                    PerAppLightingConfig(
                        "com.off",
                        "Off",
                        enabled = false,
                        durationSeconds = 10,
                        vibration = LightingVibration.SHORT,
                    ),
                ),
        )

    @Test fun matchingRuleOverridesOnlyThatApp() {
        val chat = resolveNotificationLighting(config, "com.chat", null)
        assertEquals(9000L, chat.durationMs)
        assertEquals(1.5f, chat.animationSpeed, 0f)
        assertEquals(0xFF112233L, chat.colorArgb)
        assertEquals(NotificationLightingStyle.OUTLINE, chat.style)
        assertEquals(LightingVibration.DOUBLE, chat.vibration)
        val unknown = resolveNotificationLighting(config, "com.unknown", null)
        assertEquals(4000L, unknown.durationMs)
        assertEquals(1f, unknown.animationSpeed, 0f)
        assertEquals(LightingVibration.NONE, unknown.vibration)
    }

    @Test fun oldProfilesInheritGlobalsAndDisabledProfilesDoNotOverride() {
        for (pkg in listOf("com.old", "com.off")) {
            val result = resolveNotificationLighting(config, pkg, null)
            assertEquals(4000L, result.durationMs)
            assertEquals(1f, result.animationSpeed, 0f)
            assertEquals(LightingVibration.NONE, result.vibration)
        }
    }

    @Test fun corruptedValuesAreBounded() {
        val malformed =
            config.copy(
                perAppConfigs =
                    listOf(
                        PerAppLightingConfig("com.chat", "Chat", durationSeconds = 90, animationSpeed = Float.NaN),
                    ),
            )
        val result = resolveNotificationLighting(malformed, "com.chat", null)
        assertEquals(12000L, result.durationMs)
        assertEquals(1f, result.animationSpeed, 0f)
    }

    @Test fun popupDurationOnlyOverridesExplicitEnabledProfilesOutsideDiscreetMode() {
        assertEquals(9000L, resolveNotificationPopupDurationMs(config, "com.chat", discreet = false))
        assertNull(resolveNotificationPopupDurationMs(config, "com.old", discreet = false))
        assertNull(resolveNotificationPopupDurationMs(config, "com.off", discreet = false))
        assertNull(resolveNotificationPopupDurationMs(config, "com.chat", discreet = true))
        assertNull(resolveNotificationPopupDurationMs(config, "com.unknown", discreet = false))
    }

    @Test fun vibrationIsOptInAndNeverBypassesSilentOrDiscreetMode() {
        assertTrue(shouldVibrateLighting(LightingVibration.SHORT, true, true, false))
        assertFalse(shouldVibrateLighting(LightingVibration.NONE, true, true, false))
        assertFalse(shouldVibrateLighting(LightingVibration.DOUBLE, false, true, false))
        assertFalse(shouldVibrateLighting(LightingVibration.DOUBLE, true, false, false))
        assertFalse(shouldVibrateLighting(LightingVibration.DOUBLE, true, true, true))
    }
}
