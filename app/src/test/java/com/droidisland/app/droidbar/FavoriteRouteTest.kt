package com.droidisland.app.droidbar

import org.junit.Assert.*
import org.junit.Test

class FavoriteRouteTest {
    @Test fun addressIsEncodedAsOneParameterAndWazeIsPreferredWhenOpen() {
        val targets = favoriteRouteTargets(" 12 rue d’Été & place #2 ", WAZE_PACKAGE)
        val query = "12%20rue%20d%E2%80%99%C3%89t%C3%A9%20%26%20place%20%232"
        assertEquals(FavoriteRouteTarget(WAZE_PACKAGE, "waze://?q=$query&navigate=yes"), targets[0])
        assertEquals(FavoriteRouteTarget(MAPS_PACKAGE, "google.navigation:q=$query"), targets[1])
        assertEquals(FavoriteRouteTarget(null, "geo:0,0?q=$query"), targets[2])
    }

    @Test fun mapsIsPreferredInOtherApps() {
        assertEquals(MAPS_PACKAGE, favoriteRouteTargets("10 rue Exemple", "org.mozilla.firefox").first().packageName)
    }

    @Test fun blankOversizedAndControlCharactersNeverLaunch() {
        assertTrue(favoriteRouteTargets("  ", null).isEmpty())
        assertTrue(favoriteRouteTargets("x".repeat(MAX_FAVORITE_ADDRESS_LENGTH + 1), null).isEmpty())
        assertTrue(favoriteRouteTargets("line1\nline2", null).isEmpty())
    }

    @Test fun routeAppearsInGpsToolsOnlyWhenAddressIsConfigured() {
        val rules = ContextBarRules(enabled = true)
        assertFalse(BarTool.FAVORITE_ROUTE in rules.tilesFor(BarGroup.MAPS))
        assertTrue(BarTool.FAVORITE_ROUTE in rules.copy(favoriteAddress = "10 rue Exemple").tilesFor(BarGroup.MAPS))
    }
}
