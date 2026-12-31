package com.droidisland.app.service

import java.util.concurrent.CancellationException

/** Existing accessibility control capabilities only; no arbitrary Android action IDs. */
internal enum class AccessibilityCommand {
    SCREENSHOT, HOME, LOCK_SCREEN, POWER_DIALOG, NOTIFICATION_SHADE, QUICK_SETTINGS, SPLIT_SCREEN,
}

/** REQUESTED means Android accepted the action, not that its resulting UI state is confirmed. */
internal enum class AccessibilityDispatchResult { REQUESTED, UNAVAILABLE, REJECTED }

/** Delayed actions keep the exact connected generation that existed at the user action. */
internal class PreparedAccessibilityAction internal constructor(
    internal val generation: Any,
    internal val command: AccessibilityCommand,
)

internal class AccessibilityActionGateway {
    private class Binding(
        val owner: Any,
        val perform: (AccessibilityCommand) -> Boolean,
        val generation: Any = Any(),
    )

    private var binding: Binding? = null

    @Synchronized
    fun bind(owner: Any, perform: (AccessibilityCommand) -> Boolean) {
        binding = Binding(owner, perform)
    }

    @Synchronized
    fun release(owner: Any) {
        if (binding?.owner === owner) binding = null
    }

    @Synchronized
    fun prepare(command: AccessibilityCommand): PreparedAccessibilityAction? =
        binding?.let { PreparedAccessibilityAction(it.generation, command) }

    @Synchronized
    fun request(command: AccessibilityCommand): AccessibilityDispatchResult = dispatch(prepare(command))

    @Synchronized
    fun dispatch(request: PreparedAccessibilityAction?): AccessibilityDispatchResult {
        val current = binding
        if (request == null || current == null || current.generation !== request.generation) {
            return AccessibilityDispatchResult.UNAVAILABLE
        }
        return try {
            if (current.perform(request.command)) AccessibilityDispatchResult.REQUESTED
            else AccessibilityDispatchResult.REJECTED
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            AccessibilityDispatchResult.REJECTED
        }
    }
}

/** Action callers use this value-bound gateway rather than retaining an Android service instance. */
internal val accessibilityActions = AccessibilityActionGateway()
