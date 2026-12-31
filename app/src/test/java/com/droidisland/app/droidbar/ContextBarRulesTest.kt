package com.droidisland.app.droidbar

import org.junit.Assert.*
import org.junit.Test

class ContextBarRulesTest {
    @Test fun featureIsOptInAndUnknownAppsStayNormal() {
        assertNull(ContextBarRules().groupFor("com.waze"))
        assertNull(ContextBarRules(enabled = true).groupFor("example.unmapped"))
        assertNull(ContextBarRules(enabled = true).groupFor(null))
    }

    @Test fun twoAppsCanShareAnAutomaticGroup() {
        val rules = ContextBarRules(enabled = true)
        assertEquals(BarGroup.MAPS, rules.groupFor("com.waze"))
        assertEquals(BarGroup.MAPS, rules.groupFor("com.google.android.apps.maps"))
    }

    @Test fun explicitHiddenAndNormalOverrideSuggestions() {
        val rules =
            ContextBarRules(
                enabled = true,
                overrides = mapOf("com.waze" to BarGroup.HIDDEN, "com.spotify.music" to null),
            )
        assertEquals(BarGroup.HIDDEN, rules.groupFor("com.waze"))
        assertNull(rules.groupFor("com.spotify.music"))
    }

    @Test fun customAppRuleDoesNotNeedSuggestions() {
        val rules =
            ContextBarRules(
                enabled = true,
                useSuggestions = false,
                overrides = mapOf("example.reader" to BarGroup.CUSTOM),
            )
        assertNull(rules.groupFor("com.waze"))
        assertEquals(BarGroup.CUSTOM, rules.groupFor("example.reader"))
    }

    @Test fun favoritesComeFirstWithoutRepeatingTools() {
        val rules = ContextBarRules(enabled = true)
        assertEquals(
            listOf(BarTool.TORCH, BarTool.VOLUME, BarTool.BRIGHTNESS, BarTool.TIMER, BarTool.CALCULATOR),
            rules.tilesFor(BarGroup.MAPS),
        )
    }

    @Test fun emptyCustomToolListIsNotReplacedByDefaults() {
        val rules = ContextBarRules(groupTools = mapOf(BarGroup.CUSTOM to emptyList()))
        assertEquals(rules.favorites, rules.tilesFor(BarGroup.CUSTOM))
    }

    @Test fun previewUsesTheActualAppRuleAndOrder() {
        val rules = ContextBarRules(enabled = true, overrides = mapOf("example.private" to BarGroup.HIDDEN))
        assertEquals(ContextBarPreviewState.Hidden, rules.previewFor("example.private"))
        assertEquals(ContextBarPreviewState.Normal, rules.previewFor("example.unmapped"))
        assertEquals(ContextBarPreviewState.Tools(BarGroup.MAPS, rules.tilesFor(BarGroup.MAPS)), rules.previewFor("com.waze"))
        assertEquals(ContextBarPreviewState.Normal, rules.copy(enabled = false).previewFor("example.private"))
    }
}
