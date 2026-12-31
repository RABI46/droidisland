package com.droidisland.app.service

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ScheduleCheckPolicyTest {
    @Test
    fun failuresReportOnlyTypedKindAndCategoryAndNextCheckStillRuns() = runBlocking {
        val reports = mutableListOf<Pair<ScheduleCheckKind, ScheduleCheckFailure>>()
        val report: (ScheduleCheckKind, ScheduleCheckFailure) -> Unit = { kind, failure -> reports.add(kind to failure) }
        runScheduleCheck(ScheduleCheckKind.SYSTEM_TOOLS, { throw SecurityException("synthetic private data") }, report)
        runScheduleCheck(ScheduleCheckKind.TASK_AUTOMATION, { throw IllegalStateException("synthetic command") }, report)
        var ran = false
        runScheduleCheck(ScheduleCheckKind.TASK_AUTOMATION, { ran = true }, report)
        assertTrue(ran)
        assertEquals(listOf(
            ScheduleCheckKind.SYSTEM_TOOLS to ScheduleCheckFailure.PERMISSION_DENIED,
            ScheduleCheckKind.TASK_AUTOMATION to ScheduleCheckFailure.INVALID_STATE,
        ), reports)
    }

    @Test
    fun cancellationPropagatesWithoutBeingReportedAsAFailure() = runBlocking {
        val cancelled = CancellationException("fixture")
        var reported = false
        try {
            runScheduleCheck(ScheduleCheckKind.SYSTEM_TOOLS, { throw cancelled }) { _, _ -> reported = true }
            fail("Cancellation must escape")
        } catch (caught: CancellationException) {
            assertSame(cancelled, caught)
        }
        assertFalse(reported)
    }
}
