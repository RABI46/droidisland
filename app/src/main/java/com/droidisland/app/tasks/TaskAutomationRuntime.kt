package com.droidisland.app.tasks

import java.util.Calendar
import java.util.concurrent.ConcurrentHashMap

/** Service-lifetime automation dispatch; reads live shortcuts at each event or schedule tick. */
internal class TaskAutomationRuntime(
    private val shortcuts: () -> List<TaskShortcut>,
    private val execute: (TaskShortcut) -> Unit,
    private val calendar: () -> Calendar = { Calendar.getInstance() },
) {
    private val firedScheduleTriggerKeys = ConcurrentHashMap<String, String>()

    fun onDeviceEvent(eventType: DeviceEventType) {
        val shortcuts = shortcuts()
        for (shortcut in shortcuts) {
            if (!shortcut.automationEnabled || shortcut.triggers.isEmpty()) continue
            val matched =
                shortcut.triggers.any { trigger ->
                    trigger is TaskTrigger.DeviceEvent && trigger.eventType == eventType
                }
            if (matched) {
                execute(shortcut)
            }
        }
    }

    fun onBatteryTransition(
        previousPct: Int?,
        currentPct: Int,
    ) {
        if (previousPct == currentPct) return
        val shortcuts = shortcuts()
        for (shortcut in shortcuts) {
            if (!shortcut.automationEnabled || shortcut.triggers.isEmpty()) continue
            val matched =
                shortcut.triggers.any { trigger ->
                    if (trigger !is TaskTrigger.DeviceEvent) return@any false
                    trigger.matchesBatteryTransition(previousPct, currentPct)
                }
            if (matched) {
                execute(shortcut)
            }
        }
    }

    fun checkSchedules() {
        val shortcuts = shortcuts()
        if (shortcuts.isEmpty()) return

        val cal = calendar()
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1 // 1..12
        val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        // Convert Calendar.DAY_OF_WEEK (Sun=1..Sat=7) to ISO day of week (Mon=1..Sun=7)
        val calDow = cal.get(Calendar.DAY_OF_WEEK)
        val isoDayOfWeek = if (calDow == Calendar.SUNDAY) 7 else calDow - 1

        val currentMinuteStamp = "$year-$month-$dayOfMonth-$hour:$minute"

        for (shortcut in shortcuts) {
            if (!shortcut.automationEnabled || shortcut.triggers.isEmpty()) continue
            for (trigger in shortcut.triggers) {
                val shouldFire =
                    when (trigger) {
                        is TaskTrigger.TimeSchedule -> {
                            val days = if (trigger.daysOfWeek.isEmpty()) setOf(1, 2, 3, 4, 5, 6, 7) else trigger.daysOfWeek
                            trigger.hour == hour && trigger.minute == minute && isoDayOfWeek in days
                        }

                        is TaskTrigger.SpecificDate -> {
                            trigger.year == year &&
                                trigger.month == month &&
                                trigger.dayOfMonth == dayOfMonth &&
                                trigger.hour == hour &&
                                trigger.minute == minute
                        }

                        else -> {
                            false
                        }
                    }
                if (shouldFire) {
                    val triggerKey = "${shortcut.id}::${trigger.id}"
                    val lastStamp = firedScheduleTriggerKeys[triggerKey]
                    if (lastStamp != currentMinuteStamp) {
                        firedScheduleTriggerKeys[triggerKey] = currentMinuteStamp
                        execute(shortcut)
                    }
                }
            }
        }
    }
}
