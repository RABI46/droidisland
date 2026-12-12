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

    @Test fun nestedShortcutsAndVariablesUseAnIsolatedTrace() = runBlocking {
        val original = mutableMapOf("count" to "1")
        val nested = TaskShortcut(name = "inner", actions = listOf(TaskAction.SetVolume(25),
            TaskAction.StopShortcut, TaskAction.LockDevice))
        val actions = listOf(TaskAction.AddToVariable("count", "1", VariableScope.GLOBAL),
            TaskAction.RepeatStart("{count}"), TaskAction.RunShortcut(shortcutId = nested.id),
            TaskAction.RepeatEnd(), TaskAction.SetBrightness(30))
        val result = TaskExecutor.simulate(actions, listOf(nested), original)
        assertFalse(result.truncated)
        assertEquals(listOf(actions[0], actions[2], nested.actions[0], TaskAction.StopShortcut,
            actions[2], nested.actions[0], TaskAction.StopShortcut, actions.last()), result.actions)
        assertEquals(mapOf("count" to "1"), original)
    }

    @Test fun simulationBoundsLargeLoopsAndSkipsRealWaits() = runBlocking {
        val wait = TaskAction.WaitBlock("300")
        val result = TaskExecutor.simulate(listOf(TaskAction.RepeatStart("1000"), wait, TaskAction.RepeatEnd()),
            emptyList(), emptyMap())
        assertTrue(result.truncated)
        assertEquals(List(100) { wait }, result.actions)
    }

    @Test fun nonNumericRepeatCountFromAVariableSkipsOnlyThatLoop() = runBlocking {
        val actions = listOf(TaskAction.RepeatStart("{count}"), TaskAction.LockDevice,
            TaskAction.RepeatEnd(), TaskAction.SetVolume(12))
        val result = TaskExecutor.simulate(actions, emptyList(), mapOf("count" to "NaN"))
        assertEquals(listOf(TaskAction.SetVolume(12)), result.actions)
    }

    @Test fun legacyReferencesWithoutIdsCanStillRunByName() = runBlocking {
        val old = TaskAction.RunShortcut(shortcutName = "Legacy")
        val nested = TaskShortcut(name = "Legacy", actions = listOf(TaskAction.SetVolume(35)))
        val result = TaskExecutor.simulate(listOf(old), listOf(nested), emptyMap())
        assertEquals(listOf(old, TaskAction.SetVolume(35)), result.actions)
    }

    @Test fun missingNestedShortcutDoesNotRunAnotherShortcutWithTheSameName() = runBlocking {
        val old = TaskAction.RunShortcut(shortcutId = "deleted", shortcutName = "Shared name")
        val unrelated = TaskShortcut(id = "new", name = "Shared name", actions = listOf(TaskAction.LockDevice))
        val result = TaskExecutor.simulate(listOf(old), listOf(unrelated), emptyMap())
        assertEquals(listOf(old), result.actions)
    }
}
