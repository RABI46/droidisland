package com.droidisland.app.island.quicktools.checklist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.droidisland.app.R

@Composable
internal fun QuickChecklistCard() {
    val context = LocalContext.current
    val store = remember(context) { QuickChecklistStore.get(context) }
    val state by store.snapshot.collectAsState()
    var input by rememberSaveable { mutableStateOf("") }
    val canAdd = !state.loading && !state.loadFailed && state.items.size < CHECKLIST_LIMIT && input.isNotBlank()
    val add: () -> Unit = {
        if (canAdd) {
            val text = input
            store.mutate { addChecklistItem(it, text) }
            input = ""
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        when {
            state.loading -> {
                Text(stringResource(R.string.quick_list_loading))
            }

            state.loadFailed -> {
                if (state.saveFailed) Text(stringResource(R.string.quick_list_save_failed), color = MaterialTheme.colorScheme.error)
                Text(stringResource(R.string.quick_list_load_failed), color = MaterialTheme.colorScheme.error)
                TextButton(onClick = store::reload) { Text(stringResource(R.string.quick_list_retry)) }
            }

            else -> {
                if (state.saveFailed) Text(stringResource(R.string.quick_list_save_failed), color = MaterialTheme.colorScheme.error)
                if (state.items.isEmpty()) Text(stringResource(R.string.quick_list_empty))
                Text(
                    text = stringResource(R.string.quick_list_progress, state.items.count { it.checked }, state.items.size),
                    style = MaterialTheme.typography.labelLarge,
                )
                state.items.forEach { item ->
                    key(item.id) {
                        Row(
                            modifier =
                                Modifier.fillMaxWidth().toggleable(
                                    value = item.checked,
                                    role = Role.Checkbox,
                                    onValueChange = { store.mutate { items -> toggleChecklistItem(items, item.id) } },
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = item.checked, onCheckedChange = null)
                            Text(
                                text = item.text,
                                modifier = Modifier.weight(1f),
                                textDecoration = if (item.checked) TextDecoration.LineThrough else null,
                            )
                            IconButton(onClick = { store.mutate { removeChecklistItem(it, item.id) } }) {
                                Icon(Icons.Rounded.Close, stringResource(R.string.quick_list_remove, item.text))
                            }
                        }
                    }
                }
                if (state.items.size < CHECKLIST_LIMIT) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { if (it.length <= CHECKLIST_LABEL_LIMIT) input = it },
                        label = { Text(stringResource(R.string.quick_list_new)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { add() }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextButton(onClick = add, enabled = canAdd) { Text(stringResource(R.string.quick_list_add)) }
                } else {
                    Text(stringResource(R.string.quick_list_limit, CHECKLIST_LIMIT))
                }
            }
        }
    }
}
