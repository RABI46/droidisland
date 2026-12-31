package com.droidisland.app.ui.main

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.FileCopy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.droidisland.app.R
import com.droidisland.app.data.SettingsBackup
import com.droidisland.app.data.SettingsRepository
import com.droidisland.app.ui.components.CookieIconBox
import com.droidisland.app.ui.components.GroupPosition
import com.droidisland.app.ui.components.SettingsCardItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

@Composable
internal fun SettingsBackupEntry(onClick: () -> Unit) {
    SettingsCardItem(position = GroupPosition.SINGLE) {
        ListItem(
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier.clickable(onClick = onClick),
            leadingContent = { CookieIconBox(icon = Icons.Default.FileCopy) },
            headlineContent = { Text(stringResource(R.string.settings_backup_title)) },
            trailingContent = {
                Icon(Icons.AutoMirrored.Filled.ArrowForwardIos, contentDescription = null)
            },
        )
    }
}

@Composable
internal fun SettingsBackupDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val resolver = context.contentResolver
    val repository = remember(context) { SettingsRepository(context.applicationContext) }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Int?>(null) }
    var preview by remember { mutableStateOf<SettingsBackup?>(null) }

    fun perform(
        success: Int?,
        failure: Int,
        block: suspend () -> Unit,
    ) {
        if (busy) return
        busy = true
        result = null
        scope.launch {
            try {
                block()
                result = success
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                result = failure
            } finally {
                busy = false
            }
        }
    }

    val saveFile =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("application/json"),
        ) { uri: Uri? ->
            if (uri != null) {
                perform(R.string.settings_backup_saved, R.string.settings_backup_write_error) {
                    val snapshot = SettingsBackup.captureJson(repository.settingsFlow.first())
                    withContext(Dispatchers.IO) {
                        val stream = resolver.openOutputStream(uri, "wt") ?: throw IOException("No output")
                        stream.bufferedWriter(Charsets.UTF_8).use { it.write(snapshot.encodeJson()) }
                    }
                }
            }
        }

    val openFile =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument(),
        ) { uri: Uri? ->
            if (uri != null) {
                perform(null, R.string.settings_backup_read_error) {
                    preview =
                        withContext(Dispatchers.IO) {
                            val stream = resolver.openInputStream(uri) ?: throw IOException("No input")
                            stream.use { SettingsBackup.read(it) }
                        }
                }
            }
        }

    val draft = preview
    AlertDialog(
        onDismissRequest = {
            if (!busy) {
                if (draft != null) preview = null else onDismiss()
            }
        },
        title = {
            Text(stringResource(if (draft == null) R.string.settings_backup_title else R.string.settings_backup_preview))
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (draft == null) {
                    Text(stringResource(R.string.settings_backup_explanation))
                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !busy,
                        onClick = {
                            result = null
                            runCatching { saveFile.launch("droidisland-settings-v2.json") }
                                .onFailure { result = R.string.settings_backup_picker_error }
                        },
                    ) { Text(stringResource(R.string.settings_backup_export)) }
                    OutlinedButton(
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !busy,
                        onClick = {
                            result = null
                            runCatching { openFile.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
                                .onFailure { result = R.string.settings_backup_picker_error }
                        },
                    ) { Text(stringResource(R.string.settings_backup_select_file)) }
                } else {
                    val side =
                        stringResource(
                            if (draft.droidbarEdgeSide == "LEFT") R.string.option_left else R.string.option_right,
                        )
                    val layout =
                        stringResource(
                            when (draft.droidbarLayoutMode) {
                                "GRID_2" -> R.string.layout_two_col
                                "GRID_3" -> R.string.layout_three_col
                                "HORIZONTAL" -> R.string.layout_row
                                else -> R.string.layout_list
                            },
                        )
                    Text(
                        stringResource(
                            R.string.settings_backup_preview_bubble,
                            draft.widthDp,
                            draft.heightDp,
                            draft.designLanguage.displayName,
                        ),
                    )
                    Text(stringResource(R.string.settings_backup_preview_bar, side, layout))
                    Text(
                        stringResource(
                            if (draft.curves == null) {
                                R.string.settings_backup_preview_legacy
                            } else {
                                R.string.settings_backup_preview_json
                            },
                        ),
                    )
                    Text(stringResource(R.string.settings_backup_replace_warning))
                }
                if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                result?.let { message ->
                    Text(
                        stringResource(message),
                        color =
                            if (message == R.string.settings_backup_saved || message == R.string.settings_backup_restored) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                    )
                }
            }
        },
        confirmButton = {
            if (draft != null) {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        perform(R.string.settings_backup_restored, R.string.settings_backup_restore_error) {
                            repository.updateSettings(draft::applyTo)
                            preview = null
                        }
                    },
                ) { Text(stringResource(R.string.settings_backup_restore)) }
            } else {
                TextButton(enabled = !busy, onClick = onDismiss) {
                    Text(stringResource(R.string.settings_backup_close))
                }
            }
        },
        dismissButton =
            if (draft == null) {
                null
            } else {
                (
                    {
                        TextButton(
                            enabled = !busy,
                            onClick = {
                                preview = null
                                result = null
                            },
                        ) { Text(stringResource(R.string.settings_backup_cancel)) }
                    }
                )
            },
    )
}
