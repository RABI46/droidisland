package com.droidisland.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateVerifierTest {

    @Test
    fun newerMajorVersionIsDetected() {
        assertTrue(UpdateVerifier.isNewerVersion("2.0", "1.9.9"))
    }

    @Test
    fun sameVersionIsNotNewer() {
        assertFalse(UpdateVerifier.isNewerVersion("1.1", "1.1"))
        assertFalse(UpdateVerifier.isNewerVersion("v1.1", "V1.1"))
    }

    @Test
    fun numericComparisonDoesNotUseStringOrdering() {
        // "1.10" must be newer than "1.9", unlike lexicographic comparison.
        assertTrue(UpdateVerifier.isNewerVersion("1.10", "1.9"))
        assertFalse(UpdateVerifier.isNewerVersion("1.9", "1.10"))
    }

    @Test
    fun stableVersionBeatsPrereleaseOfSameBase() {
        assertTrue(UpdateVerifier.isNewerVersion("1.2.0", "1.2.0-beta.2"))
        assertFalse(UpdateVerifier.isNewerVersion("1.2.0-beta.2", "1.2.0"))
    }

    @Test
    fun higherBetaNumberWins() {
        assertTrue(UpdateVerifier.isNewerVersion("1.2.0-beta.3", "1.2.0-beta.2"))
        assertFalse(UpdateVerifier.isNewerVersion("1.2.0-beta.2", "1.2.0-beta.3"))
    }

    @Test
    fun digestIsNormalisedFromGitHubFormat() {
        val hex = "a".repeat(64)
        assertEquals(hex, UpdateVerifier.normalizeDigest("sha256:$hex"))
        assertEquals(hex, UpdateVerifier.normalizeDigest("  SHA256:${hex.uppercase()}  "))
    }

    @Test
    fun malformedDigestIsRejected() {
        assertNull(UpdateVerifier.normalizeDigest(null))
        assertNull(UpdateVerifier.normalizeDigest(""))
        assertNull(UpdateVerifier.normalizeDigest("sha256:abc"))
        assertNull(UpdateVerifier.normalizeDigest("sha256:" + "z".repeat(64)))
    }

    @Test
    fun sha256MatchesKnownValue() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            UpdateVerifier.sha256("abc".toByteArray())
        )
    }
}
