package com.droidisland.app.droidbar

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream

internal fun decodeContextBarTools(raw: String, max: Int): List<BarTool> {
    if (raw.isEmpty()) return emptyList()
    val tools = raw.split(',').map { BarTool.valueOf(it) }
    require(tools.size <= max && tools.distinct() == tools)
    return tools
}

internal fun decodeContextBarOverrides(raw: Set<String>): Map<String, BarGroup?> {
    val result = mutableMapOf<String, BarGroup?>()
    for (entry in raw) {
        val parts = entry.split('=', limit = 2)
        require(parts.size == 2 && parts[0].isNotBlank() && parts[0] !in result)
        result[parts[0]] = if (parts[1] == "NORMAL") null else BarGroup.valueOf(parts[1])
    }
    return result
}

/** Private journal codec; address and both rule sets remain in noBackup and never in preferences. */
internal fun encodeContextBarPending(pending: ContextBarPending): ByteArray =
    ByteArrayOutputStream().use { buffer ->
        DataOutputStream(buffer).use {
            it.writeInt(1)
            it.writeRules(pending.before)
            it.writeRules(pending.candidate)
        }
        buffer.toByteArray().also { require(it.size <= 1_048_576) }
    }

internal fun decodeContextBarPending(bytes: ByteArray): ContextBarPending =
    DataInputStream(ByteArrayInputStream(bytes)).use {
        require(it.readInt() == 1)
        val pending = ContextBarPending(it.readRules(), it.readRules())
        require(it.read() == -1)
        pending
    }

private fun DataOutputStream.writeRules(rules: ContextBarRules) {
    writeBoolean(rules.enabled)
    writeBoolean(rules.useSuggestions)
    writeUTF(rules.favorites.joinToString(",") { it.name })
    writeInt(rules.groupTools.size)
    for ((group, tools) in rules.groupTools) {
        writeUTF(group.name)
        writeUTF(tools.joinToString(",") { it.name })
    }
    writeInt(rules.overrides.size)
    for ((pkg, group) in rules.overrides) {
        writeUTF("$pkg=${group?.name ?: "NORMAL"}")
    }
    writeUTF(rules.favoriteAddress)
}

private fun DataInputStream.readRules(): ContextBarRules {
    val enabled = readBooleanStrict()
    val suggestions = readBooleanStrict()
    val favorites = decodeContextBarTools(readUTF(), 2)
    val groups = mutableMapOf<BarGroup, List<BarTool>>()
    repeat(readInt().also { require(it in 0..BarGroup.entries.size) }) {
        val group = BarGroup.valueOf(readUTF())
        require(group !in groups)
        groups[group] = decodeContextBarTools(readUTF(), 3)
    }
    val rawOverrides = mutableSetOf<String>()
    repeat(readInt().also { require(it in 0..10_000) }) {
        require(rawOverrides.add(readUTF()))
    }
    val address = readUTF().also { require(validFavoriteAddress(it)) }
    return ContextBarRules(enabled, suggestions, favorites, groups, decodeContextBarOverrides(rawOverrides), address)
}

private fun DataInputStream.readBooleanStrict(): Boolean = when (val value = readUnsignedByte()) {
    0 -> false
    1 -> true
    else -> error("Invalid boolean: $value")
}
