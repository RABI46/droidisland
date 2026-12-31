package com.droidisland.app.island.quicktools

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext

private const val QUICK_TOOL_LAYOUT_PREFS = "quick_tool_layout"

internal object QuickToolLayoutStore {
    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(QUICK_TOOL_LAYOUT_PREFS, Context.MODE_PRIVATE)

    fun read(context: Context): QuickToolLayout =
        prefs(context).let {
            QuickToolLayoutCodec.decode(
                order = it.getString("order", "").orEmpty(),
                hidden = it.getStringSet("hidden", emptySet()).orEmpty(),
            )
        }

    fun write(
        context: Context,
        layout: QuickToolLayout,
    ) {
        prefs(context)
            .edit()
            .putString("order", QuickToolLayoutCodec.encodeOrder(layout))
            .putStringSet("hidden", QuickToolLayoutCodec.encodeHidden(layout))
            .apply()
    }

    fun preferences(context: Context): SharedPreferences = prefs(context)
}

@Composable
internal fun rememberQuickToolLayout(): QuickToolLayout {
    val context = LocalContext.current.applicationContext
    val preferences = remember(context) { QuickToolLayoutStore.preferences(context) }
    var layout by remember(preferences) { mutableStateOf(QuickToolLayoutStore.read(context)) }
    DisposableEffect(preferences) {
        val listener =
            SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
                layout = QuickToolLayoutStore.read(context)
            }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        layout = QuickToolLayoutStore.read(context)
        onDispose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return layout
}
