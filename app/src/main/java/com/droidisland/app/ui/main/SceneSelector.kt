package com.droidisland.app.ui.main

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.droidisland.app.R
import com.droidisland.app.model.IslandScene

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SceneSelector(
    active: IslandScene?,
    onSelect: (IslandScene?) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.scenes_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(active?.description ?: R.string.scenes_description), style = MaterialTheme.typography.bodyMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IslandScene.entries.forEach { scene ->
                    FilterChip(
                        selected = scene == active,
                        onClick = { onSelect(scene.takeUnless { it == active }) },
                        label = { Text(stringResource(scene.label)) },
                    )
                }
            }
            if (active != null) {
                TextButton(onClick = { onSelect(null) }) { Text(stringResource(R.string.scene_end)) }
            }
        }
    }
}
