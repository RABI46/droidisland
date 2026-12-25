package com.droidisland.app.island

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import android.util.AtomicFile
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.util.Properties

/** Small atomic checkpoints are kept in noBackupFilesDir, never sent or restored onto another device. */
internal class ClockCheckpointStore(context: Context, filename: String) {
    private val file = AtomicFile(File(context.noBackupFilesDir, filename))
    private val bootCount = runCatching {
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT)
    }.getOrNull()?.takeIf { it >= 0 }

    fun now(): ClockCheckpoint = ClockCheckpoint(bootCount, SystemClock.elapsedRealtime())

    fun read(): Properties? = runCatching {
        file.openRead().use {
            if (it.channel.size() > 262_144L) return null
            Properties().apply { load(it) }
        }
    }.getOrNull()

    fun write(properties: Properties) {
        var stream: FileOutputStream? = null
        try {
            val output = file.startWrite()
            stream = output
            properties.store(output, null)
            file.finishWrite(output)
        } catch (_: Exception) {
            stream?.let { runCatching { file.failWrite(it) } }
            // Never log checkpoint contents, and never crash the active tool.
            Log.w("ClockCheckpoint", "Local clock checkpoint could not be saved")
        }
    }
}
