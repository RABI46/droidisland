package com.droidisland.app.island

import org.junit.Assert.*
import org.junit.Test

class OwnedActionSlotTest {
    @Test
    fun olderOwnerCannotDetachNewerBinding() {
        val slot = OwnedActionSlot<RecordingActionCallbacks>()
        val first = Any()
        val second = Any()
        var stops = 0
        slot.bind(first, RecordingActionCallbacks({ error("old action") }, { false }))
        slot.bind(second, RecordingActionCallbacks({
            stops++
            true
        }, { true }))
        assertFalse(slot.release(first))
        assertFalse(slot.isOwner(first))
        assertTrue(slot.isOwner(second))
        slot.actions?.stop?.invoke()
        assertEquals(1, stops)
        assertTrue(slot.release(second))
        assertNull(slot.actions)
    }

    @Test
    fun identityNotStructuralEqualityDeterminesOwner() {
        val slot = OwnedActionSlot<String>()
        val first = String(charArrayOf('a'))
        val equal = String(charArrayOf('a'))
        assertEquals(first, equal)
        assertNotSame(first, equal)
        slot.bind(first, "old")
        assertFalse(slot.release(equal))
        assertEquals("old", slot.actions)
        assertTrue(slot.release(first))
        assertFalse(slot.release(first))
    }

    @Test
    fun ownerMayRefreshAndReconnectAfterDetach() {
        val slot = OwnedActionSlot<String>()
        val owner = Any()
        slot.bind(owner, "first")
        slot.bind(owner, "refreshed")
        assertEquals("refreshed", slot.actions)
        assertTrue(slot.release(owner))
        assertNull(slot.actions)
        slot.bind(owner, "reconnected")
        assertEquals("reconnected", slot.actions)
    }
}
