package com.droidisland.app.tasks

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TaskInvocationTest {
    private val complete = TaskInvocationOutcome.Finished(TaskInvocationEnd.COMPLETED, null, false)

    @Test
    fun completionHandleReturnsAndPublishesTheSameOutcome() = runTest {
        val reports = mutableListOf<TaskInvocationOutcome>()
        val invocation = launchTaskInvocation(
            owner = this,
            run = {
                delay(100)
                complete
            },
            publish = { reports += it },
        )
        advanceUntilIdle()
        assertEquals(complete, invocation.await())
        assertEquals(listOf(complete), reports)
        assertTrue(invocation.isCompleted)
        assertFalse(invocation.isCancelled)
    }

    @Test
    fun automationOwnerCancellationStopsPendingActionsWithoutConfirmation() = runTest {
        val owner = CoroutineScope(coroutineContext + SupervisorJob(coroutineContext[Job]))
        val trigger = TaskTrigger.DeviceEvent(eventType = DeviceEventType.WIFI_CONNECTED)
        val shortcut = TaskShortcut(name = "fixture", automationEnabled = true, triggers = listOf(trigger))
        val invocations = mutableListOf<Deferred<TaskInvocationOutcome>>()
        var started = 0
        var laterEffects = 0
        var reports = 0
        val runtime = TaskAutomationRuntime(
            shortcuts = { listOf(shortcut) },
            execute = {
                invocations += launchTaskInvocation(
                    owner,
                    run = {
                        started++
                        delay(1_000)
                        laterEffects++
                        complete
                    },
                    publish = { reports++ },
                )
            },
        )
        try {
            runtime.onDeviceEvent(DeviceEventType.WIFI_CONNECTED)
            runCurrent()
            assertEquals(1, started)
            owner.cancel()
            advanceUntilIdle()
            assertTrue(invocations.single().isCancelled)
            assertTrue(runCatching { invocations.single().await() }.exceptionOrNull() is CancellationException)
            assertEquals(0, laterEffects)
            assertEquals(0, reports)
            runtime.onDeviceEvent(DeviceEventType.WIFI_CONNECTED)
            runCurrent()
            assertEquals(1, started)
            assertTrue(invocations.last().isCancelled)
        } finally {
            owner.cancel()
        }
    }

    @Test
    fun directCancellationAndUnexpectedFailureAreNotSuccess() = runTest {
        var reports = 0
        val cancelled = launchTaskInvocation(
            this,
            run = { delay(10_000); complete },
            publish = { reports++ },
        )
        runCurrent()
        cancelled.cancel()
        advanceUntilIdle()
        assertTrue(cancelled.isCancelled)
        assertEquals(0, reports)

        val failed = launchTaskInvocation(
            this,
            run = { error("synthetic execution failure") },
            publish = { result ->
                assertEquals(TaskInvocationOutcome.UnexpectedFailure, result)
                reports++
            },
        )
        advanceUntilIdle()
        assertEquals(TaskInvocationOutcome.UnexpectedFailure, failed.await())
        assertEquals(1, reports)
    }

    @Test
    fun invocationOutcomeDoesNotConfuseStopWithFailureOrUnverifiedAction() {
        assertTrue(complete.canConfirm)
        assertTrue(complete.copy(end = TaskInvocationEnd.STOP_REQUESTED).canConfirm)
        assertFalse(complete.copy(end = TaskInvocationEnd.ABORTED).canConfirm)
        assertFalse(complete.copy(malformedRepeat = true).canConfirm)
        assertFalse(complete.copy(unresolved = TaskAction.LockDevice to TaskActionOutcome.UNVERIFIED).canConfirm)
    }
}
