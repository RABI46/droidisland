package com.droidisland.app.island.quicktools.library

import android.content.Context
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.net.URI
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.StandardCopyOption
import java.util.Locale
import java.util.Properties
import java.util.UUID

/** File-backed quick-tool library, intentionally outside Android backup. */
internal enum class LocalToolKind { SCAN, PHOTO, DOCUMENT, DRAWING, LINK, PIN }

internal data class LocalToolEntry(
    val id: String,
    val kind: LocalToolKind,
    val label: String,
    val extension: String,
    val sizeBytes: Long,
    val createdAt: Long,
    val trashed: Boolean = false,
)

internal object LocalToolPolicy {
    const val MAX_FILE_BYTES = 16 * 1024 * 1024
    const val MAX_TOTAL_BYTES = 100L * 1024L * 1024L
    const val MAX_ENTRIES = 200
    private val idPattern = Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")

    fun validId(value: String): Boolean = idPattern.matches(value)

    fun normalizeExtension(input: String): String? =
        when (input.trim().lowercase(Locale.ROOT)) {
            "jpeg", "jpg" -> "jpg"
            "png", "webp", "pdf", "txt" -> input.trim().lowercase(Locale.ROOT)
            else -> null
        }

    fun cleanLabel(value: String): String =
        value
            .replace('\\', '/')
            .substringAfterLast('/')
            .filterNot { it.isISOControl() }
            .trim()
            .take(100)
            .trim()
            .ifBlank { "DroidIsland" }

    fun mimeForExtension(extension: String): String =
        when (extension) {
            "jpg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "pdf" -> "application/pdf"
            else -> "text/plain"
        }

    fun extensionForMime(mime: String?): String? =
        when (mime?.lowercase(Locale.ROOT)) {
            "image/jpeg" -> "jpg"
            "image/png" -> "png"
            "image/webp" -> "webp"
            "application/pdf" -> "pdf"
            "text/plain" -> "txt"
            else -> null
        }

    fun validLink(value: String): Boolean =
        runCatching {
            val uri = URI(value.trim())
            value.length <= 2048 &&
                (uri.scheme.equals("https", true) || uri.scheme.equals("http", true)) &&
                !uri.host.isNullOrBlank() && uri.userInfo == null
        }.getOrDefault(false)

    fun matchesFormat(
        extension: String,
        data: ByteArray,
    ): Boolean {
        if (data.isEmpty() || data.size > MAX_FILE_BYTES) return false

        fun startsWith(vararg signature: Int) =
            data.size >= signature.size && signature.indices.all { (data[it].toInt() and 0xff) == signature[it] }
        return when (extension) {
            "jpg" -> {
                startsWith(0xff, 0xd8, 0xff)
            }

            "png" -> {
                startsWith(0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a)
            }

            "webp" -> {
                data.size >= 12 &&
                    data.copyOfRange(0, 4).decodeToString() == "RIFF" &&
                    data.copyOfRange(8, 12).decodeToString() == "WEBP"
            }

            "pdf" -> {
                data.copyOfRange(0, minOf(data.size, 1024)).decodeToString().contains("%PDF-")
            }

            "txt" -> {
                runCatching {
                    val decoder = Charsets.UTF_8.newDecoder()
                    decoder.decode(java.nio.ByteBuffer.wrap(data))
                    true
                }.getOrDefault(false)
            }

            else -> {
                false
            }
        }
    }

    fun readBounded(
        input: InputStream,
        limit: Int = MAX_FILE_BYTES,
    ): ByteArray {
        require(limit in 1..MAX_FILE_BYTES)
        val buffer = ByteArray(8192)
        val output = ByteArrayOutputStream()
        var count = 0
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            if (read == 0) {
                val one = input.read()
                if (one < 0) break
                require(++count <= limit) { "File too large" }
                output.write(one)
                continue
            }
            count += read
            require(count <= limit) { "File too large" }
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }
}

/** JVM-safe storage layer. IDs and extensions are validated before they touch a path. */
internal class LocalToolStore(
    private val root: File,
) {
    private fun directory(id: String): File {
        require(LocalToolPolicy.validId(id)) { "Invalid entry identifier" }
        val dir = File(root, id)
        check(dir.canonicalFile.parentFile == root.canonicalFile) { "Entry outside library" }
        return dir
    }

    private fun payload(
        dir: File,
        extension: String,
    ): File {
        require(LocalToolPolicy.normalizeExtension(extension) == extension)
        return File(dir, "payload.$extension").also {
            check(it.canonicalFile.parentFile == dir.canonicalFile) { "Invalid payload path" }
        }
    }

    private fun metadata(dir: File): File =
        File(dir, "entry.properties").also {
            check(it.canonicalFile.parentFile == dir.canonicalFile) { "Invalid metadata path" }
        }

    private fun readEntry(dir: File): LocalToolEntry? =
        runCatching {
            if (!LocalToolPolicy.validId(dir.name) || dir != directory(dir.name) || !dir.isDirectory) return null
            val meta = metadata(dir)
            if (!meta.isFile || meta.length() !in 1..8192L) return null
            val fields = Properties().apply { meta.inputStream().use(::load) }
            val extension = fields.getProperty("extension") ?: return null
            if (LocalToolPolicy.normalizeExtension(extension) != extension) return null
            val data = payload(dir, extension)
            val size = fields.getProperty("size").toLongOrNull() ?: return null
            if (!data.isFile || data.length() != size || size !in 1..LocalToolPolicy.MAX_FILE_BYTES.toLong()) return null
            val label = fields.getProperty("label") ?: return null
            if (label != LocalToolPolicy.cleanLabel(label)) return null
            LocalToolEntry(
                dir.name,
                LocalToolKind.valueOf(fields.getProperty("kind")),
                label,
                extension,
                size,
                fields.getProperty("created").toLongOrNull() ?: return null,
                fields.getProperty("trashed") == "true",
            )
        }.getOrNull()

    /** Only a positively absent root is empty. Any unexamined entry invalidates quota evidence. */
    private fun allEntries(): List<LocalToolEntry> {
        if (Files.notExists(root.toPath(), LinkOption.NOFOLLOW_LINKS)) return emptyList()
        check(root.isDirectory && !Files.isSymbolicLink(root.toPath())) { "Library directory unavailable" }
        val children = checkNotNull(root.listFiles()) { "Library enumeration unavailable" }
        return children.map { child ->
            // Pending/deleted residue and unfamiliar paths may still contain private payloads.
            // Never ignore them for quota checks or erase them automatically.
            check(LocalToolPolicy.validId(child.name) && !Files.isSymbolicLink(child.toPath())) {
                "Library contains unexamined data"
            }
            val entry = checkNotNull(readEntry(child)) { "Library entry unavailable or corrupt" }
            val files = checkNotNull(child.listFiles()) { "Library entry enumeration unavailable" }
            check(
                files.map { it.name }.toSet() == setOf("entry.properties", "payload.${entry.extension}") &&
                    files.all { it.isFile && !Files.isSymbolicLink(it.toPath()) },
            ) { "Library entry contains unexamined data" }
            entry
        }.sortedByDescending { it.createdAt }
    }

    /** Active and trashed entries come from one complete snapshot, or no snapshot at all. */
    fun snapshot(): Result<List<LocalToolEntry>> = runCatching { allEntries() }

    fun list(trashed: Boolean = false): Result<List<LocalToolEntry>> =
        snapshot().map { entries -> entries.filter { it.trashed == trashed } }

    private fun writeMetadata(
        dir: File,
        entry: LocalToolEntry,
    ) {
        val properties =
            Properties().apply {
                setProperty("extension", entry.extension)
                setProperty("kind", entry.kind.name)
                setProperty("label", entry.label)
                setProperty("size", entry.sizeBytes.toString())
                setProperty("created", entry.createdAt.toString())
                setProperty("trashed", entry.trashed.toString())
            }
        val target = metadata(dir)
        val temporary = File(dir, "entry-${UUID.randomUUID()}.tmp")
        try {
            temporary.outputStream().use { out ->
                properties.store(out, null)
                out.fd.sync()
            }
            move(temporary, target)
        } finally {
            temporary.delete()
        }
    }

    private fun move(
        from: File,
        to: File,
    ) {
        try {
            Files.move(from.toPath(), to.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(from.toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    fun save(
        type: LocalToolKind,
        label: String,
        bytes: ByteArray,
        extension: String,
    ): Result<LocalToolEntry> =
        runCatching {
            val ext = requireNotNull(LocalToolPolicy.normalizeExtension(extension)) { "Unsupported extension" }
            require(LocalToolPolicy.matchesFormat(ext, bytes)) { "Invalid file or size" }
            when (type) {
                LocalToolKind.LINK -> require(ext == "txt" && LocalToolPolicy.validLink(bytes.decodeToString()))
                LocalToolKind.PIN -> require(ext == "txt")
                LocalToolKind.PHOTO, LocalToolKind.DRAWING -> require(ext in setOf("jpg", "png", "webp"))
                LocalToolKind.SCAN, LocalToolKind.DOCUMENT -> Unit
            }
            val entries = allEntries()
            require(entries.size < LocalToolPolicy.MAX_ENTRIES)
            require(entries.sumOf { it.sizeBytes } + bytes.size <= LocalToolPolicy.MAX_TOTAL_BYTES) { "Library full" }
            check(root.isDirectory || root.mkdirs()) { "Cannot create library folder" }
            val id = UUID.randomUUID().toString()
            val entry = LocalToolEntry(id, type, LocalToolPolicy.cleanLabel(label), ext, bytes.size.toLong(), System.currentTimeMillis())
            val temporary = File(root, ".pending-$id")
            check(temporary.mkdir())
            try {
                payload(temporary, ext).outputStream().use { out ->
                    out.write(bytes)
                    out.fd.sync()
                }
                writeMetadata(temporary, entry)
                move(temporary, directory(id))
            } finally {
                if (temporary.exists()) temporary.deleteRecursively()
            }
            entry
        }

    fun read(id: String): Result<ByteArray> =
        runCatching {
            val dir = directory(id)
            val entry = requireNotNull(readEntry(dir)) { "Entry not found" }
            val data = payload(dir, entry.extension).inputStream().use { LocalToolPolicy.readBounded(it) }
            check(data.size.toLong() == entry.sizeBytes && LocalToolPolicy.matchesFormat(entry.extension, data))
            data
        }

    fun setTrashed(
        id: String,
        trashed: Boolean,
    ): Result<Unit> =
        runCatching {
            val entry = allEntries().firstOrNull { it.id == id } ?: error("Entry not found")
            val dir = directory(id)
            writeMetadata(dir, entry.copy(trashed = trashed))
        }

    fun delete(id: String): Result<Unit> =
        runCatching {
            val entry = allEntries().firstOrNull { it.id == id } ?: error("Entry not found")
            val dir = directory(id)
            require(entry.trashed) { "Only items in the trash may be permanently deleted" }
            // Move out of the visible UUID set before deleting the private files.
            val removed = File(root, ".deleted-${UUID.randomUUID()}")
            move(dir, removed)
            check(removed.deleteRecursively()) { "File removal failed" }
        }
}

/** Shared store for the scanner, library, and drawing cards. I/O belongs on Dispatchers.IO. */
internal object LocalToolLibrary {
    private fun store(context: Context) = LocalToolStore(File(context.applicationContext.noBackupFilesDir, "local_tool_library_v1"))

    @Synchronized
    fun save(
        context: Context,
        type: LocalToolKind,
        label: String,
        bytes: ByteArray,
        extension: String,
    ): Result<LocalToolEntry> = store(context).save(type, label, bytes, extension)

    @Synchronized
    fun snapshot(context: Context): Result<List<LocalToolEntry>> = store(context).snapshot()

    @Synchronized
    fun read(
        context: Context,
        id: String,
    ): Result<ByteArray> = store(context).read(id)

    @Synchronized
    fun setTrashed(
        context: Context,
        id: String,
        trashed: Boolean,
    ): Result<Unit> = store(context).setTrashed(id, trashed)

    @Synchronized
    fun delete(
        context: Context,
        id: String,
    ): Result<Unit> = store(context).delete(id)
}
