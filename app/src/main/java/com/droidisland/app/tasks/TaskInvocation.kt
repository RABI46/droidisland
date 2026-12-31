package com.droidisland.app.tasks

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal enum class TaskInvocationEnd { COMPLETED, STOP_REQUESTED, ABORTED }

internal sealed interface TaskInvocationOutcome {
    data class Finished(
        val end: TaskInvocationEnd,
        val unresolved: Pair<TaskAction, TaskActionOutcome>?,
        val malformedRepeat: Boolean,
    ) : TaskInvocationOutcome {
        val canConfirm: Boolean
            get() = end != TaskInvocationEnd.ABORTED && unresolved == null && !malformedRepeat
    }

    data object InvalidShortcut : TaskInvocationOutcome
    data object GlobalReadFailed : TaskInvocationOutcome
    data object TraversalLimitReached : TaskInvocationOutcome
    data object UnexpectedFailure : TaskInvocationOutcome
}

/**
 * The returned Deferred is also the invocation Job. Cancellation is represented by
 * normal coroutine cancellation (await throws), never as a successful outcome.
 * Feedback is emitted only while the owning scope remains active.
 */
internal fun launchTaskInvocation(
    owner: CoroutineScope,
    run: suspend () -> TaskInvocationOutcome,
    publish: suspend (TaskInvocationOutcome) -> Unit,
): Deferred<TaskInvocationOutcome> = owner.async {
    val outcome = try {
        run()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        TaskInvocationOutcome.UnexpectedFailure
    }
    currentCoroutineContext().ensureActive()
    publish(outcome)
    outcome
}
