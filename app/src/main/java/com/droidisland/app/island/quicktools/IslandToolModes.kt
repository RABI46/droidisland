package com.droidisland.app.island.quicktools

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class IslandToolModeState(
    val pauseDeadlineElapsed: Long = 0L,
    val discreet: Boolean = false,
    val toolsVisible: Boolean = false,
) {
    fun remaining(now: Long = SystemClock.elapsedRealtime()): Long = islandPauseRemaining(now, pauseDeadlineElapsed)

    fun hideIsland(): Boolean = toolsVisible || remaining() > 0L
}

internal object IslandToolModes {
    private const val PAUSE_KEY = "pause_deadline"
    private const val DISCREET_KEY = "discreet"
    @Volatile private var prefs: SharedPreferences? = null
    private val current = MutableStateFlow(IslandToolModeState())
    private val observed = current.asStateFlow()
    val state get() = observed.also { checkNotNull(prefs) { "Island tool modes were not initialized" } }

    private fun storage(): SharedPreferences = checkNotNull(prefs) { "Island tool modes were not initialized" }

    @Synchronized
    fun initialize(context: Context) {
        if (prefs != null) return
        val storage = context.applicationContext.getSharedPreferences("island_tool_modes", Context.MODE_PRIVATE)
        val remaining = islandPauseRemaining(System.currentTimeMillis(), storage.getLong(PAUSE_KEY, 0L))
        current.value =
            current.value.copy(
                pauseDeadlineElapsed = if (remaining > 0L) SystemClock.elapsedRealtime() + remaining else 0L,
                discreet = storage.getBoolean(DISCREET_KEY, false),
            )
        if (remaining == 0L && storage.contains(PAUSE_KEY)) storage.edit().remove(PAUSE_KEY).apply()
        prefs = storage
    }

    @Synchronized
    fun pause(minutes: Int) {
        val deadline = islandPauseDeadline(SystemClock.elapsedRealtime(), minutes) ?: return
        val saved = islandPauseDeadline(System.currentTimeMillis(), minutes) ?: return
        storage().edit().putLong(PAUSE_KEY, saved).apply()
        current.value = current.value.copy(pauseDeadlineElapsed = deadline)
    }

    @Synchronized
    fun resume() {
        storage().edit().remove(PAUSE_KEY).apply()
        current.value = current.value.copy(pauseDeadlineElapsed = 0L)
    }

    @Synchronized
    fun expirePause(expectedDeadline: Long) {
        if (current.value.pauseDeadlineElapsed == expectedDeadline &&
            current.value.remaining() == 0L
        ) {
            resume()
        }
    }

    @Synchronized
    fun setDiscreet(enabled: Boolean) {
        storage().edit().putBoolean(DISCREET_KEY, enabled).apply()
        current.value = current.value.copy(discreet = enabled)
    }

    @Synchronized
    fun setToolsVisible(visible: Boolean) {
        current.value = current.value.copy(toolsVisible = visible)
    }
}
