package com.droidisland.app.tasks

import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Test

class TaskAutomationRuntimeTest {
    private val emitted = mutableListOf<String>()
    private var shortcuts = listOf<TaskShortcut>()
    private var localTime = calendar(2026, 12, 27, 8, 0)
    private val runtime = TaskAutomationRuntime(
        shortcuts = { shortcuts },
        execute = { emitted.add(it.id) },
        calendar = { localTime },
    )

    @Test
    fun scheduleUsesIsoSundayAndEmptyDaySetEveryDay() {
        shortcuts = listOf(
            shortcut("sunday", TaskTrigger.TimeSchedule(hour = 8, minute = 0, daysOfWeek = setOf(7))),
            shortcut("monday", TaskTrigger.TimeSchedule(hour = 8, minute = 0, daysOfWeek = setOf(1))),
            shortcut("everyday", TaskTrigger.TimeSchedule(hour = 8, minute = 0, daysOfWeek = emptySet())),
            shortcut("disabled", TaskTrigger.TimeSchedule(hour = 8, minute = 0), enabled = false),
        )
        runtime.checkSchedules()
        runtime.checkSchedules()
        assertEquals(listOf("sunday", "everyday"), emitted)
        localTime = calendar(2026, 12, 28, 8, 0)
        runtime.checkSchedules()
        assertEquals(listOf("sunday", "everyday", "monday", "everyday"), emitted)
    }

    @Test
    fun dateRequiresLocalYearMonthDayHourAndMinuteAndDeduplicatesPerTrigger() {
        val date = TaskTrigger.SpecificDate(id = "same", year = 2026, month = 12, dayOfMonth = 27, hour = 8, minute = 0)
        shortcuts = listOf(
            shortcut("one", date, TaskTrigger.TimeSchedule(id = "weekly", hour = 8, minute = 0)),
            shortcut("two", date),
            shortcut("wrongYear", date.copy(year = 2025)),
            shortcut("wrongMonth", date.copy(month = 11)),
            shortcut("wrongDay", date.copy(dayOfMonth = 28)),
            shortcut("wrongHour", date.copy(hour = 9)),
            shortcut("wrongMinute", date.copy(minute = 1)),
        )
        runtime.checkSchedules()
        localTime.add(Calendar.SECOND, 20)
        runtime.checkSchedules()
        assertEquals(listOf("one", "one", "two"), emitted)
        localTime.add(Calendar.MINUTE, 1)
        runtime.checkSchedules()
        assertEquals(listOf("one", "one", "two", "wrongMinute"), emitted)
    }

    @Test
    fun eachScheduleReadUsesCurrentTimeZoneAndRepositorySnapshot() {
        val schedule = TaskTrigger.TimeSchedule(hour = 8, minute = 0)
        localTime = calendar(2026, 12, 27, 8, 0)
        runtime.checkSchedules()
        shortcuts = listOf(shortcut("new", schedule))
        localTime.timeZone = TimeZone.getTimeZone("UTC")
        runtime.checkSchedules()
        assertEquals(emptyList<String>(), emitted)
        localTime.timeZone = TimeZone.getTimeZone("Europe/Paris")
        runtime.checkSchedules()
        assertEquals(listOf("new"), emitted)
    }

    @Test
    fun eventDispatchRunsOncePerShortcutAndSkipsDisabled() {
        val event = TaskTrigger.DeviceEvent(eventType = DeviceEventType.WIFI_CONNECTED)
        shortcuts = listOf(
            shortcut("on", event, event.copy(id = "other")),
            shortcut("off", event, enabled = false),
            shortcut("other", event.copy(eventType = DeviceEventType.WIFI_DISCONNECTED)),
        )
        runtime.onDeviceEvent(DeviceEventType.WIFI_CONNECTED)
        runtime.onDeviceEvent(DeviceEventType.WIFI_CONNECTED)
        assertEquals(listOf("on", "on"), emitted)
    }

    @Test
    fun batteryDispatchRespectsTransitionsAndDeduplicatesMultipleMatches() {
        val below = TaskTrigger.DeviceEvent(eventType = DeviceEventType.BATTERY_BELOW_LEVEL, batteryThreshold = 20)
        val above = below.copy(eventType = DeviceEventType.BATTERY_ABOVE_LEVEL, batteryThreshold = 80)
        val equal = below.copy(eventType = DeviceEventType.BATTERY_AT_LEVEL)
        shortcuts = listOf(
            shortcut("low", below, equal),
            shortcut("high", above),
            shortcut("disabled", below, enabled = false),
            shortcut("unrelated", below.copy(eventType = DeviceEventType.WIFI_CONNECTED)),
        )
        runtime.onBatteryTransition(21, 20)
        runtime.onBatteryTransition(20, 20)
        runtime.onBatteryTransition(20, 19)
        runtime.onBatteryTransition(79, 80)
        runtime.onBatteryTransition(80, 81)
        runtime.onBatteryTransition(null, 19)
        assertEquals(listOf("low", "high", "low"), emitted)
    }

    private fun shortcut(id: String, vararg triggers: TaskTrigger, enabled: Boolean = true) =
        TaskShortcut(id = id, name = id, automationEnabled = enabled, triggers = triggers.toList())

    private fun calendar(year: Int, month: Int, day: Int, hour: Int, minute: Int): Calendar =
        Calendar.getInstance(TimeZone.getTimeZone("Europe/Paris")).apply {
            clear()

            set(year, month - 1, day, hour, minute)
            timeInMillis
        }
}
