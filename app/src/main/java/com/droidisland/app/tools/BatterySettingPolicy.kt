package com.droidisland.app.tools

import kotlin.math.roundToInt

internal enum class BatteryControl {
    LOW_POWER, SHORT_TIMEOUT, DARK_MODE, AOD_DISABLED, ANIMATIONS_DISABLED, SYNC_PAUSED, BRIGHTNESS_REDUCTION
}

/** Desired configuration and current observed status are deliberately independent. */
internal data class BatterySettingStatus(
    val observed: Boolean? = null,
    val pending: Boolean = false,
    val failed: Boolean = false,
)

/**
 * Main-thread owner of one reversible setting. The persisted checkpoint is
 * either empty, yielded, interrupted, or a confirmed original/last value.
 * A write-ahead marker stops a recreated process from acquiring its own
 * incomplete write as a fresh baseline.
 */
internal class BatterySettingLease(
    private val load: () -> String? = { "v1:empty" },
    private val save: (String) -> Boolean = { true },
    private val valid: (Int) -> Boolean = { it >= 0 },
    missingMayBeOwned: Boolean = false,
    private val validRecord: (Int, Int) -> Boolean = { original, last -> valid(original) && valid(last) },
) {
    private var baseline: Int? = null
    private var expected: Int? = null
    private var yielded = false
    private var unavailable = false
    private var inFlight: Write? = null
    val canApply: Boolean get() = !unavailable && !yielded
    val hasOwnership: Boolean get() = baseline != null || inFlight != null

    /** Explicit manual action supersedes a confirmed automatic owner without restoring it. */
    fun yieldToManual(demandActive: Boolean): Boolean {
        if (inFlight != null || unavailable) return false
        if (!checkpoint(if (demandActive) "v1:yield" else "v1:empty")) return false
        baseline = null
        expected = null
        yielded = demandActive
        return true
    }


    data class Write(val target: Int, val baseline: Int, val releasing: Boolean, val observed: Int)

    init {
        try {
            val raw = load()
            when (raw) {
                null -> {
                    if (missingMayBeOwned) unavailable = true
                    else if (!save("v1:empty")) unavailable = true
                }
                "v1:empty" -> Unit
                "v1:yield" -> yielded = true
                "v1:pending" -> unavailable = true
                else -> {
                    val fields = raw.split(':')
                    require(fields.size == 3 && fields[0] == "v1")
                    val original = requireNotNull(fields[1].toIntOrNull())
                    val last = requireNotNull(fields[2].toIntOrNull())
                    require(valid(original) && valid(last) && validRecord(original, last))
                    baseline = original
                    expected = last
                }
            }
        } catch (_: Exception) {
            unavailable = true
        }
    }

    private fun checkpoint(value: String): Boolean {
        val saved = runCatching { save(value) }.getOrDefault(false)
        if (!saved) unavailable = true
        return saved
    }

    fun plan(observed: Int?, enabled: Boolean, targetFor: (Int) -> Int): Write? {
        if (unavailable || inFlight != null || observed == null || !valid(observed)) return null
        if (baseline != null && observed != expected) {
            // Yield for the remainder of this demand instead of re-acquiring the user's change.
            if (!checkpoint(if (enabled) "v1:yield" else "v1:empty")) return null
            baseline = null
            expected = null
            yielded = enabled
            return null
        }
        if (yielded) {
            if (!enabled && checkpoint("v1:empty")) yielded = false
            return null
        }
        val original = baseline
        if (!enabled) return original?.let { Write(it, it, true, observed) }
        val base = original ?: observed
        val target = targetFor(base)
        return if (!valid(target) || !validRecord(base, target) || target == observed) null else Write(target, base, false, observed)
    }

    /** Persist only an uncertainty marker before touching Android. */
    fun begin(write: Write): Boolean {
        if (!canApply || inFlight != null || !checkpoint("v1:pending")) return false
        inFlight = write
        return true
    }

    /** Commit confirmed ownership only after read-back; failed unknown writes remain blocked. */
    fun complete(write: Write, confirmed: Boolean, observedAfter: Int?): Boolean {
        if (write != inFlight) return false
        inFlight = null
        if (!confirmed) {
            if (observedAfter != write.observed) {
                // A failed readback or an intervening change is uncertain. Keep pending marker.
                unavailable = true
                return false
            }
            // Native value is known unchanged, so previous confirmed ownership remains valid.
            if (!checkpoint(confirmedRecord())) return false
            return false
        }
        if (observedAfter != write.target) {
            unavailable = true
            return false
        }
        if (!checkpoint(if (write.releasing) "v1:empty" else "v1:${write.baseline}:${write.target}")) return false
        if (write.releasing) {
            baseline = null
            expected = null
        } else {
            baseline = write.baseline
            expected = write.target
        }
        return true
    }

    private fun confirmedRecord() = baseline?.let { "v1:$it:${checkNotNull(expected)}" } ?: "v1:empty"
}

internal fun shortTimeoutTarget(observed: Int): Int = minOf(observed, 15_000)

/** Encode brightness and mode together: automatic/manual mode is also an ownership observation. */
internal fun brightnessSetting(raw: Int, mode: Int): Int? =
    if (raw in 0..255 && mode in 0..1) raw * 2 + mode else null
internal fun brightnessRaw(value: Int): Int = value / 2
internal fun brightnessMode(value: Int): Int = value % 2
internal fun reducedBrightnessSetting(base: Int, reductionPercent: Int): Int {
    val raw = brightnessRaw(base)
    val reduced = (raw * (100 - reductionPercent.coerceIn(5, 80)) / 100f)
        .roundToInt().coerceIn(minOf(13, raw), raw)
    return if (reduced == raw) base else checkNotNull(brightnessSetting(reduced, 0))
}
