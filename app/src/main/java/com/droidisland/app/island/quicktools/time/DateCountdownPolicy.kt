package com.droidisland.app.island.quicktools.time

import java.time.LocalDateTime
import java.time.ZoneId

/** A dated countdown is an absolute wall-clock instant, including across restart or reboot. */
internal data class DateCountdownState(
    val deadlineEpochMs: Long? = null,
    val nowEpochMs: Long = 0L,
) {
    val hasDeadline: Boolean get() = deadlineEpochMs != null
    val remainingMs: Long
        get() {
            val deadline = deadlineEpochMs ?: return 0L
            if (deadline <= nowEpochMs) return 0L
            return runCatching { Math.subtractExact(deadline, nowEpochMs) }.getOrDefault(Long.MAX_VALUE)
        }
    val isComplete: Boolean get() = hasDeadline && remainingMs == 0L
}

/** Reject past, nonexistent DST wall times and choose the first future occurrence of an overlap. */
internal fun resolveFutureDeadline(
    local: LocalDateTime,
    zone: ZoneId,
    nowEpochMs: Long,
): Long? =
    runCatching {
        zone.rules
            .getValidOffsets(local)
            .map { local.toInstant(it).toEpochMilli() }
            .filter { it > nowEpochMs }
            .minOrNull()
    }.getOrNull()

internal data class CountdownParts(
    val days: Long,
    val hours: Int,
    val minutes: Int,
    val seconds: Int,
)

internal fun countdownParts(remainingMs: Long): CountdownParts {
    val millis = remainingMs.coerceAtLeast(0L)
    val seconds = millis / 1_000L + if (millis % 1_000L == 0L) 0L else 1L
    return CountdownParts(
        seconds / 86_400L,
        ((seconds / 3_600L) % 24L).toInt(),
        ((seconds / 60L) % 60L).toInt(),
        (seconds % 60L).toInt(),
    )
}
