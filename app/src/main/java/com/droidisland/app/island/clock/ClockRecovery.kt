package com.droidisland.app.island.clock

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.util.Properties

internal sealed interface CheckpointRead {
    data object Missing : CheckpointRead
    data object Corrupt : CheckpointRead
    data object Unavailable : CheckpointRead
    data class Present(val properties: Properties) : CheckpointRead
}

internal enum class ClockPersistenceStatus {
    NOT_INITIALIZED,
    READY,
    CORRUPT,
    READ_FAILED,
    WRITE_FAILED,
}

private const val MAX_CHECKPOINT_BYTES = 262_144

/** A missing file is the only empty-state case; ambiguous absence or I/O errors must preserve it. */
internal fun readClockCheckpoint(
    open: () -> InputStream,
    definitelyMissing: () -> Boolean,
): CheckpointRead {
    val bytes = try {
        open().use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (count == 0) {
                    val single = input.read()
                    if (single < 0) break
                    if (output.size() >= MAX_CHECKPOINT_BYTES) return CheckpointRead.Corrupt
                    output.write(single)
                } else {
                    if (output.size() + count > MAX_CHECKPOINT_BYTES) return CheckpointRead.Corrupt
                    output.write(buffer, 0, count)
                }
            }
            output.toByteArray()
        }
    } catch (_: FileNotFoundException) {
        return if (runCatching(definitelyMissing).getOrDefault(false)) CheckpointRead.Missing else CheckpointRead.Unavailable
    } catch (_: IOException) {
        return CheckpointRead.Unavailable
    } catch (_: SecurityException) {
        return CheckpointRead.Unavailable
    }
    return try {
        CheckpointRead.Present(Properties().apply { load(ByteArrayInputStream(bytes)) })
    } catch (_: IllegalArgumentException) {
        CheckpointRead.Corrupt
    } catch (_: IOException) {
        CheckpointRead.Corrupt
    }
}

/**
 * One startup decision for both clock files. A failed read or decode stays read-only for this
 * process: even subsequent user actions must not replace an unexamined checkpoint. A write
 * failure after a known-valid read is different and can be retried on the next action.
 */
internal class ClockRecovery {
    private val current = MutableStateFlow(ClockPersistenceStatus.NOT_INITIALIZED)
    val status = current.asStateFlow()

    fun <T : Any> initialize(
        read: CheckpointRead,
        restore: (Properties) -> T?,
        applyRestored: (T) -> Unit,
        writeNormalized: () -> Boolean,
    ) {
        if (current.value != ClockPersistenceStatus.NOT_INITIALIZED) return
        when (read) {
            CheckpointRead.Missing -> Unit
            CheckpointRead.Corrupt -> {
                current.value = ClockPersistenceStatus.CORRUPT
                return
            }
            CheckpointRead.Unavailable -> {
                current.value = ClockPersistenceStatus.READ_FAILED
                return
            }
            is CheckpointRead.Present -> {
                val restored = restore(read.properties)
                if (restored == null) {
                    current.value = ClockPersistenceStatus.CORRUPT
                    return
                }
                applyRestored(restored)
            }
        }
        current.value = ClockPersistenceStatus.READY
        // Preserve the established resume semantics: normalize a known-good checkpoint
        // against the current boot, so expired or reboot-paused tools stay that way.
        persist(writeNormalized)
    }

    fun persist(write: () -> Boolean): Boolean {
        check(current.value != ClockPersistenceStatus.NOT_INITIALIZED) { "Clock checkpoint must be initialized before mutation" }
        if (current.value == ClockPersistenceStatus.CORRUPT || current.value == ClockPersistenceStatus.READ_FAILED) return false
        val success = write()
        current.value = if (success) ClockPersistenceStatus.READY else ClockPersistenceStatus.WRITE_FAILED
        return success
    }
}
