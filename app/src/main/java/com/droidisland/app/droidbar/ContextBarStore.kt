package com.droidisland.app.droidbar

import android.content.Context
import android.util.AtomicFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.nio.file.Files
import java.nio.file.LinkOption

/** Explicitly selected rules only. The foreground signal is never stored. */
internal class ContextBarStore private constructor(
    private val context: Context,
) {
    private val prefs get() = context.getSharedPreferences("droidbar_context_local_v1", Context.MODE_PRIVATE)

    // The address and incomplete save journal must not enter Android Auto Backup or transfer.
    private val addressFile get() = AtomicFile(File(context.noBackupFilesDir, "droidbar_favorite_address_v1"))
    private val pendingFile get() = AtomicFile(File(context.noBackupFilesDir, "droidbar_context_pending_v1"))
    private val mutex = Mutex()

    private val policy = ContextBarStoragePolicy(
        read = ::read,
        readPending = { readAtomic(pendingFile)?.let(::decodeContextBarPending) },
        persistPending = { writeAtomic(pendingFile, encodeContextBarPending(it)) },
        clearPending = { clearAtomic(pendingFile) },
        writePreferences = ::writePreferences,
        writeAddress = ::writeAddress,
    )

    private val _state = MutableStateFlow(policy.state)
    val state = _state.asStateFlow()
    private val _rules = MutableStateFlow(runtimeRules())
    val rules: StateFlow<ContextBarRules> = _rules.asStateFlow()

    private fun runtimeRules() = (policy.state as? ContextBarStorageState.Ready)?.rules ?: ContextBarRules()

    private fun publish() {
        _rules.value = runtimeRules()
        _state.value = policy.state
    }

    private fun read(): ContextBarRules {
        val local = prefs
        val groups = BarGroup.entries.mapNotNull { group ->
            local.getString("tools_${group.name}", null)?.let { group to decodeContextBarTools(it, 3) }
        }.toMap()
        val overrides = decodeContextBarOverrides(local.getStringSet("overrides", emptySet()).orEmpty())
        val address = readAtomic(addressFile, MAX_FAVORITE_ADDRESS_LENGTH * 4 + 1)
            ?.decodeToString(throwOnInvalidSequence = true)?.also { require(validFavoriteAddress(it)) }?.trim().orEmpty()
        return ContextBarRules(
            enabled = local.getBoolean("enabled", false),
            useSuggestions = local.getBoolean("suggestions", true),
            favorites = local.getString("favorites", null)?.let { decodeContextBarTools(it, 2) }
                ?: ContextBarRules().favorites,
            groupTools = groups,
            overrides = overrides,
            favoriteAddress = address,
        )
    }

    suspend fun save(rules: ContextBarRules) =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                // No partially written rules/address can be consumed by the running overlay.
                _rules.value = ContextBarRules()
                try {
                    check(policy.save(rules)) { "Context bar save not confirmed" }
                } finally {
                    publish()
                }
            }
        }

    suspend fun retry(): Boolean =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                try {
                    policy.retry()
                } finally {
                    publish()
                }
            }
        }

    private fun writePreferences(rules: ContextBarRules): Boolean = prefs
        .edit()
        .putBoolean("enabled", rules.enabled)
        .putBoolean("suggestions", rules.useSuggestions)
        .putString("favorites", rules.favorites.joinToString(",") { it.name })
        .putStringSet("overrides", rules.overrides.mapTo(linkedSetOf()) { (pkg, group) -> "$pkg=${group?.name ?: "NORMAL"}" })
        .apply {
            for (group in BarGroup.entries) {
                val tools = rules.groupTools[group]
                if (tools == null) remove("tools_${group.name}")
                else putString("tools_${group.name}", tools.joinToString(",") { it.name })
            }
        }.commit()

    private fun writeAddress(value: String): Boolean {
        require(validFavoriteAddress(value))
        return if (value.isEmpty()) clearAtomic(addressFile) else writeAtomic(addressFile, value.encodeToByteArray())
    }

    private fun definitelyMissing(file: AtomicFile): Boolean {
        val base = file.baseFile
        return listOf(base, File(base.path + ".bak"), File(base.path + ".new")).all {
            Files.notExists(it.toPath(), LinkOption.NOFOLLOW_LINKS)
        }
    }

    private fun readAtomic(file: AtomicFile, maxBytes: Int = 1_048_576): ByteArray? {
        return try {
            file.openRead().use {
                val bytes = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(4096)
                var remaining = maxBytes + 1
                while (remaining > 0) {
                    val count = it.read(buffer, 0, minOf(buffer.size, remaining))
                    if (count < 0) break
                    if (count == 0) throw java.io.IOException("No progress while reading context bar storage")
                    bytes.write(buffer, 0, count)
                    remaining -= count
                }
                require(bytes.size() <= maxBytes)
                bytes.toByteArray()
            }
        } catch (failure: FileNotFoundException) {
            if (definitelyMissing(file)) null else throw failure
        }
    }

    private fun writeAtomic(file: AtomicFile, bytes: ByteArray): Boolean {
        val stream = file.startWrite()
        try {
            stream.write(bytes)
            file.finishWrite(stream)
        } catch (failure: Exception) {
            file.failWrite(stream)
            throw failure
        }
        return readAtomic(file)?.contentEquals(bytes) == true
    }

    private fun clearAtomic(file: AtomicFile): Boolean {
        file.delete()
        return definitelyMissing(file)
    }

    companion object {
        @Volatile private var instance: ContextBarStore? = null

        fun get(context: Context): ContextBarStore =
            instance ?: synchronized(this) {
                instance ?: ContextBarStore(context.applicationContext).also { instance = it }
            }
    }
}
