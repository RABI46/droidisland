package com.droidisland.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.droidisland.app.R
import com.droidisland.app.apps.InstalledAppCatalog
import com.droidisland.app.apps.InstalledAppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AppPickerSheet(
    onDismiss: () -> Unit,
    onSelectApp: (InstalledAppInfo) -> Unit,
) {
    InstalledAppPickerSheet(AppPickerSelection.Single(onSelectApp), onDismiss)
}

@Composable
internal fun MultiAppPickerSheet(
    title: String,
    selectedPackages: Set<String>,
    onToggleApp: (InstalledAppInfo) -> Unit,
    onDismiss: () -> Unit,
) {
    InstalledAppPickerSheet(
        AppPickerSelection.Multiple(title, selectedPackages, onToggleApp),
        onDismiss,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InstalledAppPickerSheet(
    selection: AppPickerSelection,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var allApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        allApps =
            withContext(Dispatchers.IO) {
                InstalledAppCatalog.getLauncherApps(context)
            }
        isLoading = false
    }

    val filteredApps = remember(allApps, searchQuery) { filterInstalledApps(allApps, searchQuery) }
    val multiple = selection is AppPickerSelection.Multiple
    val scheme = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (multiple) scheme.background else scheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .then(if (multiple) Modifier else Modifier.heightIn(min = 260.dp, max = 540.dp))
                    .padding(horizontal = 20.dp)
                    .padding(bottom = if (multiple) 28.dp else 24.dp),
            verticalArrangement = Arrangement.spacedBy(if (multiple) 12.dp else 10.dp),
        ) {
            AppPickerHeader(selection, onDismiss)
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(stringResource(R.string.search_apps)) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )

            if (isLoading) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(180.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(32.dp))
                }
            } else {
                LazyColumn(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .then(
                                if (multiple) {
                                    Modifier.heightIn(min = 240.dp, max = 440.dp)
                                } else {
                                    Modifier.weight(1f, fill = false)
                                },
                            ),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(filteredApps, key = { it.packageName }) { app ->
                        AppPickerRow(app, selection)
                    }
                }
            }
        }
    }
}

@Composable
private fun AppPickerHeader(
    selection: AppPickerSelection,
    onDismiss: () -> Unit,
) {
    when (selection) {
        is AppPickerSelection.Single -> {
            Text(
                text = stringResource(R.string.picker_select_app),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        }

        is AppPickerSelection.Multiple -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    selection.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                FilledTonalButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(stringResource(R.string.action_done), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun AppPickerRow(
    app: InstalledAppInfo,
    selection: AppPickerSelection,
) {
    val multiple = selection is AppPickerSelection.Multiple
    val selected = (selection as? AppPickerSelection.Multiple)?.isSelected(app) == true
    val scheme = MaterialTheme.colorScheme
    val icon = remember(app.iconBitmap) { app.iconBitmap?.asImageBitmap() }
    val rowColor =
        when {
            selected -> scheme.primaryContainer.copy(alpha = 0.35f)
            multiple -> scheme.surfaceContainerLow
            else -> scheme.surfaceContainerHigh
        }
    val shape = RoundedCornerShape(14.dp)
    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .clickable { selection.choose(app) },
        shape = shape,
        color = rowColor,
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = if (multiple) 8.dp else 10.dp, horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (icon != null) {
                Image(bitmap = icon, contentDescription = app.label, modifier = Modifier.size(36.dp))
            } else {
                Icon(
                    imageVector = Icons.Default.Apps,
                    contentDescription = app.label,
                    modifier = Modifier.size(36.dp),
                    tint = scheme.primary,
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.label,
                    fontWeight = if (multiple) FontWeight.Medium else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (multiple) {
                Checkbox(
                    checked = selected,
                    onCheckedChange = { selection.choose(app) },
                )
            }
        }
    }
}
