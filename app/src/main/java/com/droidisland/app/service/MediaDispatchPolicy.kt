package com.droidisland.app.service

import java.util.concurrent.CancellationException

internal enum class MediaCommand { PLAY, PAUSE, PLAY_PAUSE, NEXT }

internal enum class MediaDispatchResult { REQUESTED, UNAVAILABLE, NO_PLAYING_SESSION }

/** An existing selected-session callback owns the decision; rejection never falls through to another target. */
internal fun dispatchPreferredMedia(
    selected: (() -> Boolean)?,
    platform: () -> Boolean,
): MediaDispatchResult =
    mediaRequest {
        if ((selected ?: platform).invoke()) MediaDispatchResult.REQUESTED else MediaDispatchResult.UNAVAILABLE
    }

/** Sleep intentionally acts on the first currently playing session, not the selected island card. */
internal fun <T> pauseFirstPlayingMedia(
    authorized: () -> Boolean,
    sessions: () -> List<T>?,
    isPlaying: (T) -> Boolean,
    pause: (T) -> Unit,
): MediaDispatchResult =
    mediaRequest {
        if (!authorized()) return@mediaRequest MediaDispatchResult.UNAVAILABLE
        val available = sessions() ?: return@mediaRequest MediaDispatchResult.UNAVAILABLE
        val playing = available.firstOrNull(isPlaying) ?: return@mediaRequest MediaDispatchResult.NO_PLAYING_SESSION
        if (!authorized()) return@mediaRequest MediaDispatchResult.UNAVAILABLE
        pause(playing)
        MediaDispatchResult.REQUESTED
    }

private fun mediaRequest(attempt: () -> MediaDispatchResult): MediaDispatchResult =
    try {
        attempt()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        MediaDispatchResult.UNAVAILABLE
    }

/** A retained selected controller never authorizes itself after the platform grant is revoked. */
internal fun selectedMediaActionAllowed(ownerAllowed: Boolean, currentGrant: () -> Boolean): Boolean {
    if (!ownerAllowed) return false
    return try {
        currentGrant()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        false
    }
}
