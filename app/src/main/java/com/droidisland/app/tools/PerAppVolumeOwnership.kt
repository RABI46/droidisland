package com.droidisland.app.tools

/** Owns only the shared media volume we most recently confirmed. Calls are serialized by the caller. */
internal class PerAppVolumeOwnership {
    private var baseline: Int? = null
    private var expected: Int? = null
    private var yielded = false

    /** Null target releases the rule. A failed/missing read never authorizes a write. */
    fun reconcile(target: Int?, observed: Int?, writeConfirmed: (Int) -> Boolean) {
        if (yielded) {
            if (target == null) clear()
            return
        }
        if (observed == null) return
        if (baseline == null) {
            if (target == null) return
            baseline = observed
            expected = observed
        }
        if (expected != observed) {
            // The system/user changed the stream, or our previous write was not confirmed.
            clear()
            yielded = target != null
            return
        }
        val destination = target ?: checkNotNull(baseline)
        if (observed != destination && !writeConfirmed(destination)) return
        if (target == null) {
            clear()
        } else {
            expected = destination
        }
    }

    /** Explicit direct control wins even when the new value equals our last confirmed value. */
    fun yieldToManual(demandActive: Boolean) {
        clear()
        yielded = demandActive
    }

    private fun clear() {
        baseline = null
        expected = null
        yielded = false
    }
}

internal enum class MediaVolumeRequestOutcome { CONFIRMED, UNVERIFIED, REJECTED }

/** An off/on cycle invalidates commands queued under the previous master state. */
internal fun perAppVolumeMutationIsCurrent(
    enabled: Boolean,
    requestRevision: Long,
    currentRevision: Long,
    ruleMatches: Boolean,
): Boolean = enabled && requestRevision == currentRevision && ruleMatches
