package com.droidisland.app.tools

/** Mark first for restart safety, then require both durable opt-out and durable deletion.
 * If disabling failed, deletion may still proceed but must retain the pending marker.
 */
internal fun confirmHistoryPurge(
    markPending: () -> Boolean,
    disableRecording: () -> Boolean,
    purge: (keepPending: Boolean) -> Boolean,
): Boolean {
    fun attempt(action: () -> Boolean): Boolean = try {
        action()
    } catch (cancelled: java.util.concurrent.CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        false
    }

    // Even if marking fails, try both privacy-preserving operations.
    attempt(markPending)
    val disabled = attempt(disableRecording)
    val deleted = attempt { purge(!disabled) }
    return disabled && deleted
}
