package com.droidisland.app.island.quicktools

import org.junit.Assert.*
import org.junit.Test

class QuickToolLayoutTest {
    private val catalog = listOf(QuickTool.PAUSE, QuickTool.CHARGE, QuickTool.PARKING)

    @Test fun defaultsAndFutureToolsAreVisible() {
        assertEquals(catalog, QuickToolLayout().visibleTools(catalog, emptySet()))
        val saved = QuickToolLayout(order = listOf(QuickTool.CHARGE, QuickTool.PAUSE))
        assertEquals(listOf(QuickTool.CHARGE, QuickTool.PAUSE, QuickTool.PARKING), saved.visibleTools(catalog, emptySet()))
    }

    @Test fun duplicateUnknownAndMissingNamesAreNormalized() {
        val decoded = QuickToolLayoutCodec.decode("CHARGE,UNKNOWN,CHARGE", setOf("UNKNOWN", "PAUSE"))
        val normalized = decoded.normalized(catalog)
        assertEquals(listOf(QuickTool.CHARGE, QuickTool.PAUSE, QuickTool.PARKING), normalized.order)
        assertEquals(setOf(QuickTool.PAUSE), normalized.hidden)
    }

    @Test fun legacyPreferencesRoundTripWithoutChangingNames() {
        val decoded = QuickToolLayoutCodec.decode("CHARGE,PAUSE", setOf("PARKING"))
        assertEquals("CHARGE,PAUSE", QuickToolLayoutCodec.encodeOrder(decoded))
        assertEquals(setOf("PARKING"), QuickToolLayoutCodec.encodeHidden(decoded))
        assertEquals(decoded, QuickToolLayoutCodec.decode(
            QuickToolLayoutCodec.encodeOrder(decoded), QuickToolLayoutCodec.encodeHidden(decoded),
        ))
        assertEquals(QuickToolLayout(), QuickToolLayoutCodec.decode("", emptySet()))
        assertNull(QuickTool.fromStoredName("UNKNOWN"))
    }

    @Test fun hiddenActiveToolsRemainAccessible() {
        val saved = QuickToolLayout(hidden = setOf(QuickTool.CHARGE, QuickTool.PAUSE))
        assertEquals(listOf(QuickTool.CHARGE, QuickTool.PARKING), saved.visibleTools(catalog, setOf(QuickTool.CHARGE)))
    }

    @Test fun reorderRespectsBoundsAndCanReset() {
        val original = QuickToolLayout()
        val reordered = original.move(QuickTool.CHARGE, -1, catalog)
        assertEquals(listOf(QuickTool.CHARGE, QuickTool.PAUSE, QuickTool.PARKING), reordered.order)
        assertEquals(reordered, reordered.move(QuickTool.CHARGE, -1, catalog))
        assertEquals(catalog, QuickToolLayout().visibleTools(catalog, emptySet()))
    }

    @Test fun allToolsCanBeHiddenAndReenabled() {
        val hidden = QuickToolLayout(hidden = catalog.toSet())
        assertTrue(hidden.visibleTools(catalog, emptySet()).isEmpty())
        assertEquals(listOf(QuickTool.PAUSE), hidden.setVisible(QuickTool.PAUSE, true, catalog).visibleTools(catalog, emptySet()))
    }
}
