package com.droidisland.app.droidbar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.droidisland.app.R

/** Read-only: uses the same rule and tool ordering as the live overlay. */
@Composable
internal fun ContextBarPreview(
    rules: ContextBarRules,
    packageName: String,
) {
    val result = rules.previewFor(packageName)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.contextbar_preview_title), style = MaterialTheme.typography.titleSmall)
            when (result) {
                ContextBarPreviewState.Normal -> {
                    Text(
                        stringResource(
                            if (rules.enabled) R.string.contextbar_preview_normal else R.string.contextbar_preview_disabled,
                        ),
                    )
                }

                ContextBarPreviewState.Hidden -> {
                    Text(stringResource(R.string.contextbar_preview_hidden))
                }

                is ContextBarPreviewState.Tools -> {
                    Text(stringResource(result.group.label), style = MaterialTheme.typography.labelLarge)
                    if (result.tiles.isEmpty()) Text(stringResource(R.string.contextbar_preview_empty))
                    result.tiles.forEach { tool ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(tool.icon, contentDescription = null, modifier = Modifier.size(20.dp))
                            val name = stringResource(tool.label)
                            Text(
                                if (tool in rules.favorites.take(2)) {
                                    stringResource(R.string.contextbar_already_favorite, name)
                                } else {
                                    name
                                },
                            )
                        }
                    }
                    Text(stringResource(R.string.contextbar_normal), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
