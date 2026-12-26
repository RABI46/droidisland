package com.droidisland.app.island.quicktools

import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.roundToInt

/** A dated countdown is an absolute wall-clock instant, including across restart or reboot. */
internal data class DateCountdownState(
    val deadlineEpochMs: Long? = null,
    val nowEpochMs: Long = 0L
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
internal fun resolveFutureDeadline(local: LocalDateTime, zone: ZoneId, nowEpochMs: Long): Long? =
    runCatching {
        zone.rules.getValidOffsets(local)
            .map { local.toInstant(it).toEpochMilli() }
            .filter { it > nowEpochMs }
            .minOrNull()
    }.getOrNull()

internal data class CountdownParts(val days: Long, val hours: Int, val minutes: Int, val seconds: Int)

internal fun countdownParts(remainingMs: Long): CountdownParts {
    val millis = remainingMs.coerceAtLeast(0L)
    val seconds = millis / 1_000L + if (millis % 1_000L == 0L) 0L else 1L
    return CountdownParts(seconds / 86_400L, ((seconds / 3_600L) % 24L).toInt(),
        ((seconds / 60L) % 60L).toInt(), (seconds % 60L).toInt())
}

/** Actual OS-reported value and range. A missing or fixed range remains unavailable. */
internal data class DeviceLevel(val value: Int, val min: Int, val max: Int) {
    init { require(max > min && value in min..max) }
    val fraction: Float get() = ((value.toDouble() - min) / (max.toDouble() - min)).toFloat().coerceIn(0f, 1f)
    val percentage: Int get() = (fraction * 100f).roundToInt()
    fun valueAt(fraction: Float): Int =
        (min + (if (fraction.isFinite()) fraction.coerceIn(0f, 1f) else this.fraction) * (max.toDouble() - min))
            .roundToInt().coerceIn(min, max)

    companion object {
        fun from(value: Int, min: Int, max: Int): DeviceLevel? =
            if (max > min && value in min..max) DeviceLevel(value, min, max) else null
    }
}
