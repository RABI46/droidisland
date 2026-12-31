package com.droidisland.app.service

import java.util.concurrent.CancellationException
import org.junit.Assert.*
import org.junit.Test

class AccessibilityActionGatewayTest {
    @Test
    fun unavailableOwnerCannotAcceptAction() {
        val gateway = AccessibilityActionGateway()
        assertNull(gateway.prepare(AccessibilityCommand.SCREENSHOT))
        assertEquals(AccessibilityDispatchResult.UNAVAILABLE, gateway.request(AccessibilityCommand.HOME))
        assertEquals(AccessibilityDispatchResult.UNAVAILABLE, gateway.dispatch(null))
    }

    @Test
    fun acceptedAndRejectedOnlyReflectPlatformResponse() {
        val gateway = AccessibilityActionGateway()
        val calls = mutableListOf<AccessibilityCommand>()
        gateway.bind(Any()) { command ->
            calls.add(command)
            command == AccessibilityCommand.HOME
        }
        assertEquals(AccessibilityDispatchResult.REQUESTED, gateway.request(AccessibilityCommand.HOME))
        assertEquals(AccessibilityDispatchResult.REJECTED, gateway.request(AccessibilityCommand.LOCK_SCREEN))
        assertEquals(listOf(AccessibilityCommand.HOME, AccessibilityCommand.LOCK_SCREEN), calls)
    }

    @Test
    fun delayedActionNeverTransfersToReplacementOwnerOrReconnectedGeneration() {
        val gateway = AccessibilityActionGateway()
        val old = Any()
        val newer = Any()
        var calls = 0
        gateway.bind(old) { calls++; true }
        val stale = gateway.prepare(AccessibilityCommand.SCREENSHOT)
        gateway.bind(newer) { calls++; true }
        gateway.release(old)
        assertEquals(AccessibilityDispatchResult.UNAVAILABLE, gateway.dispatch(stale))
        assertEquals(0, calls)
        val current = gateway.prepare(AccessibilityCommand.POWER_DIALOG)
        gateway.bind(newer) { calls++; true }
        assertEquals(AccessibilityDispatchResult.UNAVAILABLE, gateway.dispatch(current))
        assertEquals(AccessibilityDispatchResult.REQUESTED, gateway.request(AccessibilityCommand.POWER_DIALOG))
        assertEquals(1, calls)
    }

    @Test
    fun exactOwnerReleaseInvalidatesPreparedAction() {
        val gateway = AccessibilityActionGateway()
        val owner = Any()
        gateway.bind(owner) { error("released owner must not be called") }
        val prepared = gateway.prepare(AccessibilityCommand.QUICK_SETTINGS)
        gateway.release(owner)
        assertEquals(AccessibilityDispatchResult.UNAVAILABLE, gateway.dispatch(prepared))
    }

    @Test
    fun platformFailureIsRejectedWithoutClaimingSuccessAndCancellationPropagates() {
        val gateway = AccessibilityActionGateway()
        gateway.bind(Any()) { throw SecurityException() }
        assertEquals(AccessibilityDispatchResult.REJECTED, gateway.request(AccessibilityCommand.NOTIFICATION_SHADE))
        gateway.bind(Any()) { throw CancellationException() }
        assertThrows(CancellationException::class.java) { gateway.request(AccessibilityCommand.LOCK_SCREEN) }
    }
}
