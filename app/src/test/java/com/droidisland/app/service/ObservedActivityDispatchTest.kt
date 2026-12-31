package com.droidisland.app.service

import org.junit.Assert.*
import org.junit.Test

class ObservedActivityDispatchTest {
    @Test fun staleActionAndRevokedGrantCannotDispatch() {
        val sent = mutableListOf<String>()
        assertFalse(dispatchObservedActivityAction("a", { true }, { "b" }, { sent += it }))
        assertFalse(dispatchObservedActivityAction("a", { false }, { error("must not read") }, { sent += it }))
        var reads = 0
        assertFalse(dispatchObservedActivityAction("a", { reads++ == 0 }, { "a" }, { sent += it }))
        assertTrue(sent.isEmpty())
        assertTrue(dispatchObservedActivityAction("a", { true }, { "a" }, { sent += it }))
        assertEquals(listOf("a"), sent)
    }
}
