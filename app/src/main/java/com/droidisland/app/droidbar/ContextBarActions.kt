package com.droidisland.app.droidbar

import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.Settings
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.WbSunny
import com.droidisland.app.R
import com.droidisland.app.service.AccessibilityCommand
import com.droidisland.app.service.AccessibilityDispatchResult
import com.droidisland.app.service.accessibilityActions
import com.droidisland.app.service.IslandAccessibilityService
import com.droidisland.app.service.MediaCommand
import com.droidisland.app.service.MediaDispatchResult
import com.droidisland.app.service.MediaTransportGateway

internal val BarTool.label: Int get() =
    when (this) {
        BarTool.TORCH -> R.string.control_flashlight
        BarTool.TIMER -> R.string.contextbar_timer
        BarTool.CALCULATOR -> R.string.contextbar_calculator
        BarTool.BRIGHTNESS -> R.string.contextbar_brightness
        BarTool.VOLUME -> R.string.contextbar_volume
        BarTool.PLAY_PAUSE -> R.string.cd_play_pause
        BarTool.NEXT_TRACK -> R.string.cd_next_track
        BarTool.SCREENSHOT -> R.string.control_screenshot
        BarTool.DOWNLOADS -> R.string.contextbar_downloads
        BarTool.NOTE -> R.string.contextbar_note
        BarTool.FAVORITE_ROUTE -> R.string.contextbar_favorite_route
    }

internal val BarTool.icon get() =
    when (this) {
        BarTool.TORCH -> Icons.Default.FlashlightOn
        BarTool.TIMER -> Icons.Default.Timer
        BarTool.CALCULATOR -> Icons.Default.Calculate
        BarTool.BRIGHTNESS -> Icons.Default.WbSunny
        BarTool.VOLUME -> Icons.Default.VolumeUp
        BarTool.PLAY_PAUSE -> Icons.Default.PlayArrow
        BarTool.NEXT_TRACK -> Icons.Default.SkipNext
        BarTool.SCREENSHOT -> Icons.Default.Screenshot
        BarTool.DOWNLOADS -> Icons.Default.Download
        BarTool.NOTE -> Icons.Default.NoteAdd
        BarTool.FAVORITE_ROUTE -> Icons.Default.Directions
    }

internal val BarGroup.label: Int get() =
    when (this) {
        BarGroup.MAPS -> R.string.contextbar_maps
        BarGroup.AUDIO -> R.string.contextbar_audio
        BarGroup.HANDS_ON -> R.string.contextbar_hands_on
        BarGroup.DOCUMENTS -> R.string.contextbar_documents
        BarGroup.CUSTOM -> R.string.contextbar_custom
        BarGroup.HIDDEN -> R.string.contextbar_hidden
    }

internal fun runContextBarTool(
    context: Context,
    tool: BarTool,
) {
    fun open(intent: Intent) {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun media(command: MediaCommand) {
        check(MediaTransportGateway.request(context, command) == MediaDispatchResult.REQUESTED)
    }

    try {
        when (tool) {
            BarTool.TORCH -> {
                toggleFlashlight(context)
            }

            BarTool.TIMER -> {
                open(Intent(AlarmClock.ACTION_SHOW_TIMERS))
            }

            BarTool.CALCULATOR -> {
                open(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR))
            }

            BarTool.BRIGHTNESS -> {
                open(Intent(Settings.ACTION_DISPLAY_SETTINGS))
            }

            BarTool.VOLUME -> {
                checkNotNull(context.getSystemService(AudioManager::class.java))
                    .adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI)
            }

            BarTool.PLAY_PAUSE -> {
                media(MediaCommand.PLAY_PAUSE)
            }

            BarTool.NEXT_TRACK -> {
                media(MediaCommand.NEXT)
            }

            BarTool.SCREENSHOT -> {
                check(
                    accessibilityActions.request(AccessibilityCommand.SCREENSHOT) == AccessibilityDispatchResult.REQUESTED,
                )
            }

            BarTool.DOWNLOADS -> {
                open(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS))
            }

            BarTool.NOTE -> {
                open(Intent("android.intent.action.CREATE_NOTE"))
            }

            BarTool.FAVORITE_ROUTE -> {
                val address =
                    ContextBarStore
                        .get(context)
                        .rules.value.favoriteAddress
                val foreground = IslandAccessibilityService.foregroundPackage.value
                val targets = favoriteRouteTargets(address, foreground)
                val launched =
                    targets.any { target ->
                        try {
                            open(Intent(Intent.ACTION_VIEW, Uri.parse(target.uri)).setPackage(target.packageName))
                            true
                        } catch (_: ActivityNotFoundException) {
                            false
                        } catch (_: SecurityException) {
                            false
                        }
                    }
                check(launched)
            }
        }
    } catch (cancelled: java.util.concurrent.CancellationException) {
        throw cancelled
    } catch (_: RuntimeException) {
        Toast.makeText(context, R.string.contextbar_tool_unavailable, Toast.LENGTH_SHORT).show()
    }
}
