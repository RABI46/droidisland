package com.droidisland.app.tasks

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class RepeatStructureTest {
    private fun start(
        id: String,
        count: String = "2",
    ) = TaskAction.RepeatStart(count, id)

    private fun end(id: String) = TaskAction.RepeatEnd(id)

    @Test
    fun explicitlyMatchedNestedRepeatsUseSharedBoundsAndIndentation() =
        runBlocking {
            val first = TaskAction.SetVolume(11)
            val inner = TaskAction.SetVolume(22)
            val tail = TaskAction.SetVolume(33)
            val actions = listOf(start("outer"), first, start("inner", "3"), inner, end("inner"), end("outer"), tail)
            val shape = RepeatStructure.analyze(actions)
            assertTrue(shape.isValid)
            assertEquals(5, shape.endForStart(0))
            assertEquals(4, shape.endForStart(2))
            assertEquals(listOf(0, 1, 1, 2, 1, 0, 0), shape.nestingDepths)

            val trace = TaskExecutor.simulate(actions, emptyList(), emptyMap())
            assertFalse(trace.malformedRepeat)
            assertFalse(trace.truncated)
            assertEquals(listOf(first, inner, inner, inner, first, inner, inner, inner, tail), trace.actions)
        }

    @Test
    fun blankLegacyEndUsesInnermostStartAndUnwrapKeepsBody() =
        runBlocking {
            val action = TaskAction.SetVolume(15)
            val tail = TaskAction.GoHome
            val actions = listOf(start("legacy"), action, TaskAction.RepeatEnd(), tail)
            val shape = RepeatStructure.analyze(actions)
            assertTrue(shape.isValid)
            assertEquals(2, shape.partner(0))
            assertEquals(listOf(action, tail), actions.removeRepeatAwareAction(0, shape))
            assertEquals(listOf(action, tail), actions.removeRepeatAwareAction(2, shape))
            assertEquals(listOf(action, action, tail), TaskExecutor.simulate(actions, emptyList(), emptyMap()).actions)
        }

    @Test
    fun unmatchedStartDoesNotRepeatRemainingActions() =
        runBlocking {
            val first = TaskAction.SetVolume(11)
            val tail = TaskAction.SetBrightness(30)
            val actions = listOf(first, start("unclosed", "100"), tail)
            val shape = RepeatStructure.analyze(actions)
            assertFalse(shape.isValid)
            assertEquals(setOf(1), shape.invalidBoundaries)
            assertEquals(listOf(0, 0, 0), shape.nestingDepths)
            assertEquals(listOf(first, tail), actions.removeRepeatAwareAction(1, shape))
            val trace = TaskExecutor.simulate(actions, emptyList(), emptyMap())
            assertTrue(trace.malformedRepeat)
            assertEquals(listOf(first, tail), trace.actions)
        }

    @Test
    fun crossingEndsAreNotPairedAndValidLaterBlockStillRuns() =
        runBlocking {
            val inside = TaskAction.SetVolume(20)
            val between = TaskAction.SetVolume(40)
            val after = TaskAction.SetVolume(60)
            val explicit = TaskAction.SetVolume(90)
            val actions =
                listOf(
                    start("outer"),
                    start("inner"),
                    inside,
                    end("outer"),
                    between,
                    end("inner"),
                    after,
                    start("valid"),
                    explicit,
                    end("valid"),
                )
            val shape = RepeatStructure.analyze(actions)
            assertEquals(setOf(0, 1, 3, 5), shape.invalidBoundaries)
            assertEquals(9, shape.endForStart(7))
            val trace = TaskExecutor.simulate(actions, emptyList(), emptyMap())
            assertTrue(trace.malformedRepeat)
            assertEquals(listOf(inside, between, after, explicit, explicit), trace.actions)
        }

    @Test
    fun duplicateIdsAndOrphanEndsCannotCreateRepeats() =
        runBlocking {
            val action = TaskAction.SetVolume(20)
            val actions = listOf(end("orphan"), start("duplicate"), action, end("duplicate"), start("duplicate"), action, end("duplicate"))
            val shape = RepeatStructure.analyze(actions)
            assertEquals(setOf(0, 1, 3, 4, 6), shape.invalidBoundaries)
            val trace = TaskExecutor.simulate(actions, emptyList(), emptyMap())
            assertTrue(trace.malformedRepeat)
            assertEquals(listOf(action, action), trace.actions)
        }

    @Test
    fun zeroCountSkipsOnlyMatchedBodyAndStopEndsEntireCurrentShortcut() =
        runBlocking {
            val skipped = TaskAction.LockDevice
            val executed = TaskAction.SetVolume(20)
            val actions =
                listOf(
                    start("zero", "0"),
                    skipped,
                    end("zero"),
                    start("stopping", "5"),
                    executed,
                    TaskAction.StopShortcut,
                    skipped,
                    end("stopping"),
                    skipped,
                )
            val trace = TaskExecutor.simulate(actions, emptyList(), emptyMap())
            assertFalse(trace.malformedRepeat)
            assertEquals(listOf(executed, TaskAction.StopShortcut), trace.actions)
        }
}
