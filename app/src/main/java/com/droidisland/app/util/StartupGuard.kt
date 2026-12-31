package com.droidisland.app.util

import android.content.Context

/**
 * Counts overlay service start attempts. A service that crashes before reaching a
 * stable window would otherwise be restarted forever (START_STICKY + boot + activity
 * onResume), which can make the device hard to use because it draws over everything.
 *
 * After [MAX_ATTEMPTS] starts that never reached a healthy state, the service refuses
 * to start until the ten-minute failure window expires or the user explicitly resets it ([reset]).
 */
object StartupGuard {
    private const val PREFS = "island_startup_guard"
    private const val KEY_ATTEMPTS = "failed_attempts"
    private const val KEY_LAST_START = "last_start_ms"
    private const val MAX_ATTEMPTS = 3
    private const val WINDOW_MS = 10 * 60 * 1000L

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun shouldStart(context: Context): Boolean {
        val p = prefs(context)
        val attempts = p.getInt(KEY_ATTEMPTS, 0)
        if (attempts <= 0) return true
        val last = p.getLong(KEY_LAST_START, 0L)
        if (System.currentTimeMillis() - last > WINDOW_MS) return true
        return attempts < MAX_ATTEMPTS
    }

    fun registerStart(context: Context) {
        val p = prefs(context)
        val now = System.currentTimeMillis()
        val last = p.getLong(KEY_LAST_START, 0L)
        val attempts = if (now - last > WINDOW_MS) 0 else p.getInt(KEY_ATTEMPTS, 0)
        p
            .edit()
            .putInt(KEY_ATTEMPTS, attempts + 1)
            .putLong(KEY_LAST_START, now)
            .apply()
    }

    /** Called once the overlay window is attached, i.e. the service is usable. */
    fun markHealthy(context: Context) {
        prefs(context).edit().putInt(KEY_ATTEMPTS, 0).apply()
    }

    fun reset(context: Context) {
        prefs(context).edit().clear().apply()
    }
}
