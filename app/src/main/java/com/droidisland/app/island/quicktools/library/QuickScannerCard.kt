package com.droidisland.app.island.quicktools.library

import android.Manifest
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.PersistableBundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.droidisland.app.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.nio.ByteBuffer
import java.util.UUID
import android.graphics.Color as AndroidColor

private enum class ScanMode { QR, DOCUMENT }

private enum class ScanFormat(
    val extension: String,
) {
    JPEG("jpg"),
    PDF("pdf"),
}

private class ScannerPictureContract : ActivityResultContracts.TakePicture() {
    override fun createIntent(
        context: Context,
        input: Uri,
    ): Intent =
        super.createIntent(context, input).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            clipData = ClipData.newRawUri("scanner capture", input)
        }
}

/** Only this private cache subtree is made available to the system camera. */
private fun scannerCapture(
    context: Context,
    name: String?,
): File? {
    if (!ScannerPolicy.validCaptureName(name)) return null
    return File(File(context.cacheDir, "quick_scanner"), requireNotNull(name))
}

private fun createScannerCapture(context: Context): File {
    val directory = File(context.cacheDir, "quick_scanner")
    if (!directory.exists() && !directory.mkdirs()) throw IOException("Scanner cache unavailable")
    // Clean up scanner-owned stale snapshots only; do not touch unrelated cache files.
    val cutoff = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
    directory.listFiles()?.forEach { file ->
        if (ScannerPolicy.validCaptureName(file.name) && file.lastModified() < cutoff) {
            file.delete()
        }
    }
    val capture = File(directory, "${UUID.randomUUID()}.jpg")
    if (!capture.createNewFile()) throw IOException("Scanner photo unavailable")
    return capture
}

/** Read a single explicitly selected photo. Bounds apply before image decode. */
private fun scannerBitmap(bytes: ByteArray): Bitmap {
    if (bytes.isEmpty() || bytes.size > ScannerPolicy.MAX_FILE_BYTES) {
        throw IOException("Invalid image size")
    }
    return ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(bytes))) { decoder, info, _ ->
        val target = ScannerPolicy.sampleSize(info.size.width, info.size.height)
        decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE)
        decoder.setTargetSize(target[0], target[1])
    }
}

/** Android writes locally; the same bound protects both JPEG and PDF output buffers. */
private class ScannerOutputBuffer(
    private val limit: Int = ScannerPolicy.MAX_FILE_BYTES,
) : OutputStream() {
    private val bytes = ByteArrayOutputStream()
    private var overflow = false

    override fun write(value: Int) {
        checkSize(1)
        bytes.write(value)
    }

    override fun write(
        buffer: ByteArray,
        offset: Int,
        length: Int,
    ) {
        checkSize(length)
        bytes.write(buffer, offset, length)
    }

    private fun checkSize(length: Int) {
        if (length < 0 || length > limit - bytes.size()) {
            overflow = true
            throw IOException("Scanner output exceeds limit")
        }
    }

    fun result(): ByteArray {
        if (overflow || bytes.size() == 0) throw IOException("Scanner output unavailable")
        return bytes.toByteArray()
    }
}

private fun writeScanDocument(
    bitmap: Bitmap,
    format: ScanFormat,
): ByteArray {
    val output = ScannerOutputBuffer()
    when (format) {
        ScanFormat.JPEG -> {
            // A transparent imported PNG becomes a white-background document, not black.
            val flattened =
                if (bitmap.hasAlpha()) {
                    Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888).also { copy ->
                        Canvas(copy).apply {
                            drawColor(AndroidColor.WHITE)
                            drawBitmap(bitmap, 0f, 0f, null)
                        }
                    }
                } else {
                    bitmap
                }
            try {
                if (!flattened.compress(Bitmap.CompressFormat.JPEG, 86, output)) {
                    throw IOException("JPEG output unavailable")
                }
            } finally {
                if (flattened !== bitmap) flattened.recycle()
            }
        }

        ScanFormat.PDF -> {
            val document = PdfDocument()
            try {
                val width = 595
                val height = 842
                val page = document.startPage(PdfDocument.PageInfo.Builder(width, height, 1).create())
                try {
                    page.canvas.drawColor(AndroidColor.WHITE)
                    val rect = ScannerPolicy.fitPage(bitmap.width, bitmap.height, width, height, 24)
                    page.canvas.drawBitmap(
                        bitmap,
                        null,
                        RectF(rect[0], rect[1], rect[2], rect[3]),
                        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
                    )
                } finally {
                    document.finishPage(page)
                }
                document.writeTo(output)
            } finally {
                document.close()
            }
        }
    }
    return output.result()
}

private fun copyQrText(
    context: Context,
    value: String,
): Boolean {
    if (!ScannerPolicy.validQrPayload(value)) return false
    return runCatching {
        val clipboard =
            context.getSystemService(ClipboardManager::class.java)
                ?: return@runCatching false
        val clip = ClipData.newPlainText(context.getString(R.string.quick_scanner_qr_label), value)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            clip.description.extras =
                PersistableBundle().apply {
                    putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                }
        }
        clipboard.setPrimaryClip(clip)
        true
    }.getOrDefault(false)
}

/** QR and single-page document scanner. No automatic URL launch, network, or background camera. */
@Composable
internal fun QuickScannerCard() {
    val context = LocalContext.current
    val localizedResources = androidx.compose.ui.platform.LocalResources.current
    val scope = rememberCoroutineScope()
    var selectedMode by rememberSaveable { mutableStateOf(ScanMode.QR.name) }
    var captureMode by rememberSaveable { mutableStateOf(ScanMode.QR.name) }
    var pendingCaptureName by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingImportMode by rememberSaveable { mutableStateOf(ScanMode.QR.name) }
    var busy by remember { mutableStateOf(false) }
    var feedback by rememberSaveable { mutableStateOf<Int?>(null) }
    // Never persist QR contents or bitmap pixels in instance state.
    var qrText by remember { mutableStateOf<String?>(null) }
    var documentImage by remember { mutableStateOf<Bitmap?>(null) }
    val mode = ScanMode.valueOf(selectedMode)

    fun clearResult() {
        qrText = null
        documentImage = null
        feedback = null
    }

    fun readPhoto(
        uri: Uri?,
        capture: File?,
        resultMode: ScanMode,
    ) {
        if (busy) {
            capture?.delete()
            return
        }
        if (uri == null && (capture == null || !capture.isFile)) {
            capture?.delete()
            feedback = R.string.quick_scanner_image_error
            return
        }
        clearResult()
        selectedMode = resultMode.name
        busy = true
        scope.launch {
            try {
                val bitmap =
                    withContext(Dispatchers.IO) {
                        val bytes =
                            if (capture != null) {
                                capture.inputStream().use { ScannerPolicy.readBounded(it, ScannerPolicy.MAX_FILE_BYTES) }
                            } else {
                                // Only the URI granted by the Android photo chooser, never a remote URL.
                                require(uri?.scheme == "content")
                                requireNotNull(context.contentResolver.openInputStream(requireNotNull(uri)))
                                    .use { ScannerPolicy.readBounded(it, ScannerPolicy.MAX_FILE_BYTES) }
                            }
                        scannerBitmap(bytes)
                    }
                if (resultMode == ScanMode.QR) {
                    try {
                        qrText =
                            withContext(Dispatchers.Default) {
                                val pixels = IntArray(bitmap.width * bitmap.height)
                                bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                                OfflineQrDecoder.decode(bitmap.width, bitmap.height, pixels)
                            }
                        feedback = if (qrText == null) R.string.quick_scanner_no_qr else R.string.quick_scanner_qr_found
                    } finally {
                        bitmap.recycle()
                    }
                } else {
                    documentImage = bitmap
                    feedback = R.string.quick_scanner_document_ready
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                feedback = R.string.quick_scanner_image_error
            } catch (_: OutOfMemoryError) {
                feedback = R.string.quick_scanner_image_error
            } finally {
                capture?.delete()
                busy = false
            }
        }
    }

    val takePicture =
        rememberLauncherForActivityResult(ScannerPictureContract()) { success ->
            val file = scannerCapture(context, pendingCaptureName)
            pendingCaptureName = null
            if (success) {
                readPhoto(null, file, ScanMode.valueOf(captureMode))
            } else {
                file?.delete()
                feedback = R.string.quick_scanner_cancelled
            }
        }

    fun launchCamera() {
        if (busy || pendingCaptureName != null) return
        var file: File? = null
        try {
            file = createScannerCapture(context)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.quick_scanner.files", file)
            captureMode = selectedMode
            pendingCaptureName = file.name
            takePicture.launch(uri)
        } catch (_: Exception) {
            file?.delete()
            pendingCaptureName = null
            feedback = R.string.quick_scanner_camera_error
        }
    }

    val requestCamera =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) launchCamera() else feedback = R.string.quick_scanner_camera_denied
        }
    val chooseImage =
        rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                readPhoto(uri, null, ScanMode.valueOf(pendingImportMode))
            } else {
                feedback = R.string.quick_scanner_cancelled
            }
        }

    fun saveQr(value: String) {
        if (busy || !ScannerPolicy.validQrPayload(value)) return
        busy = true
        scope.launch {
            try {
                val label = localizedResources.getString(R.string.quick_scanner_qr_label)
                val success =
                    withContext(Dispatchers.IO) {
                        LocalToolLibrary.save(context, LocalToolKind.SCAN, label, value.encodeToByteArray(), "txt").isSuccess
                    }
                feedback = if (success) R.string.quick_scanner_saved else R.string.quick_scanner_save_error
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                feedback = R.string.quick_scanner_save_error
            } finally {
                busy = false
            }
        }
    }

    fun saveDocument(
        bitmap: Bitmap,
        format: ScanFormat,
    ) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                val label = localizedResources.getString(R.string.quick_scanner_document_label)
                val success =
                    withContext(Dispatchers.IO) {
                        val bytes = writeScanDocument(bitmap, format)
                        LocalToolLibrary.save(context, LocalToolKind.SCAN, label, bytes, format.extension).isSuccess
                    }
                feedback = if (success) R.string.quick_scanner_saved else R.string.quick_scanner_save_error
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                feedback = R.string.quick_scanner_save_error
            } catch (_: OutOfMemoryError) {
                feedback = R.string.quick_scanner_save_error
            } finally {
                busy = false
            }
        }
    }

    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.quick_scanner_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.quick_scanner_help), style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = mode == ScanMode.QR,
                    enabled = !busy,
                    onClick = {
                        if (mode != ScanMode.QR) {
                            selectedMode = ScanMode.QR.name
                            clearResult()
                        }
                    },
                    label = { Text(stringResource(R.string.quick_scanner_mode_qr)) },
                    modifier = Modifier.weight(1f),
                )
                FilterChip(
                    selected = mode == ScanMode.DOCUMENT,
                    enabled = !busy,
                    onClick = {
                        if (mode != ScanMode.DOCUMENT) {
                            selectedMode = ScanMode.DOCUMENT.name
                            clearResult()
                        }
                    },
                    label = { Text(stringResource(R.string.quick_scanner_mode_document)) },
                    modifier = Modifier.weight(1f),
                )
            }
            Text(
                stringResource(
                    if (mode == ScanMode.QR) {
                        R.string.quick_scanner_qr_hint
                    } else {
                        R.string.quick_scanner_document_hint
                    },
                ),
            )
            Button(
                enabled = !busy && pendingCaptureName == null,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                        PackageManager.PERMISSION_GRANTED
                    ) {
                        launchCamera()
                    } else {
                        requestCamera.launch(Manifest.permission.CAMERA)
                    }
                },
            ) { Text(stringResource(R.string.quick_scanner_camera)) }
            OutlinedButton(
                enabled = !busy && pendingCaptureName == null,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    pendingImportMode = selectedMode
                    runCatching { chooseImage.launch("image/*") }
                        .onFailure { feedback = R.string.quick_scanner_image_error }
                },
            ) { Text(stringResource(R.string.quick_scanner_choose_image)) }
            Text(
                stringResource(
                    if (busy) {
                        R.string.quick_scanner_working
                    } else {
                        feedback ?: R.string.quick_scanner_privacy
                    },
                ),
                style = MaterialTheme.typography.bodySmall,
            )

            qrText?.let { value ->
                Text(stringResource(R.string.quick_scanner_result), style = MaterialTheme.typography.titleSmall)
                SelectionContainer { Text(value, style = MaterialTheme.typography.bodyMedium) }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(enabled = !busy, onClick = {
                        feedback =
                            if (copyQrText(context, value)) {
                                R.string.quick_scanner_copied
                            } else {
                                R.string.quick_scanner_copy_error
                            }
                    }) { Text(stringResource(R.string.quick_scanner_copy)) }
                    TextButton(enabled = !busy, onClick = { saveQr(value) }) {
                        Text(stringResource(R.string.quick_scanner_save))
                    }
                }
            }

            documentImage?.let { bitmap ->
                val preview = remember(bitmap) { bitmap.asImageBitmap() }
                Image(
                    preview,
                    contentDescription = stringResource(R.string.quick_scanner_document_preview),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp),
                    contentScale = ContentScale.Fit,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        enabled = !busy,
                        onClick = { saveDocument(bitmap, ScanFormat.JPEG) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.quick_scanner_jpeg))
                    }
                    OutlinedButton(
                        enabled = !busy,
                        onClick = { saveDocument(bitmap, ScanFormat.PDF) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.quick_scanner_pdf))
                    }
                }
            }

            if (qrText != null || documentImage != null) {
                TextButton(enabled = !busy, onClick = { clearResult() }) {
                    Text(stringResource(R.string.quick_scanner_clear))
                }
            }
        }
    }
}
