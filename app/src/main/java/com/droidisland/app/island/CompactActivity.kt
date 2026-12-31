package com.droidisland.app.island

import com.droidisland.app.island.clock.ClockTarget
import com.droidisland.app.island.clock.LocalCountdown
import android.graphics.Bitmap
import com.droidisland.app.model.ActiveTimerState
import com.droidisland.app.model.IslandPriority
import com.droidisland.app.model.NotificationInfo

/** Only the currently selected compact activity's display data crosses the rendering boundary. */
internal sealed class CompactActivity(val priority: IslandPriority) {
    data class Call(val durationSeconds: Long) : CompactActivity(IslandPriority.CALL)

    data class Recording(val durationSeconds: Long) : CompactActivity(IslandPriority.SCREEN_RECORDING)

    data class ExternalTimer(val timer: ActiveTimerState) : CompactActivity(IslandPriority.TIMER)

    data object LocalCountdown : CompactActivity(IslandPriority.TIMER)

    data object Stopwatch : CompactActivity(IslandPriority.TIMER)

    data class Notification(
        val title: String?,
        val iconBitmap: Bitmap?,
    ) : CompactActivity(IslandPriority.POP_NOTIFICATION)

    data class Progress(
        val fraction: Float,
        val isIndeterminate: Boolean,
        val iconBitmap: Bitmap?,
    ) : CompactActivity(IslandPriority.PROGRESS)

    data class Media(
        val displayArt: Bitmap?,
        val isPlaying: Boolean,
        val spinningAlbumArt: Boolean,
    ) : CompactActivity(IslandPriority.MEDIA)

    data object Flashlight : CompactActivity(IslandPriority.FLASHLIGHT)

    data class Charging(val wattage: Double?) : CompactActivity(IslandPriority.CHARGING)

    data class Fps(val fps: Int, val isSmooth: Boolean) : CompactActivity(IslandPriority.FPS)

    data class Ram(val usedPercent: Int) : CompactActivity(IslandPriority.RAM)

    data class Weather(val condition: String, val temperatureC: Int?) : CompactActivity(IslandPriority.WEATHER)

    data class NetworkSpeed(val isWifi: Boolean, val downloadSpeedFormatted: String) : CompactActivity(IslandPriority.NETWORK_SPEED)

    data class Alarm(val label: String) : CompactActivity(IslandPriority.ALARM)

    data object Idle : CompactActivity(IslandPriority.IDLE)
}

/** The visual swap only changes the selected compact priorities, never the existing gesture targets. */
internal fun compactActivityPriorities(
    primary: IslandPriority,
    secondary: IslandPriority?,
    dual: Boolean,
    swapped: Boolean,
): Pair<IslandPriority, IslandPriority?> =
    if (dual && swapped && secondary != null) {
        secondary to primary
    } else {
        primary to secondary
    }

/** A progress entry must never silently receive an ordinary notification, or vice versa. */
internal fun compactNotificationActivity(
    priority: IslandPriority,
    notification: NotificationInfo?,
    progress: NotificationInfo?,
): CompactActivity =
    when (priority) {
        IslandPriority.POP_NOTIFICATION -> CompactActivity.Notification(notification?.title, notification?.iconBitmap)
        IslandPriority.PROGRESS -> CompactActivity.Progress(progress?.progressFraction ?: 0f, progress?.isIndeterminate == true, progress?.iconBitmap)
        else -> error("Not a compact notification priority: $priority")
    }

internal fun compactTimerActivity(
    selectedClock: ClockTarget?,
    externalTimer: ActiveTimerState,
): CompactActivity =
    when (selectedClock) {
        ClockTarget.LOCAL_TIMER -> CompactActivity.LocalCountdown
        ClockTarget.STOPWATCH -> CompactActivity.Stopwatch
        ClockTarget.EXTERNAL_TIMER, null -> CompactActivity.ExternalTimer(externalTimer)
    }
