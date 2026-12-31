package com.droidisland.app.island.quicktools.checklist

import android.content.Context
import android.util.AtomicFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption

internal data class QuickChecklistSnapshot(
    val items: List<QuickChecklistItem> = emptyList(),
    val loading: Boolean = true,
    val loadFailed: Boolean = false,
    val saveFailed: Boolean = false,
)

internal class QuickChecklistStore private constructor(
    context: Context,
) {
    // Do not sync these personal task notes via Android Backup.
    private val file = AtomicFile(File(context.noBackupFilesDir, "island_quick_checklist_v1"))
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val mutableSnapshot = MutableStateFlow(QuickChecklistSnapshot())
    val snapshot = mutableSnapshot.asStateFlow()

    init {
        reload()
    }

    fun reload() {
        scope.launch {
            mutex.withLock {
                val read =
                    readChecklistForEditing(
                        read = { file.readFully() },
                        definitelyMissing = {
                            val base = file.baseFile
                            listOf(base, File(base.path + ".bak"), File(base.path + ".new")).all {
                                Files.notExists(it.toPath(), LinkOption.NOFOLLOW_LINKS)
                            }
                        },
                    )
                mutableSnapshot.value =
                    read.fold(
                        onSuccess = { QuickChecklistSnapshot(items = it, loading = false) },
                        onFailure = { mutableSnapshot.value.copy(loading = false, loadFailed = true) },
                    )
            }
        }
    }

    fun mutate(edit: (List<QuickChecklistItem>) -> List<QuickChecklistItem>) {
        scope.launch {
            mutex.withLock {
                val current = mutableSnapshot.value
                if (current.loading || current.loadFailed) return@withLock
                val next = edit(current.items)
                if (next == current.items) return@withLock
                val written =
                    runCatching {
                        val bytes = encodeChecklist(next).toByteArray(Charsets.UTF_8)
                        val stream = file.startWrite()
                        try {
                            stream.write(bytes)
                            file.finishWrite(stream)
                        } catch (failure: Exception) {
                            file.failWrite(stream)
                            throw failure
                        }
                        check(file.readFully().contentEquals(bytes)) { "Checklist write not verified" }
                    }.isSuccess
                mutableSnapshot.value =
                    if (written) {
                        QuickChecklistSnapshot(items = next, loading = false)
                    } else {
                        current.copy(loadFailed = true, saveFailed = true)
                    }
            }
        }
    }

    companion object {
        @Volatile private var instance: QuickChecklistStore? = null

        fun get(context: Context): QuickChecklistStore =
            instance ?: synchronized(this) {
                instance ?: QuickChecklistStore(context.applicationContext).also { instance = it }
            }
    }
}
