package com.droidisland.app.island.charging

import kotlin.math.ceil
import kotlin.math.roundToInt

internal const val CHARGE_MINUTE_MS = 60_000L

internal data class ChargePoint(
    val elapsedMs: Long,
    val percent: Int,
)

internal enum class ChargeEstimateSource { SYSTEM, OBSERVED }

internal data class ChargeEstimate(
    val minutes: Int,
    val source: ChargeEstimateSource,
)

internal data class ChargeTelemetry(
    val observedSinceMs: Long,
    val sampledAtMs: Long,
    val chargingSinceMs: Long?,
    val percent: Int?,
    val temperatureC: Double?,
    val charging: Boolean,
    val points: List<ChargePoint>,
    val estimate: ChargeEstimate?,
    val watts: Double? = null,
) {
    /** Do not continue to advertise an old estimate if battery broadcasts stop. */
    fun estimateAt(nowMs: Long): ChargeEstimate? = estimate?.takeIf { nowMs - sampledAtMs in 0..5 * CHARGE_MINUTE_MS }
}

internal fun batteryPercentage(
    level: Int?,
    scale: Int?,
): Int? {
    if (level == null || scale == null || scale <= 0 || level !in 0..scale) return null
    return (level * 100.0 / scale).roundToInt()
}

internal fun batteryTemperature(tenths: Int?): Double? = tenths?.takeIf { it in -400..900 }?.div(10.0)

/** Battery-side power only: Android reports current in µA and voltage in mV. */
internal fun measuredBatteryWatts(
    currentMicroamps: Int?,
    voltageMillivolts: Int?,
): Double? {
    if (currentMicroamps == null || voltageMillivolts == null ||
        currentMicroamps !in 1..40_000_000 || voltageMillivolts !in 2500..25000
    ) {
        return null
    }
    return (currentMicroamps / 1_000_000.0 * voltageMillivolts / 1_000.0)
        .takeIf { it in 0.1..240.0 }
}

internal fun updateChargeTelemetry(
    previous: ChargeTelemetry?,
    plugged: Boolean,
    charging: Boolean,
    currentPercent: Int?,
    temperatureTenths: Int?,
    systemRemainingMs: Long?,
    elapsedRealtimeMs: Long,
    measuredWatts: Double? = null,
): ChargeTelemetry? {
    if (!plugged || elapsedRealtimeMs < 0) return null
    val current = currentPercent?.takeIf { it in 0..100 }
    val start = previous?.takeIf { elapsedRealtimeMs >= it.sampledAtMs }
    val observedSince = start?.observedSinceMs ?: elapsedRealtimeMs
    val chargingNow = charging && current != 100
    val chargingSince = if (chargingNow) start?.chargingSinceMs ?: elapsedRealtimeMs else null
    var points = start?.points.orEmpty()
    if (current != null) {
        val point = ChargePoint(elapsedRealtimeMs, current)
        val last = points.lastOrNull()
        points =
            when {
                last == null -> {
                    listOf(point)
                }

                last.elapsedMs == elapsedRealtimeMs -> {
                    points.dropLast(1) + point
                }

                last.percent != current || elapsedRealtimeMs - last.elapsedMs >= CHARGE_MINUTE_MS -> {
                    (points + point).takeLast(120)
                }

                else -> {
                    points
                }
            }
    }
    val estimate =
        if (chargingNow && current != null) {
            val validOsEstimate = systemRemainingMs?.takeIf { it in 1..24 * 60 * CHARGE_MINUTE_MS }
            if (validOsEstimate != null) {
                ChargeEstimate(ceil(validOsEstimate / CHARGE_MINUTE_MS.toDouble()).toInt(), ChargeEstimateSource.SYSTEM)
            } else {
                observedEta(points, chargingSince ?: elapsedRealtimeMs, current, elapsedRealtimeMs)
            }
        } else {
            null
        }
    return ChargeTelemetry(
        observedSince,
        elapsedRealtimeMs,
        chargingSince,
        current,
        batteryTemperature(temperatureTenths),
        chargingNow,
        points,
        estimate,
        measuredWatts?.takeIf { chargingNow && it.isFinite() && it in 0.1..240.0 },
    )
}

private fun observedEta(
    points: List<ChargePoint>,
    chargingSince: Long,
    current: Int,
    now: Long,
): ChargeEstimate? {
    val recent = points.filter { it.elapsedMs >= maxOf(chargingSince, now - 30 * CHARGE_MINUTE_MS) }
    if (recent.size < 3 || recent.last().percent != current) return null
    val transitions = recent.zipWithNext()
    if (transitions.any { (a, b) -> b.percent < a.percent }) return null
    val rises = transitions.filter { (a, b) -> b.percent > a.percent }
    if (rises.size < 2 || now - rises.last().second.elapsedMs > 5 * CHARGE_MINUTE_MS) return null
    val gain = current - recent.first().percent
    val duration = now - recent.first().elapsedMs
    if (gain < 3 || duration < 5 * CHARGE_MINUTE_MS) return null
    val minutes = ceil((100 - current) * duration.toDouble() / (gain * CHARGE_MINUTE_MS)).toInt()
    return minutes.takeIf { it in 1..24 * 60 }?.let { ChargeEstimate(it, ChargeEstimateSource.OBSERVED) }
}
