package com.droidisland.app.droidbar

import android.accessibilityservice.AccessibilityService
import android.app.DownloadManager
import android.content.Context
import android.content.ActivityNotFoundException
import android.net.Uri
import android.content.Intent
import android.media.AudioManager
import android.provider.AlarmClock
import android.provider.Settings
import android.view.KeyEvent
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.WbSunny
import com.droidisland.app.R
import com.droidisland.app.island.IslandStateManager
import com.droidisland.app.service.IslandAccessibilityService

internal val BarTool.label: Int get() = when (this) {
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

internal val BarTool.icon get() = when (this) {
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

internal val BarGroup.label: Int get() = when (this) {
    BarGroup.MAPS -> R.string.contextbar_maps
    BarGroup.AUDIO -> R.string.contextbar_audio
    BarGroup.HANDS_ON -> R.string.contextbar_hands_on
    BarGroup.DOCUMENTS -> R.string.contextbar_documents
    BarGroup.CUSTOM -> R.string.contextbar_custom
    BarGroup.HIDDEN -> R.string.contextbar_hidden
}

internal fun runContextBarTool(context: Context, tool: BarTool) {
    fun open(intent: Intent) {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
    fun media(callback: (() -> Unit)?, key: Int) {
        if (callback != null) callback()
        else {
            val audio = checkNotNull(context.getSystemService(AudioManager::class.java))
            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key))
            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key))
        }
    }

    try {
        when (tool) {
            BarTool.TORCH -> toggleFlashlight(context)
            BarTool.TIMER -> open(Intent(AlarmClock.ACTION_SHOW_TIMERS))
            BarTool.CALCULATOR -> open(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR))
            BarTool.BRIGHTNESS -> open(Intent(Settings.ACTION_DISPLAY_SETTINGS))
            BarTool.VOLUME -> checkNotNull(context.getSystemService(AudioManager::class.java))
                .adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI)
            BarTool.PLAY_PAUSE -> media(IslandStateManager.onPlayPause, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            BarTool.NEXT_TRACK -> media(IslandStateManager.onSkipNext, KeyEvent.KEYCODE_MEDIA_NEXT)
            BarTool.SCREENSHOT -> check(
                IslandAccessibilityService.instance?.performGlobalAction(
                    AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT,
                ) == true,
            )
            BarTool.DOWNLOADS -> open(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS))
            BarTool.NOTE -> open(Intent("android.intent.action.CREATE_NOTE"))
            BarTool.FAVORITE_ROUTE -> {
                val address = ContextBarStore.get(context).rules.value.favoriteAddress
                val foreground = IslandAccessibilityService.foregroundPackage.value
                val targets = favoriteRouteTargets(address, foreground)
                val launched = targets.any { target ->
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
    } catch (_: RuntimeException) {
        Toast.makeText(context, R.string.contextbar_tool_unavailable, Toast.LENGTH_SHORT).show()
    }
}
