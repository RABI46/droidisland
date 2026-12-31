package com.droidisland.app.tasks

import java.util.concurrent.CancellationException

enum class TaskWriteResult { SAVED, READ_ONLY, FAILED }

/** No candidate becomes visible to readers until its encoding and persistence have succeeded. */
internal fun <T> commitTaskSnapshot(
    readOnly: Boolean,
    candidate: () -> List<T>,
    encode: (List<T>) -> String,
    commit: (String) -> Boolean,
    publish: (List<T>) -> Unit,
): TaskWriteResult {
    if (readOnly) return TaskWriteResult.READ_ONLY
    val snapshot = candidate().toList()
    val committed =
        try {
            commit(encode(snapshot))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
    if (!committed) return TaskWriteResult.FAILED
    publish(snapshot)
    return TaskWriteResult.SAVED
}
