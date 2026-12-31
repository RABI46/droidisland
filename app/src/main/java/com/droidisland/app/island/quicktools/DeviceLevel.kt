package com.droidisland.app.island.quicktools

import kotlin.math.roundToInt

/** Actual OS-reported value and range. A missing or fixed range remains unavailable. */
internal data class DeviceLevel(
    val value: Int,
    val min: Int,
    val max: Int,
) {
    init {
        require(max > min && value in min..max)
    }

    val fraction: Float get() = ((value.toDouble() - min) / (max.toDouble() - min)).toFloat().coerceIn(0f, 1f)
    val percentage: Int get() = (fraction * 100f).roundToInt()

    fun valueAt(fraction: Float): Int =
        (min + (if (fraction.isFinite()) fraction.coerceIn(0f, 1f) else this.fraction) * (max.toDouble() - min))
            .roundToInt()
            .coerceIn(min, max)

    companion object {
        fun from(
            value: Int,
            min: Int,
            max: Int,
        ): DeviceLevel? = if (max > min && value in min..max) DeviceLevel(value, min, max) else null
    }
}
