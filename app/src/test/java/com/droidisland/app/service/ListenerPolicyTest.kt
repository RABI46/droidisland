package com.droidisland.app.service

import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class ListenerPolicyTest {
    @Test fun startupAndDisconnectAreClosedEvenForUnblockedApps() {
        assertFalse(listenerAllowsPackage(false, true, "clock", "self", emptySet()))
        assertFalse(listenerAllowsPackage(true, false, "clock", "self", emptySet()))
        assertTrue(listenerAllowsPackage(true, true, "clock", "self", emptySet()))
        assertFalse(listenerAllowsPackage(true, true, "clock", "self", setOf("clock")))
        assertFalse(listenerAllowsPackage(true, true, "self", "self", emptySet()))
    }

    @Test fun readFailureEmitsUnavailableNotDefaultAndRetryRestoresPolicy() = runBlocking {
        var attempts = 0
        val snapshots = observeListenerPolicy(flow {
            if (attempts++ == 0) {
                emit(setOf("blocked"))
                throw IOException("unavailable")
            }
            emit(setOf("different"))
        }, waitBeforeRetry = {}).toList()
        assertEquals(listOf(setOf("blocked"), null, setOf("different")), snapshots)
    }

    @Test fun terminalDecodeFailureInvalidatesInsteadOfRetrying() = runBlocking {
        val snapshots = mutableListOf<Set<String>?>()
        var attempts = 0
        val error = runCatching {
            observeListenerPolicy(flow<Set<String>> {
                attempts++
                emit(setOf("blocked"))
                throw IllegalStateException("decode failed")
            }, waitBeforeRetry = { error("should not retry terminal errors") }).collect { snapshots.add(it) }
        }.exceptionOrNull()
        assertTrue(error is IllegalStateException)
        assertEquals(1, attempts)
        assertEquals(listOf(setOf("blocked"), null), snapshots)
    }

    @Test fun restoreNeverInspectsBlockedOrSelfNotificationContents() {
        data class Candidate(val source: String, val timestamp: Long, val timer: Boolean)
        val items = listOf(Candidate("blocked", 10, true), Candidate("self", 9, true), Candidate("clock", 1, true), Candidate("clock", 2, true), Candidate("other", 8, false))
        val inspected = mutableListOf<String>()
        val selected = selectRestorableTimer(items,
            allowed = { listenerAllowsPackage(true, true, it.source, "self", setOf("blocked")) },
            isTimer = { inspected += it.source; it.timer },
            postedAt = { it.timestamp },
        )
        assertEquals(items[3], selected)
        assertEquals(listOf("clock", "clock", "other"), inspected)
        assertNull(selectRestorableTimer(items, { false }, { error("not authorized") }, { it.timestamp }))
    }
}
