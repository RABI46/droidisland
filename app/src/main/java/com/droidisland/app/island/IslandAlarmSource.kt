package com.droidisland.app.island

internal val builtInClockPackages =
    listOf(
        "com.sec.android.app.clockpackage",
        "com.google.android.deskclock",
        "com.android.deskclock",
    )

// AlarmManager reports the earliest alarm-clock entry across all apps, including automation.
internal fun isClockAlarmSource(
    creatorPackage: String?,
    hasAlarmScreen: Boolean,
): Boolean = !creatorPackage.isNullOrBlank() && (creatorPackage in builtInClockPackages || hasAlarmScreen)
