package com.droidisland.app.island

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.droidisland.app.data.decodeIslandSettings
import com.droidisland.app.model.DesignLanguage
import com.droidisland.app.model.IslandScene
import com.droidisland.app.model.IslandSettings
import com.droidisland.app.model.forActiveScene
import org.junit.Assert.*
import org.junit.Test

class IslandThemeSelectionTest {
    @Test fun explicitChoiceOverridesStaleLegacyFlag() {
        val legacy = booleanPreferencesKey("glass_enabled")
        val design = stringPreferencesKey("design_language")
        assertTrue(decodeIslandSettings(preferencesOf(legacy to true)).isGlass)
        assertTrue(decodeIslandSettings(preferencesOf(legacy to false, design to "GLASS")).isGlass)
        assertFalse(decodeIslandSettings(preferencesOf(legacy to true, design to "MATERIAL3")).isGlass)
        assertFalse(decodeIslandSettings(preferencesOf(legacy to true, design to "DROIDBUBBLE")).isGlass)
    }

    @Test fun activeScenePreservesThemeWidthAndOpacity() {
        for (scene in IslandScene.entries) {
            val value = IslandSettings(designLanguage = DesignLanguage.GLASS, widthDp = 234, glassOpacity = 72, activeScene = scene)
            val actual = value.forActiveScene()
            assertEquals(DesignLanguage.GLASS, actual.designLanguage)
            assertEquals(234, actual.widthDp)
            assertEquals(72, actual.glassOpacity)
        }
    }
}
