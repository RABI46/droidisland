package com.droidisland.app.tasks

/** Shared structure for editor indentation/validation and the interpreter's actual repeat bounds. */
internal class RepeatStructure private constructor(
    private val endByStart: Map<Int, Int>,
    private val startByEnd: Map<Int, Int>,
    val invalidBoundaries: Set<Int>,
    val nestingDepths: List<Int>,
) {
    val isValid: Boolean get() = invalidBoundaries.isEmpty()

    fun endForStart(index: Int): Int? = endByStart[index]

    fun partner(index: Int): Int? = endByStart[index] ?: startByEnd[index]

    companion object {
        /**
         * A nonblank end ID must match the innermost open start. Older records with blank
         * end IDs retain positional (LIFO) pairing. Explicit start IDs are unique per shortcut.
         * Mismatched boundaries cannot cause an inferred repeat to consume the remaining list.
         * Unpaired markers are skipped by the interpreter; ordinary actions and independently
         * well-formed closed blocks remain executable. The editor requires valid structure to save.
         */
        fun analyze(actions: List<TaskAction>): RepeatStructure {
            val duplicateIds =
                actions.filterIsInstance<TaskAction.RepeatStart>()
                    .map { it.blockId }.filter { it.isNotBlank() }.groupingBy { it }
                    .eachCount().filterValues { it > 1 }.keys
            val open = mutableListOf<Int>()
            val pairs = mutableMapOf<Int, Int>()
            for ((index, action) in actions.withIndex()) {
                when (action) {
                    is TaskAction.RepeatStart -> {
                        if (action.blockId in duplicateIds) {
                            // Ambiguous nested ownership also invalidates open enclosing blocks.
                            open.clear()
                        } else {
                            open += index
                        }
                    }

                    is TaskAction.RepeatEnd -> {
                        val start = open.lastOrNull()
                        val startId = (start?.let { actions[it] } as? TaskAction.RepeatStart)?.blockId
                        if (start != null && (action.blockId.isBlank() || action.blockId == startId)) {
                            pairs[start] = index
                            open.removeAt(open.lastIndex)
                        } else {
                            // No crossing pairs; do not extend any surrounding repeat over an invalid end.
                            open.clear()
                        }
                    }

                    else -> Unit
                }
            }

            val reverse = pairs.entries.associate { (start, end) -> end to start }
            val invalid =
                actions.indices.filterTo(mutableSetOf()) { index ->
                    when (actions[index]) {
                        is TaskAction.RepeatStart -> index !in pairs
                        is TaskAction.RepeatEnd -> index !in reverse
                        else -> false
                    }
                }
            var depth = 0
            val depths =
                actions.indices.map { index ->
                    if (index in reverse) depth--
                    val shownDepth = depth
                    if (index in pairs) depth++
                    shownDepth
                }
            return RepeatStructure(pairs, reverse, invalid, depths)
        }
    }
}

/** Removing a matched boundary unwraps its body; no ordinary action is deleted by accident. */
internal fun List<TaskAction>.removeRepeatAwareAction(
    index: Int,
    structure: RepeatStructure = RepeatStructure.analyze(this),
): List<TaskAction> {
    val partner = structure.partner(index)
    return filterIndexed { actionIndex, _ -> actionIndex != index && actionIndex != partner }
}
