package com.droidisland.app.tasks

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class SimulationTest {
    @Test fun batteryExamplesUseTheSameCrossingsAsTheService() {
        val below = TaskTrigger.DeviceEvent(eventType = DeviceEventType.BATTERY_BELOW_LEVEL, batteryThreshold = 20)
        assertTrue(below.matchesBatteryTransition(21, 19))
        assertTrue(below.matchesBatteryTransition(21, 20))
        assertFalse(below.matchesBatteryTransition(20, 19))
        assertFalse(below.matchesBatteryTransition(19, 19))
        val above = below.copy(eventType = DeviceEventType.BATTERY_ABOVE_LEVEL)
        assertTrue(above.matchesBatteryTransition(19, 20))
        assertFalse(above.matchesBatteryTransition(20, 21))
    }

    @Test fun nestedShortcutsAndVariablesUseAnIsolatedTrace() =
        runBlocking {
            val original = mutableMapOf("count" to "1")
            val nested =
                TaskShortcut(
                    name = "inner",
                    actions =
                        listOf(
                            TaskAction.SetVolume(25),
                            TaskAction.StopShortcut,
                            TaskAction.LockDevice,
                        ),
                )
            val actions =
                listOf(
                    TaskAction.AddToVariable("count", "1", VariableScope.GLOBAL),
                    TaskAction.RepeatStart("{count}"),
                    TaskAction.RunShortcut(shortcutId = nested.id),
                    TaskAction.RepeatEnd(),
                    TaskAction.SetBrightness(30),
                )
            val result = TaskExecutor.simulate(actions, listOf(nested), original)
            assertFalse(result.truncated)
            assertEquals(
                listOf(
                    actions[0],
                    actions[2],
                    nested.actions[0],
                    TaskAction.StopShortcut,
                    actions[2],
                    nested.actions[0],
                    TaskAction.StopShortcut,
                    actions.last(),
                ),
                result.actions,
            )
            assertEquals(mapOf("count" to "1"), original)
        }

    @Test fun simulationBoundsLargeLoopsAndSkipsRealWaits() =
        runBlocking {
            val wait = TaskAction.WaitBlock("300")
            val result =
                TaskExecutor.simulate(
                    listOf(TaskAction.RepeatStart("1000"), wait, TaskAction.RepeatEnd()),
                    emptyList(),
                    emptyMap(),
                )
            assertTrue(result.truncated)
            assertEquals(List(100) { wait }, result.actions)
        }

    @Test fun nonNumericRepeatCountFromAVariableSkipsOnlyThatLoop() =
        runBlocking {
            val actions =
                listOf(
                    TaskAction.RepeatStart("{count}"),
                    TaskAction.LockDevice,
                    TaskAction.RepeatEnd(),
                    TaskAction.SetVolume(12),
                )
            val result = TaskExecutor.simulate(actions, emptyList(), mapOf("count" to "NaN"))
            assertEquals(listOf(TaskAction.SetVolume(12)), result.actions)
        }

    @Test fun legacyReferencesWithoutIdsCanStillRunByName() =
        runBlocking {
            val old = TaskAction.RunShortcut(shortcutName = "Legacy")
            val nested = TaskShortcut(name = "Legacy", actions = listOf(TaskAction.SetVolume(35)))
            val result = TaskExecutor.simulate(listOf(old), listOf(nested), emptyMap())
            assertEquals(listOf(old, TaskAction.SetVolume(35)), result.actions)
        }

    @Test fun missingNestedShortcutDoesNotRunAnotherShortcutWithTheSameName() =
        runBlocking {
            val old = TaskAction.RunShortcut(shortcutId = "deleted", shortcutName = "Shared name")
            val unrelated = TaskShortcut(id = "new", name = "Shared name", actions = listOf(TaskAction.LockDevice))
            val result = TaskExecutor.simulate(listOf(old), listOf(unrelated), emptyMap())
            assertEquals(listOf(old), result.actions)
        }

    @Test
    fun blankNormalizedNamesNeverConfirmAndStopDependentActions() = runBlocking {
        for (scope in VariableScope.entries) {
            for (name in listOf("", " ", "{}", "\$", "{\$}")) {
                val actions =
                    listOf(
                        TaskAction.SetVariable(name, "7", scope),
                        TaskAction.AddToVariable(name, "1", scope),
                        TaskAction.MathOperation(targetVar = name, targetScope = scope),
                    )
                for (action in actions) {
                    var writes = 0
                    val result = TaskExecutor.simulate(
                        listOf(action, TaskAction.LockDevice),
                        emptyList(),
                        readGlobalVariable = { error("invalid key must not be read") },
                        mutateGlobalVariable = { _, _ -> writes++; true },
                    )
                    assertEquals(listOf(action), result.actions)
                    assertEquals(action, result.failedAction)
                    assertEquals(0, writes)
                }
            }
        }
    }

    @Test
    fun globalReadAndWriteFailuresStopWithoutFollowingActions() = runBlocking {
        val action = TaskAction.AddToVariable("counter", "1", VariableScope.GLOBAL)
        val following = TaskAction.LockDevice
        val readFailure = TaskExecutor.simulate(
            listOf(action, following),
            emptyList(),
            readGlobalVariable = { throw GlobalVariableReadException(IllegalStateException("fixture")) },
            mutateGlobalVariable = { _, resolve -> resolve(); true },
        )
        assertEquals(listOf(action), readFailure.actions)
        assertEquals(action, readFailure.failedAction)
        assertTrue(readFailure.globalReadFailed)

        for (write in listOf<(String) -> Boolean>({ false }, { throw IllegalStateException("fixture") })) {
            val store = GlobalVariableStore({ """{"counter":"2","keep":"safe"}""" }, write)
            val failed = TaskExecutor.simulate(
                listOf(action, following),
                emptyList(),
                store::get,
                store::mutate,
            )
            assertEquals(listOf(action), failed.actions)
            assertEquals(action, failed.failedAction)
            // A failed commit can mutate SharedPreferences' RAM cache. No subsequent read
            // is trusted before an explicitly confirmed recovery.
            assertTrue(runCatching { store.snapshot() }.exceptionOrNull() is GlobalVariableReadException)
        }
    }

    @Test
    fun nestedRepeatRestoresOuterIterationAndPreviousVariables() = runBlocking {
        val globals = mutableMapOf<String, String>()
        val actions = listOf(
            TaskAction.SetVariable("index", "7"),
            TaskAction.SetVariable("iteration", "8"),
            TaskAction.RepeatStart("2", "outer"),
            TaskAction.RepeatStart("3", "inner"),
            TaskAction.RepeatEnd("inner"),
            TaskAction.AddToVariable("indices", "{index}", VariableScope.GLOBAL),
            TaskAction.AddToVariable("iterations", "{iteration}", VariableScope.GLOBAL),
            TaskAction.RepeatEnd("outer"),
            TaskAction.SetVariable("lastIndex", "{index}", VariableScope.GLOBAL),
            TaskAction.SetVariable("lastIteration", "{iteration}", VariableScope.GLOBAL),
        )
        val result = TaskExecutor.simulate(
            actions,
            emptyList(),
            readGlobalVariable = { globals[it] ?: "0" },
            mutateGlobalVariable = { key, resolve -> globals[key] = resolve(); true },
        )
        assertFalse(result.truncated)
        assertNull(result.failedAction)
        assertEquals(mapOf("indices" to "1", "iterations" to "3", "lastIndex" to "7", "lastIteration" to "8"), globals)
    }

    @Test
    fun multiplyNestedEmptyRepeatConsumesTraversalBudget() = runBlocking {
        val actions = listOf(
            TaskAction.RepeatStart("1000", "outer"),
            TaskAction.RepeatStart("1000", "inner"),
            TaskAction.RepeatEnd("inner"),
            TaskAction.RepeatEnd("outer"),
            TaskAction.LockDevice,
        )
        val result = TaskExecutor.simulate(actions, emptyList(), emptyMap())
        assertTrue(result.truncated)
        assertTrue(result.actions.isEmpty())
    }
}
