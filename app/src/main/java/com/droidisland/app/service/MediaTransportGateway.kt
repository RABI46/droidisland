package com.droidisland.app.service

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.media.AudioManager
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.view.KeyEvent
import com.droidisland.app.island.IslandStateManager

/** Platform requests are not confirmation that the remote player changed state. */
internal object MediaTransportGateway {
    // All selected-session callers use main, where the listener publishes and releases its owner.
    fun request(context: Context, command: MediaCommand): MediaDispatchResult {
        val selected = when (command) {
            MediaCommand.PLAY -> null // Preserve the explicit system-media PLAY action.
            MediaCommand.PAUSE -> IslandStateManager.onPauseMedia
            MediaCommand.PLAY_PAUSE -> IslandStateManager.onPlayPause
            MediaCommand.NEXT -> IslandStateManager.onSkipNext
        }
        val key = when (command) {
            MediaCommand.PLAY -> KeyEvent.KEYCODE_MEDIA_PLAY
            MediaCommand.PAUSE -> KeyEvent.KEYCODE_MEDIA_PAUSE
            MediaCommand.PLAY_PAUSE -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
            MediaCommand.NEXT -> KeyEvent.KEYCODE_MEDIA_NEXT
        }
        return dispatchPreferredMedia(selected) {
            val audio = context.getSystemService(AudioManager::class.java) ?: return@dispatchPreferredMedia false
            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key))
            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key))
            true
        }
    }

    private fun listenerComponent(context: Context) = ComponentName(context, NotificationReceiverService::class.java)

    fun hasListenerMediaAccess(context: Context): Boolean =
        try {
            context.getSystemService(NotificationManager::class.java)
                ?.isNotificationListenerAccessGranted(listenerComponent(context)) == true
        } catch (cancelled: java.util.concurrent.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }

    fun pauseFirstPlaying(context: Context): MediaDispatchResult =
        pauseFirstPlayingMedia(
            authorized = { hasListenerMediaAccess(context) },
            sessions = { context.getSystemService(MediaSessionManager::class.java)?.getActiveSessions(listenerComponent(context)) },
            isPlaying = { it.playbackState?.state == PlaybackState.STATE_PLAYING },
            pause = { it.transportControls.pause() },
        )
}
