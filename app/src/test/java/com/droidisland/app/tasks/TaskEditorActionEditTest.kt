package com.droidisland.app.tasks

import org.junit.Assert.*
import org.junit.Test

class TaskEditorActionEditTest {
    @Test
    fun replacementCopiesListAndPreservesOtherRows() {
        val first = TaskAction.SetVariable(name = "count", value = "0")
        val second = TaskAction.SetVolume(40)
        val original = listOf(first, second, TaskAction.StopShortcut)
        val replacement = second.copy(level = 77)

        val edited = original.replaceActionAt(1, replacement)

        assertNotSame(original, edited)
        assertSame(first, edited[0])
        assertSame(replacement, edited[1])
        assertSame(TaskAction.StopShortcut, edited[2])
        assertSame(second, original[1])
    }

    @Test
    fun invalidIndexLeavesOriginalListUntouched() {
        val original = listOf(TaskAction.WaitBlock())
        assertSame(original, original.replaceActionAt(-1, TaskAction.GoHome))
        assertSame(original, original.replaceActionAt(original.size, TaskAction.GoHome))
        assertSame(original, original.replaceActionAt(Int.MAX_VALUE, TaskAction.GoHome))

        val empty = emptyList<TaskAction>()
        assertSame(empty, empty.replaceActionAt(0, TaskAction.GoHome))
    }

    @Test
    fun editsOnlyRequestedRowEvenWhenActionsHaveEqualValues() {
        val action = TaskAction.SetBrightness(30)
        val original = listOf(action, action)
        val edited = original.replaceActionAt(1, action.copy(level = 70))
        assertEquals(listOf(TaskAction.SetBrightness(30), TaskAction.SetBrightness(70)), edited)
        assertEquals(listOf(action, action), original)
    }

    @Test
    fun savedShortcutPreservesSelectedTargetAndRepeatBoundaries() {
        val repeat = TaskAction.RepeatStart(countExpression = "3", blockId = "repeat-1")
        val run = TaskAction.RunShortcut(shortcutId = "old-id", shortcutName = "Old")
        val end = TaskAction.RepeatEnd(blockId = repeat.blockId)
        val initial = TaskShortcut(
            id = "shortcut-1",
            name = "Edited shortcut",
            showInDroidbar = true,
            actions = listOf(repeat, run, end),
        )
        val target = run.copy(shortcutId = "new-id", shortcutName = "New")
        val updated = initial.copy(actions = initial.actions.replaceActionAt(1, target))

        assertEquals(updated, TaskShortcutCodec.decode(TaskShortcutCodec.encode(listOf(updated))).single())
        assertEquals(listOf(repeat, run, end), initial.actions)
        assertEquals(listOf(repeat, target, end), updated.actions)
        assertEquals(initial.id, updated.id)
        assertTrue(updated.showInDroidbar)
    }
}
