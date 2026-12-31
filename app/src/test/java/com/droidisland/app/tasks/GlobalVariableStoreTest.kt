package com.droidisland.app.tasks

import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class GlobalVariableStoreTest {
    @Test
    fun concurrentIncrementsAndIndependentWritesPreserveAllValues() {
        var persisted = """{"count":"0","untouched":"keep"}"""
        val write: (String) -> Boolean = {
            persisted = it
            true
        }
        val first = GlobalVariableStore({ persisted }, write)
        val second = GlobalVariableStore({ persisted }, write)
        val executor = Executors.newFixedThreadPool(8)
        val start = CountDownLatch(1)
        try {
            val futures =
                (0 until 8).map { worker ->
                    executor.submit {
                        assertTrue(start.await(5, TimeUnit.SECONDS))
                        val store = if (worker % 2 == 0) first else second
                        repeat(25) { iteration ->
                            assertTrue(store.mutate("count") { (store.get("count").toInt() + 1).toString() })
                            assertTrue(store.mutate("worker$worker") { iteration.toString() })
                        }
                    }
                }
            start.countDown()
            futures.forEach { it.get(15, TimeUnit.SECONDS) }
        } finally {
            executor.shutdownNow()
        }
        val values = first.snapshot()
        assertEquals("200", values["count"])
        assertEquals("keep", values["untouched"])
        repeat(8) { assertEquals("24", values["worker$it"]) }
    }

    @Test
    fun failedPersistenceDoesNotReportSuccessAndRetainsOtherKeysInCandidate() {
        val previous = """{"count":"2","untouched":"keep"}"""
        var candidate: String? = null
        val store =
            GlobalVariableStore(
                { previous },
                {
                    candidate = it
                    false
                },
            )
        assertFalse(store.mutate("count") { "3" })
        val attempted = GlobalVariableStore({ candidate }, { error("unexpected write") }).snapshot()
        assertEquals("3", attempted["count"])
        assertEquals("keep", attempted["untouched"])
        assertTrue(store.recoveryRequired.value)
        assertThrows(GlobalVariableReadException::class.java) { store.get("count") }
        assertThrows(GlobalVariableReadException::class.java) { store.snapshot() }
    }

    @Test
    fun malformedDataReadFailuresAndResolverFailuresNeverOverwriteStoredMap() {
        var writes = 0
        val writer: (String) -> Boolean = {
            writes++
            true
        }
        val malformed = GlobalVariableStore({ "not JSON" }, writer)
        assertFalse(malformed.mutate("count") { "3" })
        val readFailure = GlobalVariableStore({ throw IllegalStateException("read failure") }, writer)
        assertFalse(readFailure.mutate("count") { "3" })
        val valid = GlobalVariableStore({ """{"untouched":"keep"}""" }, writer)
        assertFalse(valid.mutate("count") { throw IllegalStateException("resolver failure") })
        assertFalse(valid.mutate(" ") { "3" })
        assertEquals(0, writes)
        assertEquals("keep", valid.snapshot()["untouched"])
    }

    @Test
    fun thrownWriteFailureIsNotConfirmed() {
        val store = GlobalVariableStore({ null }, { throw IllegalStateException("disk failure") })
        assertFalse(store.mutate("count") { "3" })
    }
    @Test
    fun absentValuesKeepLegacyZeroButReadFailuresAreExplicit() {
        val missing = GlobalVariableStore({ null }, { error("no write") })
        assertEquals("0", missing.get("unknown"))
        assertTrue(missing.snapshot().isEmpty())
        val sources =
            listOf<() -> String?>(
                { "not JSON" },
                { """{"count":null}""" },
                { """{"count":4}""" },
                { throw IllegalStateException("read failure") },
            )
        for (source in sources) {
            val store = GlobalVariableStore(source, { error("no write") })
            assertThrows(GlobalVariableReadException::class.java) { store.get("count") }
            assertThrows(GlobalVariableReadException::class.java) { store.snapshot() }
        }
    }

    @Test
    fun failedCommitRamCandidateIsUnavailableUntilExplicitConfirmedRetry() {
        var cache = """{"count":"2","untouched":"keep"}"""
        var commitSucceeds = false
        var writes = 0
        val store = GlobalVariableStore({ cache }) {
            writes++
            cache = it // SharedPreferences can mutate its in-memory map before disk commit.
            commitSucceeds
        }
        assertFalse(store.mutate("count") { "3" })
        assertTrue(store.recoveryRequired.value)
        assertThrows(GlobalVariableReadException::class.java) { store.get("count") }
        assertThrows(GlobalVariableReadException::class.java) { store.snapshot() }
        assertFalse(store.mutate("count") { error("must not resolve or write") })
        assertEquals(1, writes)
        assertFalse(store.retryFailedWrite())
        assertTrue(store.recoveryRequired.value)
        commitSucceeds = true
        assertTrue(store.retryFailedWrite())
        assertFalse(store.recoveryRequired.value)
        assertEquals("3", store.get("count"))
        assertEquals("keep", store.get("untouched"))
        assertEquals(3, writes)
    }

    @Test
    fun retryNeverOverwritesUnexpectedOrUnreadableMap() {
        var cache = """{"count":"2"}"""
        var writes = 0
        val store = GlobalVariableStore({ cache }) {
            writes++
            cache = it
            false
        }
        assertFalse(store.mutate("count") { "3" })
        cache = """{"count":"9","other":"new"}"""
        assertFalse(store.retryFailedWrite())
        assertEquals("""{"count":"9","other":"new"}""", cache)
        cache = "malformed"
        assertFalse(store.retryFailedWrite())
        assertEquals(1, writes)
        assertTrue(store.recoveryRequired.value)
    }

    @Test
    fun commitTrueStillRequiresMatchingReadbackAndRetryCanUseOriginalMap() {
        var cache = """{"count":"2"}"""
        var publishCandidate = false
        val store = GlobalVariableStore({ cache }) {
            if (publishCandidate) cache = it
            true
        }
        assertFalse(store.mutate("count") { "3" })
        assertTrue(store.recoveryRequired.value)
        assertThrows(GlobalVariableReadException::class.java) { store.get("count") }
        publishCandidate = true
        assertTrue(store.retryFailedWrite())
        assertEquals("3", store.get("count"))
    }

    @Test
    fun cancellationAfterRamMutationLeavesAmbiguousCandidateBlocked() {
        var cache = """{"count":"2"}"""
        var cancelled = true
        var writes = 0
        val store = GlobalVariableStore({ cache }) {
            writes++
            cache = it
            if (cancelled) throw java.util.concurrent.CancellationException("interrupted")
            true
        }
        assertThrows(java.util.concurrent.CancellationException::class.java) { store.mutate("count") { "3" } }
        assertTrue(store.recoveryRequired.value)
        assertThrows(GlobalVariableReadException::class.java) { store.get("count") }
        cancelled = false
        assertTrue(store.retryFailedWrite())
        assertEquals("3", store.get("count"))
        assertEquals(2, writes)
    }

}
