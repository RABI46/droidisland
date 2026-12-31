package com.droidisland.app.island

/** Complete the UI transition only after the platform accepted the requested action. */
internal fun completeAcceptedAction(
    attempt: () -> Boolean,
    complete: () -> Unit,
): Boolean {
    if (!attempt()) return false
    complete()
    return true
}
