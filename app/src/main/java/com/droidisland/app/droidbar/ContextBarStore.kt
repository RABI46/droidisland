package com.droidisland.app.droidbar

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Explicitly selected rules only. The foreground signal is never stored. */
internal class ContextBarStore private constructor(context: Context) {
    private val prefs = context.getSharedPreferences("droidbar_context_local_v1", Context.MODE_PRIVATE)

    private val _rules = MutableStateFlow(read())
    val rules: StateFlow<ContextBarRules> = _rules.asStateFlow()

    private fun read(): ContextBarRules {
        val groups = BarGroup.entries.filterNot { it == BarGroup.HIDDEN }.mapNotNull { group ->
            prefs.getString("tools_${group.name}", null)?.let { group to decodeTools(it, 3) }
        }.toMap()
        val overrides = prefs.getStringSet("overrides", emptySet()).orEmpty().mapNotNull { entry ->
            val (pkg, kind) = entry.split('=', limit = 2).takeIf { it.size == 2 } ?: return@mapNotNull null
            if (pkg.isBlank()) return@mapNotNull null
            if (kind == "NORMAL") pkg to null
            else BarGroup.entries.find { it.name == kind }?.let { pkg to it }
        }.toMap()
        return ContextBarRules(
            enabled = prefs.getBoolean("enabled", false),
            useSuggestions = prefs.getBoolean("suggestions", true),
            favorites = prefs.getString("favorites", null)?.let { decodeTools(it, 2) }
                ?: ContextBarRules().favorites,
            groupTools = groups,
            overrides = overrides,
        )
    }

    fun save(rules: ContextBarRules) {
        prefs.edit()
            .putBoolean("enabled", rules.enabled)
            .putBoolean("suggestions", rules.useSuggestions)
            .putString("favorites", rules.favorites.joinToString(",") { it.name })
            .putStringSet("overrides", rules.overrides.mapTo(linkedSetOf()) { (pkg, group) ->
                "$pkg=${group?.name ?: "NORMAL"}"
            })
            .apply {
                for (group in BarGroup.entries) {
                    val tools = rules.groupTools[group]
                    if (tools == null) remove("tools_${group.name}")
                    else putString("tools_${group.name}", tools.joinToString(",") { it.name })
                }
            }.apply()
        _rules.value = rules
    }

    private fun decodeTools(raw: String, max: Int): List<BarTool> =
        raw.split(',').mapNotNull { name -> BarTool.entries.find { it.name == name } }.distinct().take(max)

    companion object {
        @Volatile private var instance: ContextBarStore? = null

        fun get(context: Context): ContextBarStore = instance ?: synchronized(this) {
            instance ?: ContextBarStore(context.applicationContext).also { instance = it }
        }
    }
}
