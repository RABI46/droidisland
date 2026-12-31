package com.droidisland.app.island.quicktools.library

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.droidisland.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private fun getDocumentName(
    context: Context,
    uri: Uri,
): String? =
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()

private fun importDocument(
    context: Context,
    uri: Uri,
): Result<LocalToolEntry> =
    runCatching {
        val name = getDocumentName(context, uri) ?: context.getString(R.string.local_library_file)
        val mime = context.contentResolver.getType(uri)
        val extension =
            LocalToolPolicy.extensionForMime(mime)
                ?: LocalToolPolicy.normalizeExtension(name.substringAfterLast('.', ""))
                ?: error("Unsupported file")
        val bytes = requireNotNull(context.contentResolver.openInputStream(uri)).use { LocalToolPolicy.readBounded(it) }
        val kind = if (extension in setOf("jpg", "png", "webp")) LocalToolKind.PHOTO else LocalToolKind.DOCUMENT
        LocalToolLibrary.save(context, kind, name, bytes, extension).getOrThrow()
    }

private sealed interface LocalPreview {
    data class TextContent(
        val text: String,
    ) : LocalPreview

    data class ImageContent(
        val bitmap: Bitmap,
    ) : LocalPreview
}

private fun previewFile(
    context: Context,
    entry: LocalToolEntry,
): Result<LocalPreview> =
    runCatching {
        val data = LocalToolLibrary.read(context, entry.id).getOrThrow()
        when (entry.extension) {
            "txt" -> {
                LocalPreview.TextContent(data.decodeToString().take(10_000))
            }

            "pdf" -> {
                // The preview file is temporary, app-private, and is deleted immediately.
                val temp = File.createTempFile("library-preview-", ".pdf", context.cacheDir)
                try {
                    temp.writeBytes(data)
                    PdfRenderer(ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY)).use { renderer ->
                        require(renderer.pageCount > 0)
                        renderer.openPage(0).use { page ->
                            val ratio = (720f / maxOf(page.width, page.height).coerceAtLeast(1)).coerceAtMost(1f)
                            val bitmap =
                                Bitmap.createBitmap(
                                    (page.width * ratio).toInt().coerceAtLeast(1),
                                    (page.height * ratio).toInt().coerceAtLeast(1),
                                    Bitmap.Config.ARGB_8888,
                                )
                            bitmap.eraseColor(android.graphics.Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            LocalPreview.ImageContent(bitmap)
                        }
                    }
                } finally {
                    temp.delete()
                }
            }

            else -> {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
                require(bounds.outWidth > 0 && bounds.outHeight > 0 && bounds.outWidth <= 24_000 && bounds.outHeight <= 24_000)
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1000) sample *= 2
                val bitmap =
                    requireNotNull(
                        BitmapFactory.decodeByteArray(
                            data,
                            0,
                            data.size,
                            BitmapFactory.Options().apply { inSampleSize = sample },
                        ),
                    )
                LocalPreview.ImageContent(bitmap)
            }
        }
    }

private data class ConfirmEntry(
    val entry: LocalToolEntry,
    val delete: Boolean,
)

@Composable
internal fun QuickLocalLibraryCard() {
    val context = LocalContext.current
    val localizedResources = androidx.compose.ui.platform.LocalResources.current
    val scope = rememberCoroutineScope()
    var entries by remember { mutableStateOf(emptyList<LocalToolEntry>()) }
    var trashEntries by remember { mutableStateOf(emptyList<LocalToolEntry>()) }
    var revision by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var loadFailed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var inTrash by rememberSaveable { mutableStateOf(false) }
    var visibleLimit by rememberSaveable { mutableIntStateOf(20) }
    var feedback by remember { mutableStateOf<Int?>(null) }
    var confirm by remember { mutableStateOf<ConfirmEntry?>(null) }
    var preview by remember { mutableStateOf<Pair<LocalToolEntry, LocalPreview>?>(null) }
    // Only the opaque ID goes in saved state; never the file contents or full metadata.
    var pendingExportId by rememberSaveable { mutableStateOf<String?>(null) }
    var addingText by rememberSaveable { mutableStateOf(false) }
    var isLink by rememberSaveable { mutableStateOf(false) }
    var noteLabel by rememberSaveable { mutableStateOf("") }
    var noteText by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(revision) {
        loading = true
        val snapshot =
            withContext(Dispatchers.IO) {
                LocalToolLibrary.snapshot(context)
            }
        snapshot.onSuccess { all ->
            entries = all.filterNot { it.trashed }
            trashEntries = all.filter { it.trashed }
        }
        loadFailed = snapshot.isFailure
        loading = false
    }

    val canMutate = !busy && !loading && !loadFailed

    val importLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null && canMutate) {
                busy = true
                feedback = null
                scope.launch {
                    val result = withContext(Dispatchers.IO) { importDocument(context, uri) }
                    feedback = if (result.isSuccess) R.string.local_library_saved else R.string.local_library_file_error
                    loading = true
                    busy = false
                    revision++
                }
            }
        }

    fun exportResult(uri: Uri?) {
        val entryId = pendingExportId
        pendingExportId = null
        if (uri == null || entryId == null || busy) return
        busy = true
        feedback = null
        scope.launch {
            val success =
                withContext(Dispatchers.IO) {
                    runCatching {
                        val bytes = LocalToolLibrary.read(context, entryId).getOrThrow()
                        requireNotNull(context.contentResolver.openOutputStream(uri, "w")).use { out ->
                            out.write(bytes)
                        }
                    }.isSuccess
                }
            feedback = if (success) R.string.local_library_exported else R.string.local_library_file_error
            busy = false
        }
    }

    val exportJpg = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/jpeg")) { exportResult(it) }
    val exportPng = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { exportResult(it) }
    val exportWebp = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/webp")) { exportResult(it) }
    val exportPdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { exportResult(it) }
    val exportText = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { exportResult(it) }

    fun requestExport(entry: LocalToolEntry) {
        if (busy) return
        val clean = LocalToolPolicy.cleanLabel(entry.label).trim('.').ifBlank { "DroidIsland" }
        val name = if (clean.endsWith(".${entry.extension}", true)) clean else "$clean.${entry.extension}"
        pendingExportId = entry.id
        runCatching {
            when (entry.extension) {
                "jpg" -> exportJpg.launch(name)
                "png" -> exportPng.launch(name)
                "webp" -> exportWebp.launch(name)
                "pdf" -> exportPdf.launch(name)
                "txt" -> exportText.launch(name)
                else -> error("Unsupported format")
            }
        }.onFailure {
            pendingExportId = null
            feedback = R.string.local_library_file_error
        }
    }

    fun showEntry(entry: LocalToolEntry) {
        if (busy) return
        busy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { previewFile(context, entry) }
            preview = result.getOrNull()?.let { entry to it }
            if (result.isFailure) feedback = R.string.local_library_file_error
            busy = false
        }
    }

    fun changeEntry(
        entry: LocalToolEntry,
        delete: Boolean = false,
        trashed: Boolean = true,
    ) {
        if (!canMutate) return
        busy = true
        scope.launch {
            val success =
                withContext(Dispatchers.IO) {
                    if (delete) {
                        LocalToolLibrary.delete(context, entry.id).isSuccess
                    } else {
                        LocalToolLibrary.setTrashed(context, entry.id, trashed).isSuccess
                    }
                }
            feedback =
                if (!success) {
                    R.string.local_library_file_error
                } else {
                    when {
                        delete -> R.string.local_library_deleted
                        trashed -> R.string.local_library_trashed
                        else -> R.string.local_library_restored
                    }
                }
            loading = true
            busy = false
            revision++
        }
    }

    fun saveText() {
        val data = noteText.trim()
        if (!canMutate || data.isBlank() || (isLink && !LocalToolPolicy.validLink(data))) return
        busy = true
        val kind = if (isLink) LocalToolKind.LINK else LocalToolKind.PIN
        val label =
            noteLabel.ifBlank {
                localizedResources.getString(if (isLink) R.string.local_library_link else R.string.local_library_pin)
            }
        scope.launch {
            val result =
                withContext(Dispatchers.IO) {
                    LocalToolLibrary.save(context, kind, label, data.toByteArray(Charsets.UTF_8), "txt")
                }
            feedback = if (result.isSuccess) R.string.local_library_saved else R.string.local_library_file_error
            if (result.isSuccess) {
                noteLabel = ""
                noteText = ""
                addingText = false
            }
            loading = true
            busy = false
            revision++
        }
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.local_library_help), style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !inTrash, onClick = {
                inTrash = false
                visibleLimit = 20
            }, label = { Text(stringResource(R.string.local_library_items, entries.size)) })
            FilterChip(selected = inTrash, onClick = {
                inTrash = true
                visibleLimit = 20
            }, label = { Text(stringResource(R.string.local_library_trash, trashEntries.size)) })
        }
        if (!inTrash) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        runCatching {
                            importLauncher.launch(arrayOf("image/jpeg", "image/png", "image/webp", "application/pdf", "text/plain"))
                        }.onFailure { feedback = R.string.local_library_file_error }
                    },
                    enabled = canMutate && entries.size + trashEntries.size < LocalToolPolicy.MAX_ENTRIES,
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.local_library_import)) }
                OutlinedButton(
                    onClick = { addingText = !addingText },
                    enabled = canMutate,
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.local_library_add_text)) }
            }
            if (addingText) {
                OutlinedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = !isLink,
                                onClick = { isLink = false },
                                label = { Text(stringResource(R.string.local_library_pin)) },
                            )
                            FilterChip(
                                selected = isLink,
                                onClick = { isLink = true },
                                label = { Text(stringResource(R.string.local_library_link)) },
                            )
                        }
                        OutlinedTextField(
                            noteLabel,
                            { if (it.length <= 100) noteLabel = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text(stringResource(R.string.local_library_label)) },
                        )
                        OutlinedTextField(
                            noteText,
                            { if (it.length <= 2048) noteText = it },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = if (isLink) 1 else 2,
                            maxLines = 4,
                            label = { Text(stringResource(if (isLink) R.string.local_library_link else R.string.local_library_pin)) },
                            isError = isLink && noteText.isNotBlank() && !LocalToolPolicy.validLink(noteText),
                        )
                        Button(
                            onClick = ::saveText,
                            enabled =
                                canMutate && noteText.isNotBlank() &&
                                    (!isLink || LocalToolPolicy.validLink(noteText)),
                        ) {
                            Text(stringResource(R.string.local_library_save))
                        }
                    }
                }
            }
        }
        if (loading || busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (loadFailed) {
            Text(stringResource(R.string.local_library_load_failed), color = MaterialTheme.colorScheme.error)
            TextButton(onClick = { revision++ }, enabled = !busy && !loading) {
                Text(stringResource(R.string.quick_list_retry))
            }
        }
        feedback?.let { Text(stringResource(it), style = MaterialTheme.typography.bodySmall) }
        val visible = if (inTrash) trashEntries else entries
        if (!loading && !loadFailed &&
            visible.isEmpty()
        ) {
            Text(stringResource(if (inTrash) R.string.local_library_trash_empty else R.string.local_library_empty))
        }
        visible.take(visibleLimit).forEach { entry ->
            key(entry.id) {
                OutlinedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(10.dp)) {
                        val kindLabel =
                            when (entry.kind) {
                                LocalToolKind.SCAN -> R.string.local_library_scan
                                LocalToolKind.PHOTO -> R.string.local_library_photo
                                LocalToolKind.DOCUMENT -> R.string.local_library_document
                                LocalToolKind.DRAWING -> R.string.local_library_drawing
                                LocalToolKind.LINK -> R.string.local_library_link
                                LocalToolKind.PIN -> R.string.local_library_pin
                            }
                        Text(entry.label, style = MaterialTheme.typography.titleSmall)
                        Text(
                            stringResource(
                                R.string.local_library_entry_info,
                                stringResource(kindLabel),
                                entry.extension.uppercase(),
                                (entry.sizeBytes + 1023) / 1024,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            if (inTrash) {
                                TextButton(onClick = { changeEntry(entry, trashed = false) }, enabled = canMutate) {
                                    Text(stringResource(R.string.local_library_restore))
                                }
                                TextButton(onClick = { confirm = ConfirmEntry(entry, true) }, enabled = canMutate) {
                                    Text(stringResource(R.string.local_library_delete), color = MaterialTheme.colorScheme.error)
                                }
                            } else {
                                TextButton(
                                    onClick = { showEntry(entry) },
                                    enabled = !busy,
                                ) { Text(stringResource(R.string.local_library_view)) }
                                TextButton(
                                    onClick = { requestExport(entry) },
                                    enabled = !busy,
                                ) { Text(stringResource(R.string.local_library_export)) }
                                TextButton(
                                    onClick = { confirm = ConfirmEntry(entry, false) },
                                    enabled = canMutate,
                                ) { Text(stringResource(R.string.local_library_move_trash)) }
                            }
                        }
                    }
                }
            }
        }
        if (visible.size > visibleLimit) {
            OutlinedButton(onClick = { visibleLimit += 20 }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.local_library_show_more))
            }
        }
    }
    confirm?.let { action ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = {
                Text(
                    stringResource(if (action.delete) R.string.local_library_confirm_delete else R.string.local_library_confirm_trash),
                )
            },
            text = { Text(action.entry.label) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirm = null
                        changeEntry(action.entry, delete = action.delete)
                    },
                    enabled = canMutate,
                ) {
                    Text(stringResource(R.string.local_library_confirm))
                }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text(stringResource(R.string.local_library_cancel)) } },
        )
    }
    preview?.let { (entry, content) ->
        AlertDialog(
            onDismissRequest = { preview = null },
            title = { Text(entry.label) },
            text = {
                when (content) {
                    is LocalPreview.ImageContent -> {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (entry.extension ==
                                "pdf"
                            ) {
                                Text(stringResource(R.string.local_library_first_page), style = MaterialTheme.typography.labelSmall)
                            }
                            Image(
                                content.bitmap.asImageBitmap(),
                                contentDescription = entry.label,
                                modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp),
                                contentScale = ContentScale.Fit,
                            )
                        }
                    }

                    is LocalPreview.TextContent -> {
                        SelectionContainer {
                            Text(content.text, Modifier.heightIn(max = 350.dp).verticalScroll(rememberScrollState()))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { preview = null }) { Text(stringResource(R.string.local_library_close)) } },
        )
    }
}
