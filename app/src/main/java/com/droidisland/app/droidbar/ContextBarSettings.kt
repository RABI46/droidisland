package com.droidisland.app.droidbar

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.droidisland.app.R
import com.droidisland.app.apps.InstalledAppCatalog
import com.droidisland.app.apps.LauncherAppMetadata
import com.droidisland.app.service.IslandAccessibilityService
import com.droidisland.app.ui.components.CookieIconBox
import com.droidisland.app.ui.components.GroupPosition
import com.droidisland.app.ui.components.SettingsCardItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun ContextBarSettingsEntry() {
    val context = LocalContext.current
    val store = remember(context) { ContextBarStore.get(context) }
    val state by store.state.collectAsState()
    var open by rememberSaveable { mutableStateOf(false) }
    SettingsCardItem(position = GroupPosition.SINGLE) {
        ListItem(
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            leadingContent = { CookieIconBox(icon = Icons.Default.Apps) },
            headlineContent = { Text(stringResource(R.string.contextbar_title)) },
            supportingContent = { Text(stringResource(R.string.contextbar_summary)) },
            modifier = Modifier.clickable(role = Role.Button) { open = true },
        )
    }
    if (open) {
        when (val current = state) {
            is ContextBarStorageState.Ready -> ContextBarSettings(current.rules, onSave = store::save, onClose = { open = false })
            is ContextBarStorageState.Unavailable -> ContextBarRecoveryDialog(
                current.retrySave,
                onRetry = store::retry,
                onClose = { open = false },
            )
        }
    }
}

@Composable
private fun ContextBarRecoveryDialog(
    retrySave: Boolean,
    onRetry: suspend () -> Boolean,
    onClose: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!busy) onClose() },
        title = { Text(stringResource(R.string.contextbar_title)) },
        text = {
            Text(stringResource(if (retrySave) R.string.contextbar_recovery_save else R.string.quick_record_read_error))
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                busy = true
                scope.launch {
                    try {
                        if (onRetry() && retrySave) onClose()
                    } finally {
                        busy = false
                    }
                }
            }) { Text(stringResource(R.string.quick_list_retry)) }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onClose) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
private fun ContextBarSettings(
    rules: ContextBarRules,
    onSave: suspend (ContextBarRules) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val connected by IslandAccessibilityService.isConnected.collectAsState()
    var draft by remember { mutableStateOf(rules) }
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    var saveFailed by remember { mutableStateOf(false) }
    var choosingApp by remember { mutableStateOf(false) }
    var previewOnly by remember { mutableStateOf(false) }
    var packageName by remember { mutableStateOf<String?>(null) }
    var editingFavorites by remember { mutableStateOf(false) }
    var editingGroup by remember { mutableStateOf<BarGroup?>(null) }
    var query by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<LauncherAppMetadata>?>(null) }

    LaunchedEffect(context) {
        apps =
            withContext(Dispatchers.IO) {
                InstalledAppCatalog.getLauncherMetadata(context)
            }
    }

    val group = editingGroup
    val selectedApp = packageName
    val editing = choosingApp || selectedApp != null || editingFavorites || group != null

    fun label(pkg: String): String = apps?.firstOrNull { it.packageName == pkg }?.label ?: pkg

    fun back() {
        if (saving) return
        when {
            selectedApp != null -> packageName = null
            choosingApp -> choosingApp = false
            editingFavorites -> editingFavorites = false
            group != null -> editingGroup = null
            else -> onClose()
        }
    }

    AlertDialog(
        onDismissRequest = ::back,
        title = {
            Text(
                when {
                    selectedApp != null -> {
                        label(selectedApp)
                    }

                    choosingApp -> {
                        stringResource(
                            if (previewOnly) R.string.contextbar_preview_pick else R.string.contextbar_choose_app,
                        )
                    }

                    editingFavorites -> {
                        stringResource(R.string.contextbar_favorites)
                    }

                    group != null -> {
                        stringResource(group.label)
                    }

                    else -> {
                        stringResource(R.string.contextbar_title)
                    }
                },
            )
        },
        text = {
            key(choosingApp, selectedApp, editingFavorites, group) {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    when {
                        selectedApp != null && previewOnly -> {
                            item { ContextBarPreview(draft, selectedApp) }
                        }

                        selectedApp != null -> {
                            item { ContextBarPreview(draft, selectedApp) }
                            item {
                                Text(stringResource(R.string.contextbar_assign_hint))
                                RuleButton(stringResource(R.string.contextbar_normal)) {
                                    draft = draft.copy(overrides = draft.overrides + (selectedApp to null))
                                    packageName = null
                                    choosingApp = false
                                }
                            }
                            items(BarGroup.entries, key = { it.name }) { choice ->
                                RuleButton(stringResource(choice.label)) {
                                    draft = draft.copy(overrides = draft.overrides + (selectedApp to choice))
                                    packageName = null
                                    choosingApp = false
                                }
                            }
                            item {
                                TextButton(onClick = {
                                    draft = draft.copy(overrides = draft.overrides - selectedApp)
                                    packageName = null
                                    choosingApp = false
                                }) { Text(stringResource(R.string.contextbar_use_default)) }
                            }
                        }

                        choosingApp -> {
                            item {
                                OutlinedTextField(
                                    value = query,
                                    onValueChange = { query = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text(stringResource(R.string.contextbar_search)) },
                                    singleLine = true,
                                )
                            }
                            val matching =
                                apps?.filter {
                                    query.isBlank() || it.label.contains(query.trim(), ignoreCase = true)
                                }
                            if (matching.isNullOrEmpty()) {
                                item {
                                    Text(
                                        stringResource(
                                            if (matching == null) R.string.contextbar_loading else R.string.contextbar_no_apps,
                                        ),
                                    )
                                }
                            }
                            items(matching.orEmpty(), key = { it.packageName }) { app ->
                                RuleButton(app.label) { packageName = app.packageName }
                            }
                        }

                        editingFavorites || group != null -> {
                            val selectionLimit = if (editingFavorites) 2 else 3
                            val chosen = if (editingFavorites) draft.favorites else draft.toolsFor(checkNotNull(group))
                            item { Text(stringResource(R.string.contextbar_pick_count, selectionLimit)) }
                            items(BarTool.entries, key = { it.name }) { tool ->
                                val fixed = !editingFavorites && tool in draft.favorites
                                val checked = tool in chosen || fixed
                                val configured = tool != BarTool.FAVORITE_ROUTE || draft.favoriteAddress.isNotBlank()
                                val canChange = !fixed && (checked || (configured && chosen.size < selectionLimit))
                                val text = stringResource(tool.label)
                                ToolToggle(
                                    if (fixed) stringResource(R.string.contextbar_already_favorite, text) else text,
                                    checked,
                                    canChange,
                                ) {
                                    val next = if (checked) chosen - tool else chosen + tool
                                    draft =
                                        if (editingFavorites) {
                                            draft.copy(favorites = next)
                                        } else {
                                            draft.copy(groupTools = draft.groupTools + (checkNotNull(group) to next))
                                        }
                                }
                            }
                            if (group != null) {
                                item {
                                    TextButton(onClick = { draft = draft.copy(groupTools = draft.groupTools - group) }) {
                                        Text(stringResource(R.string.contextbar_use_default))
                                    }
                                }
                            }
                        }

                        else -> {
                            item {
                                Text(stringResource(R.string.contextbar_privacy))
                                if (!connected) {
                                    Text(stringResource(R.string.contextbar_accessibility))
                                    TextButton(onClick = {
                                        runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                                    }) { Text(stringResource(R.string.contextbar_open_accessibility)) }
                                }
                                SettingsSwitch(stringResource(R.string.contextbar_enable), draft.enabled) {
                                    draft = draft.copy(enabled = it)
                                }
                                SettingsSwitch(stringResource(R.string.contextbar_suggestions), draft.useSuggestions) {
                                    draft = draft.copy(useSuggestions = it)
                                }
                                RuleButton(stringResource(R.string.contextbar_favorites)) { editingFavorites = true }
                                OutlinedTextField(
                                    value = draft.favoriteAddress,
                                    onValueChange = { address ->
                                        if (validFavoriteAddress(address)) {
                                            draft = draft.copy(favoriteAddress = address)
                                            saveFailed = false
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    enabled = !saving,
                                    label = { Text(stringResource(R.string.contextbar_favorite_address)) },
                                )
                                Text(
                                    stringResource(R.string.contextbar_favorite_address_detail),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                if (saveFailed) {
                                    Text(
                                        stringResource(R.string.contextbar_save_failed),
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                                Text(stringResource(R.string.contextbar_edit_tools), style = MaterialTheme.typography.titleSmall)
                            }
                            items(BarGroup.entries.filterNot { it == BarGroup.HIDDEN }, key = { it.name }) { choice ->
                                RuleButton(stringResource(choice.label)) { editingGroup = choice }
                            }
                            item {
                                Text(stringResource(R.string.contextbar_rules), style = MaterialTheme.typography.titleSmall)
                                Button(modifier = Modifier.fillMaxWidth(), onClick = {
                                    query = ""
                                    previewOnly = false
                                    choosingApp = true
                                }) { Text(stringResource(R.string.contextbar_choose_app)) }
                                RuleButton(stringResource(R.string.contextbar_preview_pick)) {
                                    query = ""
                                    previewOnly = true
                                    choosingApp = true
                                }
                            }
                            items(draft.overrides.entries.sortedBy { label(it.key).lowercase() }, key = { it.key }) { (pkg, entry) ->
                                val kind = stringResource(entry?.label ?: R.string.contextbar_normal)
                                RuleButton(stringResource(R.string.contextbar_rule_row, label(pkg), kind)) {
                                    previewOnly = false
                                    packageName = pkg
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (editing) {
                TextButton(onClick = ::back) { Text(stringResource(R.string.contextbar_back)) }
            } else {
                TextButton(enabled = !saving, onClick = {
                    saving = true
                    saveFailed = false
                    val snapshot = draft
                    scope.launch {
                        try {
                            onSave(snapshot)
                            onClose()
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            saveFailed = true
                        } finally {
                            saving = false
                        }
                    }
                }) { Text(stringResource(R.string.action_save)) }
            }
        },
        dismissButton =
            if (editing) {
                null
            } else {
                (
                    {
                        TextButton(enabled = !saving, onClick = onClose) { Text(stringResource(R.string.action_cancel)) }
                    }
                )
            },
    )
}

@Composable
private fun RuleButton(
    label: String,
    onClick: () -> Unit,
) {
    OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = onClick) { Text(label) }
}

@Composable
private fun SettingsSwitch(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun ToolToggle(
    label: String,
    checked: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().toggleable(value = checked, enabled = enabled, role = Role.Checkbox) { onToggle() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Checkbox(checked, onCheckedChange = null, enabled = enabled)
        Text(label)
    }
}
