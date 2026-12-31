package com.droidisland.app.tools

import kotlin.math.roundToInt

internal const val NIGHT_LIGHT_ACTIVATED = "night_display_activated"
internal const val NIGHT_LIGHT_TEMPERATURE = "night_display_color_temperature"

internal data class NightLightDemand(
    val schedule: Boolean,
    val app: Boolean,
) {
    val active: Boolean get() = schedule || app
}

internal fun nightLightTemperatureForPercent(percent: Int): Int =
    (4082 - ((percent.coerceIn(0, 100) / 100f) * (4082 - 2596))).roundToInt()

/**
 * Owns one observed system value for the union of active automation demands.
 * No acquisition without read-back; no restoration over a manual/external change.
 * Calls are serialized and a planned write must complete before planning another.
 */
internal class NightLightOwnership<T : Any> {
    private var baseline: T? = null
    private var expected: T? = null
    private var yielded = false
    val hasYielded: Boolean get() = yielded

    fun plan(demand: NightLightDemand, target: T, observed: T?): T? {
        if (yielded) {
            if (!demand.active) clear()
            return null
        }
        if (observed == null) return null
        val previous = baseline
        if (previous == null) {
            if (!demand.active) return null
            baseline = observed
            expected = observed
        }
        if (observed != expected) {
            // An external change or unconfirmed write is not ours to overwrite.
            yieldToManual(demand)
            return null
        }
        val destination = if (demand.active) target else checkNotNull(baseline)
        if (observed == destination) {
            if (!demand.active) clear()
            return null
        }
        return destination
    }

    fun complete(requested: T, confirmed: Boolean) {
        if (confirmed && baseline != null) expected = requested
    }

    fun yieldToManual(demand: NightLightDemand) {
        clear()
        yielded = demand.active
    }

    private fun clear() {
        baseline = null
        expected = null
        yielded = false
    }
}
