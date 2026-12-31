package com.droidisland.app.ui.main

import org.junit.Assert.assertEquals
import org.junit.Test

class MainNavigationTest {
    @Test
    fun nestedMediaPageReturnsToAppearanceThenIslandHome() {
        val root = initialMainNavigation()
        val island = root.pushPage(MainScreenPage.TOOLS_ROOT, MainScreenPage.DROIDBUBBLE)
        val appearance = island.pushPage(MainScreenPage.DROIDBUBBLE, MainScreenPage.APPEARANCE)
        val media = appearance.pushPage(MainScreenPage.APPEARANCE, MainScreenPage.MEDIA_PLAYER)
        assertEquals(appearance, media.popPage(MainScreenPage.MEDIA_PLAYER))
        assertEquals(island, appearance.popPage(MainScreenPage.APPEARANCE))
        assertEquals(root, island.popPage(MainScreenPage.DROIDBUBBLE))
    }

    @Test
    fun staleBackCallbackAndDuplicateTapDoNotCorruptCurrentDestination() {
        val root = initialMainNavigation()
        val island = root.pushPage(MainScreenPage.TOOLS_ROOT, MainScreenPage.DROIDBUBBLE)
        val media = island.pushPage(MainScreenPage.DROIDBUBBLE, MainScreenPage.MEDIA_PLAYER)
        assertEquals(media, media.popPage(MainScreenPage.DROIDBUBBLE))
        assertEquals(island, island.pushPage(MainScreenPage.TOOLS_ROOT, MainScreenPage.TASKS))
        assertEquals(media, media.pushPage(MainScreenPage.DROIDBUBBLE, MainScreenPage.MEDIA_PLAYER))
        assertEquals(root, root.popPage(MainScreenPage.TOOLS_ROOT))
    }
}
