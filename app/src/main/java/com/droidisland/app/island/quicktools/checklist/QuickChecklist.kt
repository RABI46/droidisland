package com.droidisland.app.island.quicktools.checklist

import java.io.FileNotFoundException
import java.util.Base64

internal const val CHECKLIST_LIMIT = 12
internal const val CHECKLIST_LABEL_LIMIT = 80

internal data class QuickChecklistItem(
    val id: Int,
    val text: String,
    val checked: Boolean = false,
)

private fun checklistText(value: String): String =
    value
        .replace(Regex("[\\p{Cntrl}]+"), " ")
        .trim()
        .take(CHECKLIST_LABEL_LIMIT)
        .dropLastWhile(Char::isHighSurrogate)
        .trimEnd()

internal fun addChecklistItem(
    items: List<QuickChecklistItem>,
    value: String,
): List<QuickChecklistItem> {
    val text = checklistText(value)
    if (text.isBlank() || items.size >= CHECKLIST_LIMIT) return items
    val ids = items.mapTo(HashSet()) { it.id }
    val id = (1..CHECKLIST_LIMIT).first { it !in ids }
    return items + QuickChecklistItem(id, text)
}

internal fun toggleChecklistItem(
    items: List<QuickChecklistItem>,
    id: Int,
): List<QuickChecklistItem> = items.map { if (it.id == id) it.copy(checked = !it.checked) else it }

internal fun removeChecklistItem(
    items: List<QuickChecklistItem>,
    id: Int,
): List<QuickChecklistItem> = items.filterNot { it.id == id }

internal fun encodeChecklist(items: List<QuickChecklistItem>): String {
    val encoder = Base64.getUrlEncoder().withoutPadding()
    return items.joinToString("\n") { item ->
        val text = encoder.encodeToString(item.text.toByteArray(Charsets.UTF_8))
        "${item.id}\t${if (item.checked) 1 else 0}\t$text"
    }
}

internal fun decodeChecklist(value: String): List<QuickChecklistItem> {
    val decoder = Base64.getUrlDecoder()
    return value
        .lineSequence()
        .take(100)
        .mapNotNull { line ->
            val cells = line.split('\t', limit = 3)
            if (cells.size != 3 || cells[1] !in setOf("0", "1") || cells[2].length > 512) {
                return@mapNotNull null
            }
            val id = cells[0].toIntOrNull()?.takeIf { it in 1..CHECKLIST_LIMIT } ?: return@mapNotNull null
            val decoded =
                runCatching { decoder.decode(cells[2]).toString(Charsets.UTF_8) }.getOrNull()
                    ?: return@mapNotNull null
            val text = checklistText(decoded)
            if (text.isBlank()) null else QuickChecklistItem(id, text, checked = cells[1] == "1")
        }.distinctBy { it.id }
        .take(CHECKLIST_LIMIT)
        .toList()
}

/** A failed/partial read is never a writable empty checklist. */
internal fun readChecklistForEditing(
    read: () -> ByteArray,
    definitelyMissing: () -> Boolean,
): Result<List<QuickChecklistItem>> =
    runCatching {
        val bytes =
            try {
                read()
            } catch (failure: FileNotFoundException) {
                if (definitelyMissing()) return@runCatching emptyList()
                throw failure
            }
        val items = decodeChecklist(bytes.toString(Charsets.UTF_8))
        check(encodeChecklist(items).toByteArray(Charsets.UTF_8).contentEquals(bytes)) {
            "Checklist contains unexamined data"
        }
        items
    }
