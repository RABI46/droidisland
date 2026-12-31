package com.droidisland.app.island.quicktools

import com.droidisland.app.R

internal enum class QuickTool(
    val title: Int,
) {
    PAUSE(R.string.quick_tools_pause),
    CHARGE(R.string.quick_tools_charge),
    PARKING(R.string.quick_tools_parking),
    SLEEP(R.string.quick_tools_sleep),
    DISCREET(R.string.quick_tools_discreet),
    TICKET(R.string.quick_tools_ticket),
    CALCULATOR(R.string.quick_tools_calculator),
    CHECKLIST(R.string.quick_tools_checklist),
    POMODORO(R.string.pomodoro_title),
    SCANNER(R.string.quick_tools_scanner_title),
    LIBRARY(R.string.quick_tools_library_title),
    DRAWING(R.string.quick_tools_drawing_title),
    DATE_COUNTDOWN(R.string.quick_tools_date_countdown_title),
    DEVICE_CONTROLS(R.string.quick_tools_device_controls_title);

    companion object {
        private val byName = entries.associateBy { it.name }

        fun fromStoredName(name: String?): QuickTool? = byName[name]
    }
}
