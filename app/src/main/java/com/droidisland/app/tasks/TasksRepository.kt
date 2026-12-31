package com.droidisland.app.tasks

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

class TasksRepository private constructor(
    context: Context,
) {
    private val prefs: SharedPreferences = context.getSharedPreferences("droidtools_tasks_prefs", Context.MODE_PRIVATE)

    private val mutationLock = Any()

    private val _shortcuts = MutableStateFlow<List<TaskShortcut>>(emptyList())
    val shortcuts: StateFlow<List<TaskShortcut>> = _shortcuts.asStateFlow()
    private val _readOnly = MutableStateFlow(false)
    val readOnly: StateFlow<Boolean> = _readOnly.asStateFlow()

    init {
        loadShortcuts()
    }

    private val globalVariables =
        GlobalVariableStore(
            read = { prefs.getString(KEY_GLOBAL_VARS, null) },
            write = { prefs.edit().putString(KEY_GLOBAL_VARS, it).commit() },
        )

    fun getGlobalVariable(name: String): String = globalVariables.get(name)

    internal fun mutateGlobalVariable(
        name: String,
        resolve: () -> String,
    ): Boolean = globalVariables.mutate(name, resolve)

    fun getAllGlobalVariables(): Map<String, String> = globalVariables.snapshot()

    internal val globalVariableRecoveryRequired = globalVariables.recoveryRequired

    internal suspend fun retryGlobalVariableWrite(): Boolean =
        withContext(Dispatchers.IO) { globalVariables.retryFailedWrite() }

    private fun loadShortcuts() {
        try {
            val json = prefs.getString(KEY_SHORTCUTS, null) ?: return
            val decoded = TaskShortcutCodec.read(json)
            _shortcuts.value = decoded.shortcuts
            _readOnly.value = decoded.readOnly
        } catch (_: Exception) {
            _readOnly.value = true
        }
    }

    suspend fun saveShortcut(shortcut: TaskShortcut): TaskWriteResult =
        mutateShortcuts { existing ->
            val current = existing.toMutableList()
            val index = current.indexOfFirst { it.id == shortcut.id }
            if (index >= 0) {
                current[index] = shortcut
            } else {
                current.add(shortcut)
            }
            current
        }

    suspend fun deleteShortcut(id: String): TaskWriteResult =
        mutateShortcuts { existing -> existing.filter { it.id != id } }

    suspend fun reorderShortcuts(list: List<TaskShortcut>): TaskWriteResult =
        mutateShortcuts { list }

    private suspend fun mutateShortcuts(transform: (List<TaskShortcut>) -> List<TaskShortcut>): TaskWriteResult =
        withContext(Dispatchers.IO) {
            synchronized(mutationLock) {
                commitTaskSnapshot(
                    readOnly = _readOnly.value,
                    candidate = { transform(_shortcuts.value) },
                    encode = TaskShortcutCodec::encode,
                    commit = { prefs.edit().putString(KEY_SHORTCUTS, it).commit() },
                    publish = { _shortcuts.value = it },
                )
            }
        }

    companion object {
        private const val KEY_SHORTCUTS = "tasks_shortcuts_list"
        private const val KEY_GLOBAL_VARS = "tasks_global_variables"

        @Volatile
        private var instance: TasksRepository? = null

        fun getInstance(context: Context): TasksRepository =
            instance ?: synchronized(this) {
                instance ?: TasksRepository(context.applicationContext).also { instance = it }
            }
    }
}
