package com.droidisland.app.droidbar

import android.content.Context
import android.util.AtomicFile
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Explicitly selected rules only. The foreground signal is never stored. */
internal class ContextBarStore private constructor(context: Context) {
    private val prefs = context.getSharedPreferences("droidbar_context_local_v1", Context.MODE_PRIVATE)

    // A home/work address must not be included in Android Auto Backup or transfer.
    private val addressFile = AtomicFile(File(context.noBackupFilesDir, "droidbar_favorite_address_v1"))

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
            favoriteAddress = readAddress(),
        )
    }

    suspend fun save(rules: ContextBarRules) = withContext(Dispatchers.IO) {
        require(validFavoriteAddress(rules.favoriteAddress))
        val address = rules.favoriteAddress.trim()
        if (address != _rules.value.favoriteAddress) writeAddress(address)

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
        _rules.value = rules.copy(favoriteAddress = address)
    }

    private fun readAddress(): String = try {
        addressFile.openRead().bufferedReader(Charsets.UTF_8).use { input ->
            val limit = CharArray(MAX_FAVORITE_ADDRESS_LENGTH + 1)
            var size = 0
            while (size < limit.size) {
                val read = input.read(limit, size, limit.size - size)
                if (read <= 0) break
                size += read
            }
            String(limit, 0, size).takeIf(::validFavoriteAddress).orEmpty().trim()
        }
    } catch (_: IOException) {
        ""
    }

    private fun writeAddress(value: String) {
        if (value.isEmpty()) {
            addressFile.delete()
            check(!addressFile.baseFile.exists())
            return
        }
        val stream = addressFile.startWrite()
        try {
            stream.write(value.toByteArray(Charsets.UTF_8))
            addressFile.finishWrite(stream)
        } catch (failure: IOException) {
            addressFile.failWrite(stream)
            throw failure
        }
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
