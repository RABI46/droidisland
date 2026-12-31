package com.droidisland.app.island.clock

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import android.util.AtomicFile
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.util.Properties
import java.nio.file.Files
import java.nio.file.LinkOption

/** Small atomic checkpoints are kept in noBackupFilesDir, never sent or restored onto another device. */
internal class ClockCheckpointStore(
    context: Context,
    filename: String,
) {
    private val file = AtomicFile(File(context.noBackupFilesDir, filename))
    private val bootCount =
        runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT)
        }.getOrNull()?.takeIf { it >= 0 }

    fun now(): ClockCheckpoint = ClockCheckpoint(bootCount, SystemClock.elapsedRealtime())

    fun read(): CheckpointRead = readClockCheckpoint(
        open = { file.openRead() },
        definitelyMissing = {
            // AtomicFile can recover a legacy .bak or leave an incomplete .new. Only
            // positively established absence of all candidates is a fresh clock store.
            val base = file.baseFile
            listOf(base, File(base.path + ".bak"), File(base.path + ".new")).all {
                Files.notExists(it.toPath(), LinkOption.NOFOLLOW_LINKS)
            }
        },
    )

    fun write(properties: Properties): Boolean {
        var stream: FileOutputStream? = null
        try {
            val output = file.startWrite()
            stream = output
            properties.store(output, null)
            file.finishWrite(output)
            // AtomicFile can log a failed rename internally. Report success only when
            // the stored bytes decode to the requested properties.
            return (read() as? CheckpointRead.Present)?.properties == properties
        } catch (_: Exception) {
            stream?.let { runCatching { file.failWrite(it) } }
            // Never log checkpoint contents, and never crash the active tool.
            Log.w("ClockCheckpoint", "Local clock checkpoint could not be saved")
            return false
        }
    }
}
