package com.droidisland.app.tasks

import org.junit.Assert.*
import org.junit.Test

class TaskControlOutcomeTest {
    @Test
    fun allRestrictedToggleOperationsAreManual() {
        for (type in ToggleActionType.entries) {
            val actions =
                listOf(
                    TaskAction.Wifi(type),
                    TaskAction.MobileData(type),
                    TaskAction.LowPower(type),
                    TaskAction.AirplaneMode(type),
                )
            assertTrue(actions.all { it.requiresManualSettings })
            assertFalse(TaskAction.Bluetooth(type).requiresManualSettings)
            assertFalse(TaskAction.Flashlight(type).requiresManualSettings)
        }
    }

    @Test
    fun settingsLaunchIsNotACompletedToggle() {
        var launches = 0
        val result =
            settingsHandoffOutcome {
                launches++
                true
            }
        assertEquals(1, launches)
        assertEquals(TaskActionOutcome.MANUAL_REQUIRED, result)
        val report = TaskRunReport()
        assertTrue(report.record(TaskAction.Wifi(ToggleActionType.TURN_OFF), result))
        assertFalse(report.canConfirm)
    }

    @Test
    fun missingOrRejectedSettingsFailsAndStopsDependentActions() {
        for (result in listOf(settingsHandoffOutcome { false }, settingsHandoffOutcome { throw SecurityException() })) {
            assertEquals(TaskActionOutcome.FAILED, result)
            val report = TaskRunReport()
            assertTrue(report.record(TaskAction.MobileData(ToggleActionType.TURN_ON), result))
            assertFalse(report.canConfirm)
        }
    }

    @Test
    fun unverifiedActionCannotBeOverwrittenByLaterConfirmation() {
        val report = TaskRunReport()
        val flashlight = TaskAction.Flashlight(ToggleActionType.TOGGLE)
        assertFalse(report.record(flashlight, TaskActionOutcome.UNVERIFIED))
        assertFalse(report.record(TaskAction.SetVolume(50), TaskActionOutcome.CONFIRMED))
        assertFalse(report.canConfirm)
        assertEquals(flashlight to TaskActionOutcome.UNVERIFIED, report.unresolved)
    }

    @Test
    fun manualHandoffTakesPriorityOverEarlierFailure() {
        val report = TaskRunReport()
        report.record(TaskAction.SetVolume(50), TaskActionOutcome.FAILED)
        val handoff = TaskAction.AirplaneMode(ToggleActionType.TURN_ON)
        assertTrue(report.record(handoff, TaskActionOutcome.MANUAL_REQUIRED))
        assertEquals(handoff to TaskActionOutcome.MANUAL_REQUIRED, report.unresolved)
    }

    @Test
    fun acceptedIsNotConfirmedWithoutMatchingReadback() {
        assertEquals(TaskActionOutcome.CONFIRMED, controlOutcome(true, true))
        assertEquals(TaskActionOutcome.UNVERIFIED, controlOutcome(true, null))
        assertEquals(TaskActionOutcome.UNVERIFIED, controlOutcome(true, false))
        assertEquals(TaskActionOutcome.FAILED, controlOutcome(false, true))
    }

    @Test
    fun onlyConfirmedOutcomesCanProduceSuccess() {
        val report = TaskRunReport()
        assertFalse(report.record(TaskAction.SetVolume(50), TaskActionOutcome.CONFIRMED))
        assertTrue(report.canConfirm)
        assertNull(report.unresolved)
    }

    @Test
    fun failedVariableMutationStopsInvocationAndCannotProduceConfirmation() {
        val actions = VariableScope.entries.flatMap { scope ->
            listOf(
                TaskAction.SetVariable(scope = scope),
                TaskAction.AddToVariable(scope = scope),
                TaskAction.MathOperation(targetScope = scope),
            )
        }
        actions.forEach { action ->
            val report = TaskRunReport()
            assertTrue(report.record(action, TaskActionOutcome.FAILED))
            assertFalse(report.canConfirm)
            assertEquals(action to TaskActionOutcome.FAILED, report.unresolved)
        }
    }

    @Test
    fun successfulGlobalMutationCanBeConfirmed() {
        val report = TaskRunReport()
        assertFalse(report.record(TaskAction.AddToVariable(scope = VariableScope.GLOBAL), TaskActionOutcome.CONFIRMED))
        assertTrue(report.canConfirm)
    }

    @Test
    fun rejectedPlatformEffectsReportFailedAndAcceptedEffectsRemainUnverified() {
        var requests = 0
        assertEquals(TaskActionOutcome.FAILED, requestedTaskEffect { requests++; false })
        assertEquals(TaskActionOutcome.FAILED, requestedTaskEffect { requests++; throw SecurityException() })
        assertEquals(TaskActionOutcome.UNVERIFIED, requestedTaskEffect { requests++; true })
        assertEquals(3, requests)
    }

    @Test
    fun platformEffectCancellationAndGlobalReadFailureAreNeverOrdinaryRejections() {
        val cancelled = kotlinx.coroutines.CancellationException("cancelled")
        assertSame(cancelled, assertThrows(kotlinx.coroutines.CancellationException::class.java) {
            requestedTaskEffect { throw cancelled }
        })
        assertSame(cancelled, assertThrows(kotlinx.coroutines.CancellationException::class.java) {
            settingsHandoffOutcome { throw cancelled }
        })
        val readFailure = GlobalVariableReadException(IllegalStateException("unavailable"))
        assertSame(readFailure, assertThrows(GlobalVariableReadException::class.java) {
            requestedTaskEffect { throw readFailure }
        })
    }

    @Test
    fun actualRejectionReplacesAnEarlierUnverifiedActionInTheRunReport() {
        val report = TaskRunReport()
        report.record(TaskAction.TakeScreenshot, requestedTaskEffect { true })
        report.record(TaskAction.LockDevice, requestedTaskEffect { false })
        assertEquals(TaskAction.LockDevice to TaskActionOutcome.FAILED, report.unresolved)
    }

}
