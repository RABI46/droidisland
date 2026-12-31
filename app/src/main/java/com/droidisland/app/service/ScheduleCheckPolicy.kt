package com.droidisland.app.service

import kotlinx.coroutines.CancellationException

internal enum class ScheduleCheckKind { SYSTEM_TOOLS, TASK_AUTOMATION }
internal enum class ScheduleCheckFailure { PERMISSION_DENIED, INVALID_STATE, UNEXPECTED }

internal suspend fun runScheduleCheck(
    kind: ScheduleCheckKind,
    check: suspend () -> Unit,
    report: (ScheduleCheckKind, ScheduleCheckFailure) -> Unit,
) {
    try {
        check()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: SecurityException) {
        report(kind, ScheduleCheckFailure.PERMISSION_DENIED)
    } catch (_: IllegalStateException) {
        report(kind, ScheduleCheckFailure.INVALID_STATE)
    } catch (_: Exception) {
        report(kind, ScheduleCheckFailure.UNEXPECTED)
    }
}
