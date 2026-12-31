package com.droidisland.app.island.clock

/** An elapsed realtime value is meaningful only on a verified identical boot. */
internal data class ClockCheckpoint(
    val bootCount: Int?,
    val elapsedMs: Long,
) {
    fun sameBootAs(now: ClockCheckpoint): Boolean =
        bootCount != null && bootCount >= 0 && bootCount == now.bootCount &&
            elapsedMs in 0..now.elapsedMs

    fun deadlineAfter(remainingMs: Long): Long? =
        if (elapsedMs >= 0 && remainingMs >= 0 && elapsedMs <= Long.MAX_VALUE - remainingMs) {
            elapsedMs + remainingMs
        } else {
            null
        }
}

internal const val MAX_TIMER_MS = 86_400_000L
internal const val MAX_STOPWATCH_LAPS = 10_000
private const val MAX_STOPWATCH_MS = 3_155_760_000_000L // 100 years

internal data class StopwatchCheckpoint(
    val active: Boolean,
    val running: Boolean,
    val elapsedMs: Long,
    val laps: List<Long>,
)

internal fun StopwatchCheckpoint.isValid(): Boolean =
    elapsedMs in 0..MAX_STOPWATCH_MS && laps.size <= MAX_STOPWATCH_LAPS &&
        laps.all { it in 1..elapsedMs } && laps.zipWithNext().none { (a, b) -> b <= a } &&
        (active || (!running && elapsedMs == 0L && laps.isEmpty()))

internal fun restoreStopwatch(
    snapshot: StopwatchCheckpoint,
    saved: ClockCheckpoint,
    now: ClockCheckpoint,
): LapStopwatch {
    if (!snapshot.active || !snapshot.isValid()) {
        return LapStopwatch()
    }
    return LapStopwatch(
        startedAt = saved.elapsedMs.takeIf { snapshot.running && saved.sameBootAs(now) },
        accumulatedMs = snapshot.elapsedMs,
        laps = snapshot.laps.toList(),
        active = true,
    )
}

internal data class CountdownCheckpoint(
    val lastDurationMs: Long,
    val active: Boolean,
    val running: Boolean,
    val remainingMs: Long,
)

internal fun LocalCountdown.checkpoint(now: Long) =
    CountdownCheckpoint(
        lastDurationMs,
        active,
        deadline != null && remainingAt(now) > 0L,
        remainingAt(now),
    )

internal fun CountdownCheckpoint.isValid(): Boolean =
    lastDurationMs in 0..MAX_TIMER_MS && remainingMs in 0..lastDurationMs &&
        (!active || lastDurationMs > 0) && (active || (!running && remainingMs == 0L)) &&
        (!running || remainingMs > 0L)

internal fun restoreCountdown(
    snapshot: CountdownCheckpoint,
    saved: ClockCheckpoint,
    now: ClockCheckpoint,
): LocalCountdown {
    if (!snapshot.isValid()) {
        return LocalCountdown()
    }
    if (!snapshot.active) return LocalCountdown(lastDurationMs = snapshot.lastDurationMs)
    if (snapshot.running && saved.sameBootAs(now)) {
        val deadline = saved.deadlineAfter(snapshot.remainingMs)
        if (deadline != null && deadline > now.elapsedMs) {
            return LocalCountdown(lastDurationMs = snapshot.lastDurationMs, deadline = deadline)
        }
        // A timer that expired while the process was dead is shown finished, never replayed.
        return LocalCountdown(lastDurationMs = snapshot.lastDurationMs, pausedMs = 0L)
    }
    // A reboot or unknown boot cannot establish how long the device was off.
    // Keep the checkpoint paused rather than guessing from adjustable wall time.
    return LocalCountdown(lastDurationMs = snapshot.lastDurationMs, pausedMs = snapshot.remainingMs)
}
