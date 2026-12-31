package com.droidisland.app.droidbar

import java.io.IOException
import org.junit.Assert.*
import org.junit.Test

class ContextBarStoragePolicyTest {
    private val before = ContextBarRules(enabled = true, favoriteAddress = "Synthetic A")
    private val candidate = before.copy(useSuggestions = false, favoriteAddress = "Synthetic B")

    @Test
    fun unavailableInitialReadNeverWritesDefaults() {
        val fake = Backend(before)
        fake.failRead = true
        val policy = fake.policy()
        assertTrue(policy.state is ContextBarStorageState.Unavailable)
        assertFalse(policy.save(candidate))
        assertEquals(0, fake.writes)
        fake.failRead = false
        assertTrue(policy.retry())
        assertEquals(ContextBarStorageState.Ready(before), policy.state)
    }

    @Test
    fun partialSaveRequiresExplicitRetryEvenAfterOwnerRestart() {
        val fake = Backend(before)
        val policy = fake.policy()
        fake.failPrefs = true
        assertFalse(policy.save(candidate))
        assertEquals(candidate.favoriteAddress, fake.rules.favoriteAddress)
        assertEquals(ContextBarPending(before, candidate), fake.pending)
        val restarted = fake.policy()
        assertEquals(ContextBarStorageState.Unavailable(true), restarted.state)
        fake.failPrefs = false
        assertTrue(restarted.retry())
        assertEquals(ContextBarStorageState.Ready(candidate), restarted.state)
        assertNull(fake.pending)
    }

    @Test
    fun retryRejectsUnexpectedPartsAndPreservesTheirData() {
        val fake = Backend(before)
        val policy = fake.policy()
        fake.failPrefs = true
        assertFalse(policy.save(candidate))
        fake.rules = fake.rules.copy(favoriteAddress = "Synthetic unexpected")
        val count = fake.writes
        fake.failPrefs = false
        assertFalse(policy.retry())
        assertEquals(count, fake.writes)
        assertEquals("Synthetic unexpected", fake.rules.favoriteAddress)
    }

    @Test
    fun failedCommitRamCandidateMustBeCommittedAgain() {
        val fake = Backend(before)
        val policy = fake.policy()
        fake.failPrefs = true
        fake.cacheCandidate = true
        assertFalse(policy.save(candidate))
        assertEquals(candidate, fake.rules)
        val count = fake.writes
        fake.failPrefs = false
        assertTrue(policy.retry())
        assertTrue(fake.writes > count)
        assertNull(fake.pending)
    }

    @Test
    fun journalContainsBothKnownStatesAndStrictlyRejectsTrailingBytes() {
        val pending = ContextBarPending(before.copy(overrides = mapOf("example.package" to null)), candidate)
        val encoded = encodeContextBarPending(pending)
        assertEquals(pending, decodeContextBarPending(encoded))
        assertTrue(runCatching { decodeContextBarPending(encoded + byteArrayOf(42)) }.isFailure)
        assertTrue(runCatching { decodeContextBarTools("TORCH,UNKNOWN", 2) }.isFailure)
        assertTrue(runCatching { decodeContextBarOverrides(setOf("example.package=UNKNOWN")) }.isFailure)
    }

    private class Backend(initial: ContextBarRules) {
        var rules = initial
        var pending: ContextBarPending? = null
        var failRead = false
        var failPrefs = false
        var cacheCandidate = false
        var writes = 0

        fun policy() = ContextBarStoragePolicy(
            read = { if (failRead) throw IOException() else rules },
            readPending = { pending },
            persistPending = { pending = it; writes++; true },
            clearPending = { pending = null; writes++; true },
            writePreferences = {
                writes++
                if (!failPrefs || cacheCandidate) rules = it.copy(favoriteAddress = rules.favoriteAddress)
                !failPrefs
            },
            writeAddress = { rules = rules.copy(favoriteAddress = it); writes++; true },
        )
    }
}
