package com.droidisland.app.service

import org.junit.Assert.*
import org.junit.Test

class PendingSpamDismissalsTest {
    @Test fun onlyMatchingListenerRemovalConfirmsDismissal() {
        val pending = PendingSpamDismissals()
        assertNull(pending.observeRemoval("other", 1, 100, true))
        pending.remember("n", "row", 1, 100)
        assertNull(pending.observeRemoval("n", 1, 101, false))
        pending.remember("n", "row", 1, 100)
        assertNull(pending.observeRemoval("n", 2, 101, true))
        pending.remember("n", "row", 1, 100)
        assertEquals("row", pending.observeRemoval("n", 1, 101, true))
        assertNull(pending.observeRemoval("n", 1, 102, true))
    }

    @Test fun rejectedExpiredAndRevokedRequestsCannotConfirm() {
        val pending = PendingSpamDismissals()
        pending.remember("n", "row", 1, 100)
        pending.discard("n")
        assertNull(pending.observeRemoval("n", 1, 101, true))
        pending.remember("n", "row", 1, 100)
        assertNull(pending.observeRemoval("n", 1, 30_101, true))
        pending.remember("n", "row", 1, 100)
        pending.clear()
        assertNull(pending.observeRemoval("n", 1, 101, true))
    }
}
