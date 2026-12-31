package com.droidisland.app.island

import java.util.Locale

internal fun formatClock(ms: Long): String {
    val totalSeconds = ms.coerceAtLeast(0L) / 1000L
    val hours = totalSeconds / 3600L
    val minutes = totalSeconds / 60L % 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
    }
}

/** Media metadata has a distinct empty-duration label; actual durations share the clock format. */
internal fun formatDuration(millis: Long): String = if (millis <= 0L) "0:00" else formatClock(millis)
