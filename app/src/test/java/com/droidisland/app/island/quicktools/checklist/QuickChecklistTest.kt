package com.droidisland.app.island.quicktools.checklist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.FileNotFoundException
import java.io.IOException

class QuickChecklistTest {
    @Test fun addNormalizesLabelsAndBoundsTheNumberOfItems() {
        var items = addChecklistItem(emptyList(), "  Préparer les sacs  ")
        assertEquals("Préparer les sacs", items.single().text)
        assertEquals(items, addChecklistItem(items, "   "))
        repeat(30) { items = addChecklistItem(items, "Tâche " + it) }
        assertEquals(CHECKLIST_LIMIT, items.size)
        assertEquals(CHECKLIST_LIMIT, items.map { it.id }.distinct().size)
    }

    @Test fun toggleAndRemoveOnlyChangeTheSpecifiedItems() {
        val first = addChecklistItem(emptyList(), "Lait")
        val two = addChecklistItem(first, "Pain")
        val checked = toggleChecklistItem(two, two.last().id)
        assertFalse(checked.first().checked)
        assertTrue(checked.last().checked)
        assertEquals(listOf(checked.last()), removeChecklistItem(checked, checked.first().id))
        assertEquals(checked, removeChecklistItem(checked, -1))
        assertEquals(checked, toggleChecklistItem(checked, -1))
    }

    @Test fun privateLocalSerializationRoundTripsAccentsAndUnicode() {
        val items = addChecklistItem(addChecklistItem(emptyList(), "Café ☕"), "Sac\tà dos")
        val changed = toggleChecklistItem(items, items.first().id)
        assertEquals(changed, decodeChecklist(encodeChecklist(changed)))
    }

    @Test fun malformedRowsAreDiscardedAndLabelsAreBounded() {
        val valid = addChecklistItem(emptyList(), "Trajet vers l’école")
        assertEquals(valid, decodeChecklist("bad\n-1\t1\tYQ\n" + encodeChecklist(valid)))
        assertEquals(CHECKLIST_LABEL_LIMIT, addChecklistItem(emptyList(), "a".repeat(300)).single().text.length)
    }

    @Test
    fun onlyConfirmedAbsenceIsWritableEmptyChecklist() {
        assertTrue(readChecklistForEditing({ throw FileNotFoundException() }, { true }).getOrThrow().isEmpty())
        assertTrue(readChecklistForEditing({ throw FileNotFoundException() }, { false }).isFailure)
        assertTrue(readChecklistForEditing({ throw IOException() }, { true }).isFailure)
        assertTrue(readChecklistForEditing({ byteArrayOf() }, { false }).getOrThrow().isEmpty())
    }

    @Test
    fun damagedRowsCannotBecomeWritablePartialChecklist() {
        val items = addChecklistItem(emptyList(), "Trajet vers l’école")
        val bytes = encodeChecklist(items).toByteArray(Charsets.UTF_8)
        assertEquals(items, readChecklistForEditing({ bytes }, { false }).getOrThrow())
        val partial = ("bad\n" + encodeChecklist(items)).toByteArray(Charsets.UTF_8)
        assertTrue(readChecklistForEditing({ partial }, { false }).isFailure)
    }
}
