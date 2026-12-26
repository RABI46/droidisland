package com.droidisland.app.island.quicktools

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class IslandToolModeState(
    val pauseDeadlineElapsed: Long = 0L,
    val discreet: Boolean = false,
    val toolsVisible: Boolean = false
) {
    fun remaining(now: Long = SystemClock.elapsedRealtime()): Long = islandPauseRemaining(now, pauseDeadlineElapsed)
    fun hideIsland(): Boolean = toolsVisible || remaining() > 0L
}

internal object IslandToolModes {
    private const val pauseKey = "pause_deadline"
    private const val discreetKey = "discreet"
    private var prefs: SharedPreferences? = null
    private val current = MutableStateFlow(IslandToolModeState())
    val state = current.asStateFlow()

    @Synchronized
    fun initialize(context: Context) {
        if (prefs != null) return
        val storage = context.applicationContext.getSharedPreferences("island_tool_modes", Context.MODE_PRIVATE)
        val remaining = islandPauseRemaining(System.currentTimeMillis(), storage.getLong(pauseKey, 0L))
        prefs = storage
        current.value = current.value.copy(
            pauseDeadlineElapsed = if (remaining > 0L) SystemClock.elapsedRealtime() + remaining else 0L,
            discreet = storage.getBoolean(discreetKey, false)
        )
        if (remaining == 0L && storage.contains(pauseKey)) storage.edit().remove(pauseKey).apply()
    }

    @Synchronized
    fun pause(minutes: Int) {
        val deadline = islandPauseDeadline(SystemClock.elapsedRealtime(), minutes) ?: return
        val saved = islandPauseDeadline(System.currentTimeMillis(), minutes) ?: return
        prefs?.edit()?.putLong(pauseKey, saved)?.apply()
        current.value = current.value.copy(pauseDeadlineElapsed = deadline)
    }

    @Synchronized
    fun resume() {
        prefs?.edit()?.remove(pauseKey)?.apply()
        current.value = current.value.copy(pauseDeadlineElapsed = 0L)
    }

    @Synchronized
    fun expirePause(expectedDeadline: Long) {
        if (current.value.pauseDeadlineElapsed == expectedDeadline &&
            current.value.remaining() == 0L) resume()
    }

    @Synchronized
    fun setDiscreet(enabled: Boolean) {
        prefs?.edit()?.putBoolean(discreetKey, enabled)?.apply()
        current.value = current.value.copy(discreet = enabled)
    }

    @Synchronized
    fun setToolsVisible(visible: Boolean) {
        current.value = current.value.copy(toolsVisible = visible)
    }
}
