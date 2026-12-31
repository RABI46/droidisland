package com.droidisland.app.tools

/** User-configured routine values, encoded with the same native brightness+mode representation. */
internal data class BrightnessRoutineDemand(
    val id: String,
    val target: Int,
    val restore: Int,
)

/**
 * Tracks only verified requests, never an attempted write. An external/manual change
 * releases ownership without restoration and suppresses automation until that demand ends.
 */
internal class BrightnessRoutineOwnership {
    private var active: BrightnessRoutineDemand? = null
    private var expected: Int? = null
    private var yielded: BrightnessRoutineDemand? = null
    val hasOwnership: Boolean get() = active != null
    val suppressesAutomation: Boolean get() = yielded != null

    data class Write(
        val demand: BrightnessRoutineDemand,
        val target: Int,
        val observed: Int,
        val releasing: Boolean,
    )

    fun plan(demand: BrightnessRoutineDemand?, observed: Int?): Write? {
        if (demand == null && yielded != null) {
            yielded = null
            return null
        }
        if (yielded != null) return null
        observed ?: return null
        val current = active
        if (current != null && observed != expected) {
            yieldToManual(demand)
            return null
        }
        if (demand == null) return current?.let { Write(it, it.restore, observed, true) }
        if (current == demand && observed == expected) return null
        return Write(demand, demand.target, observed, false)
    }

    fun complete(write: Write, confirmed: Boolean, observedAfter: Int?) {
        if (!confirmed || observedAfter != write.target) {
            if (observedAfter != write.observed) yieldToManual(if (write.releasing) null else write.demand)
            return
        }
        if (write.releasing) {
            active = null
            expected = null
        } else {
            active = write.demand
            expected = write.target
        }
    }

    fun yieldToManual(demand: BrightnessRoutineDemand?) {
        active = null
        expected = null
        yielded = demand
    }
}

/** First active automatic owner wins until release; neither automatic writer stacks over the other. */
internal fun routineMayWrite(batteryBlocks: Boolean, routineOwns: Boolean): Boolean =
    routineOwns || !batteryBlocks
