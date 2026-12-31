package com.droidisland.app.service

import com.droidisland.app.util.NotificationRemovalScope
import org.junit.Assert.*
import org.junit.Test

class NotificationListenerRequestsTest {
    @Test fun disconnectedOwnerCannotReceiveRequests() {
        val requests = NotificationListenerRequests()
        val owner = Any()
        var refreshes = 0
        var removals = 0
        requests.bind(owner, { refreshes++ }, { _, _ -> removals++ })
        requests.refreshMedia()
        requests.remove("synthetic", NotificationRemovalScope.MATCHING)
        assertTrue(requests.release(owner))
        requests.refreshMedia()
        requests.remove("synthetic", NotificationRemovalScope.MATCHING)
        assertEquals(1, refreshes)
        assertEquals(1, removals)
    }

    @Test fun replacementOwnerSurvivesOlderDisconnect() {
        val requests = NotificationListenerRequests()
        val old = Any()
        var oldCalls = 0
        var currentCalls = 0
        requests.bind(old, { oldCalls++ }, { _, _ -> oldCalls++ })
        requests.bind(Any(), { currentCalls++ }, { _, _ -> currentCalls++ })
        assertFalse(requests.release(old))
        requests.refreshMedia()
        requests.remove("synthetic", NotificationRemovalScope.MATCHING)
        assertEquals(0, oldCalls)
        assertEquals(2, currentCalls)
    }

    @Test fun invalidOrBlankTargetNeverExpandsIntoRemoveAll() {
        val requests = NotificationListenerRequests()
        val observed = mutableListOf<Pair<String, Boolean>>()
        requests.bind(Any(), {}, { target, all -> observed.add(target to all) })
        requests.remove("synthetic", NotificationRemovalScope.INVALID_TARGET)
        requests.remove(" ", NotificationRemovalScope.MATCHING)
        requests.remove("synthetic", NotificationRemovalScope.MATCHING)
        requests.remove("ignored", NotificationRemovalScope.ALL)
        assertEquals(listOf("synthetic" to false, "" to true), observed)
    }
}
