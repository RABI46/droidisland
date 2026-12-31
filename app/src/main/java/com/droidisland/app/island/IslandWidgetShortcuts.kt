package com.droidisland.app.island

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.Settings
import com.droidisland.app.R

internal fun openIslandBattery(context: Context): Boolean =
    startIslandShortcut(context, Intent(Intent.ACTION_POWER_USAGE_SUMMARY)) ||
        startIslandShortcut(context, Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))

internal fun openIslandWeather(context: Context): Boolean =
    startIslandShortcut(context, Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_WEATHER)) ||
        launchAppOrIntent(context, "com.sec.android.daemonapp") ||
        startIslandShortcut(context, Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=meteo")))

internal fun openIslandAlarms(
    context: Context,
    showIntent: PendingIntent?,
): Boolean {
    val clockPackages = listOfNotNull(showIntent?.creatorPackage).plus(builtInClockPackages).distinct()
    return clockPackages.any { pkg ->
        startIslandShortcut(context, Intent(AlarmClock.ACTION_SHOW_ALARMS).setPackage(pkg))
    } || startIslandShortcut(context, Intent(AlarmClock.ACTION_SHOW_ALARMS)) ||
        (showIntent != null && launchAppOrIntent(context, null, showIntent)) ||
        clockPackages.any { pkg -> launchAppOrIntent(context, pkg) }
}

private fun startIslandShortcut(
    context: Context,
    intent: Intent,
): Boolean = runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess

internal inline fun openWidgetShortcut(
    context: android.content.Context,
    onCollapse: () -> Unit,
    open: () -> Boolean,
) {
    if (open()) {
        onCollapse()
    } else {
        android.widget.Toast
            .makeText(
                context,
                R.string.island_shortcut_unavailable,
                android.widget.Toast.LENGTH_SHORT,
            ).show()
    }
}
