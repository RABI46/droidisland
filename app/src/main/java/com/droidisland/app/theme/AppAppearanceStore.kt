package com.droidisland.app.theme

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.droidisland.app.theme.AppAppearancePolicy.Accent
import com.droidisland.app.theme.AppAppearancePolicy.Mode

/** Preferences are local to this APK; the overlay appearance remains independent. */
internal data class AppAppearancePreference(
    val mode: Mode = Mode.HARMONY,
    val accent: Accent = Accent.LAGOON,
)

internal object AppAppearanceStore {
    private const val PREFERENCES = "app_appearance_v1"
    private const val MODE = "appearance_mode"
    private const val ACCENT = "appearance_accent"

    internal fun preferences(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    internal fun read(prefs: SharedPreferences, defaultMode: Mode = Mode.HARMONY): AppAppearancePreference =
        AppAppearancePreference(
            mode = AppAppearancePolicy.decodeMode(runCatching { prefs.getString(MODE, defaultMode.name) }.getOrNull()),
            accent = AppAppearancePolicy.decodeAccent(runCatching { prefs.getString(ACCENT, null) }.getOrNull()),
        )

    fun setMode(
        context: Context,
        mode: Mode,
    ) {
        preferences(context).edit().putString(MODE, mode.name).apply()
    }

    fun setAccent(
        context: Context,
        accent: Accent,
    ) {
        preferences(context).edit().putString(ACCENT, accent.name).apply()
    }
}

/** Each Compose host receives preference change callbacks, including quick tools. */
@Composable
internal fun rememberAppAppearance(): AppAppearancePreference {
    val context = LocalContext.current.applicationContext
    val prefs = remember(context) { AppAppearanceStore.preferences(context) }
    val defaultMode = Mode.HARMONY
    val appearance = remember(prefs, defaultMode) { mutableStateOf(AppAppearanceStore.read(prefs, defaultMode)) }
    DisposableEffect(prefs) {
        val listener =
            SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
                appearance.value = AppAppearanceStore.read(prefs, defaultMode)
            }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        // Catch a change made between the initial composition and registration.
        appearance.value = AppAppearanceStore.read(prefs, defaultMode)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val value by appearance
    return value
}
