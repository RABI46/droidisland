package com.droidisland.app.island

import com.droidisland.app.model.DesignLanguage
import com.droidisland.app.model.IslandScene
import com.droidisland.app.model.IslandSettings
import com.droidisland.app.model.forActiveScene
import org.junit.Assert.*
import org.junit.Test

class IslandThemeSelectionTest {
    @Test fun explicitChoiceOverridesStaleLegacyFlag() {
        assertTrue(IslandSettings(designLanguage = DesignLanguage.GLASS, glassEnabled = false).isGlass)
        assertFalse(IslandSettings(designLanguage = DesignLanguage.MATERIAL3, glassEnabled = true).isGlass)
        assertFalse(IslandSettings(designLanguage = DesignLanguage.DROIDBUBBLE, glassEnabled = true).isGlass)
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
