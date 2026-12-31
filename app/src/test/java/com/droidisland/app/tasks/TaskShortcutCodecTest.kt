package com.droidisland.app.tasks

import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test

class TaskShortcutCodecTest {
    @Test
    fun validShortcutRoundTrips() {
        val shortcut =
            TaskShortcut(
                id = "valid",
                name = "Test",
                actions = listOf(TaskAction.Wifi(ToggleActionType.TOGGLE), TaskAction.MediaControls(MediaActionType.PLAY)),
            )
        assertEquals(shortcut, TaskShortcutCodec.decode(TaskShortcutCodec.encode(listOf(shortcut))).single())
    }

    @Test
    fun unsupportedOperationNeverBecomesToggleAndPreservesRecord() {
        val raw = """[{"id":"invalid","name":"Unsafe","actions":[{"type":"wifi","op":"FUTURE_VALUE"}]}, {"id":"valid","name":"Safe","actions":[{"type":"go_home"}]}]"""
        val (invalid, valid) = TaskShortcutCodec.decode(raw)
        assertFalse(invalid.automationEnabled)
        assertFalse(invalid.showInDroidbar)
        assertTrue(invalid.actions.isEmpty())
        assertNotNull(invalid.invalidSourceJson)
        assertEquals(listOf(TaskAction.GoHome), valid.actions)
        val encoded = JSONArray(TaskShortcutCodec.encode(listOf(invalid, valid)))
        assertEquals(JSONArray(raw).getJSONObject(0).toString(), encoded.getJSONObject(0).toString())
    }

    @Test
    fun unknownEventAndPartlyValidActionsAreQuarantined() {
        val raw = """[{"id":"bad_event","name":"Unknown","triggers":[{"type":"device_event","eventType":"FUTURE"}],"actions":[{"type":"go_home"}]}, {"id":"bad_action","name":"Unknown","actions":[{"type":"go_home"},{"type":"future_action"}]}]"""
        val invalid = TaskShortcutCodec.decode(raw)
        assertEquals(2, invalid.size)
        assertTrue(invalid.all { it.triggers.isEmpty() && it.actions.isEmpty() && !it.automationEnabled })
    }

    @Test
    fun malformedDocumentIsReadOnlyInsteadOfEmptyEditableList() {
        for (raw in listOf("{broken", """[{"id":"ok","actions":[]}, 5]""")) {
            val result = TaskShortcutCodec.read(raw)
            assertTrue(result.readOnly)
            assertTrue(result.shortcuts.isEmpty())
        }
    }

    @Test
    fun invalidTimeBooleanAndNumericValuesCannotExecute() {
        val raw = """[
            {"id":"a","automationEnabled":"not-a-bool","actions":[{"type":"go_home"}]},
            {"id":"b","triggers":[{"type":"time_schedule","hour":"bad"}],"actions":[{"type":"go_home"}]},
            {"id":"c","triggers":[{"type":"time_schedule","daysOfWeek":"7"}]},
            {"id":"d","actions":[{"type":"brightness","level":201}]},
            {"id":"e","triggers":[{"type":"specific_date","year":2026,"month":2,"dayOfMonth":30}]}
        ]"""
        assertTrue(TaskShortcutCodec.decode(raw).all { it.invalidSourceJson != null && !it.automationEnabled })
    }

    @Test
    fun duplicateIdsAreAllQuarantinedAndKeepDistinctUiKeys() {
        val raw = """[{"id":"same","actions":[{"type":"go_home"}]},{"id":"same","actions":[]}]"""
        val records = TaskShortcutCodec.decode(raw)
        assertEquals(2, records.map { it.id }.distinct().size)
        assertTrue(records.all { it.invalidSourceJson != null && it.actions.isEmpty() })
        assertEquals(JSONArray(raw).toString(), JSONArray(TaskShortcutCodec.encode(records)).toString())
    }
}
