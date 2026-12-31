package com.droidisland.app.island.quicktools.power

internal data class ChargeAlertDecision(
    val shouldNotify: Boolean,
    val sent: Boolean,
)

internal fun evaluateChargeAlert(
    enabled: Boolean,
    plugged: Boolean,
    charging: Boolean,
    percentage: Int?,
    threshold: Int,
    sent: Boolean,
): ChargeAlertDecision {
    if (!plugged) return ChargeAlertDecision(false, false)
    val shouldNotify =
        enabled && charging && !sent &&
            percentage != null && percentage in 0..100 && threshold in 1..100 &&
            percentage >= threshold
    return ChargeAlertDecision(shouldNotify, sent)
}

internal fun sleepDeadline(
    now: Long,
    minutes: Int,
): Long? {
    if (now < 0 || minutes !in setOf(15, 30, 60)) return null
    val delay = minutes * 60_000L
    return if (now <= Long.MAX_VALUE - delay) now + delay else null
}

internal fun sleepExpired(
    deadline: Long?,
    now: Long,
): Boolean = deadline != null && now >= deadline
