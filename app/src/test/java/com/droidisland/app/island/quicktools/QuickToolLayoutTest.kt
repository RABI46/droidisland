package com.droidisland.app.island.quicktools

import org.junit.Assert.*
import org.junit.Test

class QuickToolLayoutTest {
    private val catalog = listOf("PAUSE", "CHARGE", "PARKING")
    @Test fun defaultsAndFutureToolsAreVisible() {
        assertEquals(catalog, QuickToolLayout().visibleNames(catalog, emptySet()))
        val saved = QuickToolLayout(order = listOf("CHARGE", "PAUSE"))
        assertEquals(listOf("CHARGE", "PAUSE", "PARKING"), saved.visibleNames(catalog, emptySet()))
    }
    @Test fun duplicateUnknownAndMissingNamesAreNormalized() {
        assertEquals(listOf("CHARGE", "PAUSE", "PARKING"),
            QuickToolLayout(listOf("CHARGE", "UNKNOWN", "CHARGE"), setOf("UNKNOWN")).normalized(catalog).order)
    }
    @Test fun hiddenActiveToolsRemainAccessible() {
        val saved = QuickToolLayout(hidden = setOf("CHARGE", "PAUSE"))
        assertEquals(listOf("CHARGE", "PARKING"), saved.visibleNames(catalog, setOf("CHARGE")))
    }
    @Test fun reorderRespectsBoundsAndCanReset() {
        val original = QuickToolLayout()
        val reordered = original.move("CHARGE", -1, catalog)
        assertEquals(listOf("CHARGE", "PAUSE", "PARKING"), reordered.order)
        assertEquals(reordered, reordered.move("CHARGE", -1, catalog))
        assertEquals(catalog, QuickToolLayout().visibleNames(catalog, emptySet()))
    }
    @Test fun allToolsCanBeHiddenAndReenabled() {
        val hidden = QuickToolLayout(hidden = catalog.toSet())
        assertTrue(hidden.visibleNames(catalog, emptySet()).isEmpty())
        assertEquals(listOf("PAUSE"), hidden.setVisible("PAUSE", true, catalog).visibleNames(catalog, emptySet()))
    }
}
