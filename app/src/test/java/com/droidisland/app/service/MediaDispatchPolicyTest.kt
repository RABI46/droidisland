package com.droidisland.app.service

import java.util.concurrent.CancellationException
import org.junit.Assert.*
import org.junit.Test

class MediaDispatchPolicyTest {
    @Test fun noSelectedOwnerUsesExistingPlatformFallback() {
        var platformRequests = 0
        assertEquals(MediaDispatchResult.REQUESTED, dispatchPreferredMedia(null) { platformRequests++; true })
        assertEquals(1, platformRequests)
        assertEquals(MediaDispatchResult.UNAVAILABLE, dispatchPreferredMedia(null) { false })
    }

    @Test fun selectedRejectionOrExceptionNeverFallsBackToAnotherTarget() {
        var fallbackRequests = 0
        val platform = { fallbackRequests++; true }
        assertEquals(MediaDispatchResult.REQUESTED, dispatchPreferredMedia({ true }, platform))
        assertEquals(MediaDispatchResult.UNAVAILABLE, dispatchPreferredMedia({ false }, platform))
        assertEquals(MediaDispatchResult.UNAVAILABLE, dispatchPreferredMedia({ throw SecurityException() }, platform))
        assertEquals(0, fallbackRequests)
    }

    @Test fun cancellationPropagatesRatherThanBecomingFailureOrFallback() {
        assertThrows(CancellationException::class.java) {
            dispatchPreferredMedia({ throw CancellationException() }) { error("fallback") }
        }
        assertThrows(CancellationException::class.java) {
            pauseFirstPlayingMedia({ true }, { listOf("playing") }, { true }, { throw CancellationException() })
        }
    }

    @Test fun sleepSelectsFirstPlayingOnlyAfterExplicitGrant() {
        val sessions = listOf("paused", "playing1", "playing2")
        val paused = mutableListOf<String>()
        val isPlaying = { value: String -> value.startsWith("playing") }
        var queries = 0
        assertEquals(MediaDispatchResult.UNAVAILABLE, pauseFirstPlayingMedia({ false }, { queries++; sessions }, isPlaying, { paused += it }))
        assertEquals(0, queries)
        var grants = 0
        assertEquals(MediaDispatchResult.UNAVAILABLE, pauseFirstPlayingMedia({ grants++ == 0 }, { sessions }, isPlaying, { paused += it }))
        assertTrue(paused.isEmpty())
        assertEquals(MediaDispatchResult.NO_PLAYING_SESSION, pauseFirstPlayingMedia({ true }, { listOf("paused") }, isPlaying, { paused += it }))
        assertEquals(MediaDispatchResult.REQUESTED, pauseFirstPlayingMedia({ true }, { sessions }, isPlaying, { paused += it }))
        assertEquals(listOf("playing1"), paused)
    }

    @Test fun retainedSelectedOwnerMustRecheckCurrentPlatformGrantForEveryAction() {
        var granted = true
        var checks = 0
        val currentGrant = { checks++; granted }
        assertFalse(selectedMediaActionAllowed(false, currentGrant))
        assertEquals(0, checks)
        assertTrue(selectedMediaActionAllowed(true, currentGrant))
        granted = false
        assertFalse(selectedMediaActionAllowed(true, currentGrant))
        assertEquals(2, checks)
        assertFalse(selectedMediaActionAllowed(true) { throw SecurityException("revoked") })
        assertThrows(CancellationException::class.java) {
            selectedMediaActionAllowed(true) { throw CancellationException() }
        }
    }
}
