package com.droidisland.app.service

import org.junit.Assert.*
import org.junit.Test

class AuxiliaryWindowOwnerTest {
    private class FakeWindow {
        val registered = mutableSetOf<Any>()
        val removed = mutableListOf<Any>()
        val updated = mutableListOf<Pair<Any, Int>>()
        var failAdd = false
        var failRemove = false

        fun add(view: Any) {
            check(!failAdd && registered.add(view))
        }

        fun remove(view: Any) {
            removed += view
            check(!failRemove && registered.remove(view))
        }

        fun update(view: Any, params: Int) {
            check(view in registered)
            updated += view to params
        }
    }

    private val disposed = mutableListOf<Any>()
    private val errors = mutableListOf<String>()
    private val owner = AuxiliaryWindowOwner<FakeWindow, Any, Int>(
        add = { window, view, _ -> window.add(view) },
        remove = { window, view -> window.remove(view) },
        update = { window, view, params -> window.update(view, params) },
        onAttachFailure = { disposed.add(it) },
        onError = { operation, _ -> errors.add(operation) },
    )

    @Test
    fun failedAttachLeavesNoOwnerAndDoesNotRemoveForeignView() {
        val window = FakeWindow()
        val foreign = Any()
        window.add(foreign)
        val candidate = Any()
        window.failAdd = true
        assertEquals(AuxiliaryWindowOwner.AttachResult.ATTACH_FAILED, owner.attach(window, candidate, 1))
        assertNull(owner.view)
        assertNull(owner.params)
        assertEquals(AuxiliaryWindowOwner.RemoveResult.ALREADY_EMPTY, owner.remove())
        assertEquals(listOf(candidate), disposed)
        assertTrue(window.removed.isEmpty())
        assertEquals(setOf(foreign), window.registered)
        assertEquals(listOf("attach"), errors)

        window.failAdd = false
        assertEquals(AuxiliaryWindowOwner.AttachResult.ATTACHED, owner.attach(window, Any(), 2))
    }

    @Test
    fun successfulAttachIsIdempotentAndUsesOriginalManagerForUpdateAndRemoval() {
        val first = FakeWindow()
        val second = FakeWindow()
        val view = Any()
        val foreign = Any()
        second.add(foreign)
        assertEquals(AuxiliaryWindowOwner.AttachResult.ATTACHED, owner.attach(first, view, 1))
        assertEquals(AuxiliaryWindowOwner.AttachResult.ALREADY_OWNED, owner.attach(second, Any(), 2))
        assertSame(view, owner.view)
        assertEquals(1, owner.params)
        assertTrue(owner.update(3))
        assertEquals(listOf(view to 3), first.updated)
        assertTrue(second.updated.isEmpty())
        assertEquals(AuxiliaryWindowOwner.RemoveResult.REMOVED, owner.remove())
        assertEquals(AuxiliaryWindowOwner.RemoveResult.ALREADY_EMPTY, owner.remove())
        assertEquals(listOf(view), first.removed)
        assertTrue(second.removed.isEmpty())
        assertEquals(setOf(foreign), second.registered)
        assertNull(owner.view)
    }

    @Test
    fun failedRemoveBlocksUpdatesAndDuplicateAttachUntilCleanupSucceeds() {
        val first = FakeWindow()
        val second = FakeWindow()
        val view = Any()
        val replacement = Any()
        owner.attach(first, view, 1)
        first.failRemove = true
        assertEquals(AuxiliaryWindowOwner.RemoveResult.CLEANUP_PENDING, owner.remove())
        assertNull(owner.view)
        assertFalse(owner.update(2))
        assertEquals(AuxiliaryWindowOwner.AttachResult.CLEANUP_PENDING, owner.attach(second, replacement, 3))
        assertTrue(second.registered.isEmpty())
        assertEquals(setOf(view), first.registered)

        first.failRemove = false
        assertEquals(AuxiliaryWindowOwner.AttachResult.ATTACHED, owner.attach(second, replacement, 3))
        assertTrue(first.registered.isEmpty())
        assertSame(replacement, owner.view)
        assertEquals(AuxiliaryWindowOwner.RemoveResult.REMOVED, owner.remove())
        assertEquals(listOf(replacement), second.removed)
    }
}
