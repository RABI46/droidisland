package com.droidisland.app.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.droidisland.app.R
import com.droidisland.app.apps.InstalledAppCatalog
import com.droidisland.app.apps.InstalledAppInfo
import com.droidisland.app.model.IslandSettings
import com.droidisland.app.theme.CleanSwitch
import com.droidisland.app.ui.components.AppPickerSheet
import com.droidisland.app.ui.components.GroupPosition
import com.droidisland.app.ui.components.SectionHeader
import com.droidisland.app.ui.components.SettingsCardItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DroidbarAppsConfigPage(
    settings: IslandSettings,
    onUpdateSettings: ((IslandSettings) -> IslandSettings) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val tasksRepo =
        remember {
            com.droidisland.app.tasks.TasksRepository
                .getInstance(context)
        }
    val allShortcuts by tasksRepo.shortcuts.collectAsState()
    var slotToEdit by remember { mutableIntStateOf(-1) }
    var showAppPicker by remember { mutableStateOf(false) }

    SettingsListScaffold(
        titleRes = R.string.droidbar_configure_apps_title,
        onBack = onBack,
        modifier = modifier,
    ) {
        // TOGGLE: USE MOST USED APPS
        item {
            SettingsCardItem(position = GroupPosition.SINGLE) {
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    headlineContent = { Text(stringResource(R.string.droidbar_use_most_used), fontWeight = FontWeight.SemiBold) },
                    supportingContent = { Text(stringResource(R.string.droidbar_usage_fallback_help)) },
                    trailingContent = {
                        CleanSwitch(
                            checked = settings.droidbarUseMostUsedApps,
                            onCheckedChange = { checked ->
                                onUpdateSettings { it.copy(droidbarUseMostUsedApps = checked) }
                            },
                        )
                    },
                )
            }
        }

        // WHEN OFF: MANUALLY CHANGE EACH APP
        if (!settings.droidbarUseMostUsedApps) {
            item {
                SectionHeader(title = stringResource(R.string.droidbar_app_slots))
            }

            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    val pm = context.packageManager
                    for (slotIndex in 0 until 6) {
                        val pkg = settings.droidbarCustomApps.getOrNull(slotIndex)
                        val appInfo =
                            remember(pkg) {
                                if (!pkg.isNullOrBlank()) {
                                    runCatching {
                                        val ai = pm.getApplicationInfo(pkg, 0)
                                        InstalledAppInfo(
                                            packageName = pkg,
                                            label = pm.getApplicationLabel(ai).toString(),
                                            iconBitmap = InstalledAppCatalog.drawableToBitmap(pm.getApplicationIcon(ai)),
                                        )
                                    }.getOrNull()
                                } else {
                                    null
                                }
                            }

                        val position =
                            when (slotIndex) {
                                0 -> GroupPosition.TOP
                                5 -> GroupPosition.BOTTOM
                                else -> GroupPosition.MIDDLE
                            }

                        SettingsCardItem(position = position) {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                headlineContent = {
                                    Text(
                                        text = appInfo?.label ?: stringResource(R.string.droidbar_slot_select, slotIndex + 1),
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                supportingContent = {
                                    Text(
                                        text =
                                            if (appInfo !=
                                                null
                                            ) {
                                                stringResource(R.string.droidbar_slot_tap_change, slotIndex + 1)
                                            } else {
                                                stringResource(
                                                    R.string.droidbar_slot_empty,
                                                    slotIndex + 1,
                                                )
                                            },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                                leadingContent = {
                                    Surface(
                                        modifier = Modifier.size(38.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    ) {
                                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            if (appInfo?.iconBitmap != null) {
                                                Image(
                                                    bitmap = appInfo.iconBitmap.asImageBitmap(),
                                                    contentDescription = appInfo.label,
                                                    modifier = Modifier.size(28.dp),
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Default.Add,
                                                    contentDescription = stringResource(R.string.cd_add),
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                        }
                                    }
                                },
                                trailingContent = {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                                        contentDescription = stringResource(R.string.cd_select),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                modifier =
                                    Modifier.clickable {
                                        slotToEdit = slotIndex
                                        showAppPicker = true
                                    },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAppPicker && slotToEdit >= 0) {
        AppPickerSheet(
            onDismiss = {
                showAppPicker = false
                slotToEdit = -1
            },
            onSelectApp = { selectedApp ->
                val current = settings.droidbarCustomApps.toMutableList()
                while (current.size <= slotToEdit) {
                    current.add("")
                }
                current[slotToEdit] = selectedApp.packageName
                onUpdateSettings { it.copy(droidbarCustomApps = current) }
                showAppPicker = false
                slotToEdit = -1
            },
        )
    }
}
