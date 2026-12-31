package com.droidisland.app.ui.main

enum class MainScreenPage {
    TOOLS_ROOT,
    DROIDBUBBLE,
    DIMENSIONS,
    APPEARANCE,
    GENERAL,
    MEDIA_PLAYER,
    DROIDBAR,
    DROIDBAR_APPS,
    TASKS,
    DISPLAY_SETTINGS,
    SOUND_AND_VIBRATIONS,
    BATTERY_AND_POWER_SAVING,
    NOTIFICATIONS,
    FOCUS_PRIVACY_GESTURES,
}

internal fun initialMainNavigation(): ArrayList<MainScreenPage> = arrayListOf(MainScreenPage.TOOLS_ROOT)

internal fun List<MainScreenPage>.pushPage(
    expectedFrom: MainScreenPage,
    page: MainScreenPage,
): ArrayList<MainScreenPage> = if (lastOrNull() != expectedFrom || expectedFrom == page) ArrayList(this) else ArrayList(this + page)

internal fun List<MainScreenPage>.popPage(expected: MainScreenPage): ArrayList<MainScreenPage> =
    if (size > 1 && lastOrNull() == expected) ArrayList(dropLast(1)) else ArrayList(this)
