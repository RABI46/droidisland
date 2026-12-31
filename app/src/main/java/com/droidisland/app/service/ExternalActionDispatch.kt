package com.droidisland.app.service

/** Accepted only means that the owner's platform action was sent, not that remote state changed. */
internal fun dispatchExternalAction(
    allowed: Boolean,
    send: (() -> Unit)?,
    onFailure: (Exception) -> Unit = {},
): Boolean {
    if (!allowed || send == null) return false
    return try {
        send()
        true
    } catch (failure: Exception) {
        onFailure(failure)
        false
    }
}

/** A timer ticker belongs to an observed running countdown, not to an accepted resume request. */
internal fun shouldTickExternalTimer(
    isActive: Boolean,
    isPaused: Boolean,
    isFinished: Boolean,
    endTimeElapsedMs: Long,
): Boolean = isActive && !isPaused && !isFinished && endTimeElapsedMs > 0L

/** Match the exact previously displayed remote action and recheck live authority after re-reading it. */
internal fun <T : Any> dispatchObservedActivityAction(
    expected: T?,
    authorized: () -> Boolean,
    reread: () -> T?,
    send: (T) -> Unit,
    onFailure: (Exception) -> Unit = {},
): Boolean {
    if (expected == null) return false
    return try {
        if (!authorized()) return false
        val current = reread() ?: return false
        if (current != expected || !authorized()) return false
        dispatchExternalAction(true, { send(current) }, onFailure)
    } catch (failure: Exception) {
        onFailure(failure)
        false
    }
}
