package com.droidisland.app.ui.main

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.AirplanemodeActive
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.VerticalSplit
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.droidisland.app.R
import com.droidisland.app.island.M3CloverShape
import com.droidisland.app.island.M3Cookie6Shape
import com.droidisland.app.island.M3CookieShape
import com.droidisland.app.island.M3FlowerShape
import com.droidisland.app.island.M3SquircleShape
import com.droidisland.app.model.DroidbarEdgeSide
import com.droidisland.app.model.DroidbarElementShape
import com.droidisland.app.model.DroidbarLayoutMode
import com.droidisland.app.model.IslandSettings
import com.droidisland.app.permissions.PermissionHelper
import com.droidisland.app.service.IslandOverlayService
import com.droidisland.app.tasks.TaskWriteResult
import com.droidisland.app.tasks.taskWriteErrorRes
import com.droidisland.app.theme.CleanSwitch
import com.droidisland.app.ui.components.CookieIconBox
import com.droidisland.app.ui.components.GroupPosition
import com.droidisland.app.ui.components.SectionHeader
import com.droidisland.app.ui.components.SettingsCardItem
import com.droidisland.app.ui.components.SliderSettingItem
import com.droidisland.app.ui.components.getHorizontalSegmentShape
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DroidbarPage(
    settings: IslandSettings,
    onUpdateSettings: ((IslandSettings) -> IslandSettings) -> Unit,
    onOpenAppsConfig: () -> Unit,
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
    val storedShortcuts by tasksRepo.shortcuts.collectAsState()
    val taskStorageReadOnly by tasksRepo.readOnly.collectAsState()
    val taskWriteScope = rememberCoroutineScope()
    var taskWriteInFlight by remember { mutableStateOf(false) }
    val allShortcuts = storedShortcuts.filter { it.invalidSourceJson == null }

    SettingsListScaffold(
        titleRes = R.string.nav_droidbar,
        onBack = onBack,
        modifier = modifier,
    ) {
        // MASTER ENABLE SWITCH
        item {
            SettingsCardItem(position = GroupPosition.SINGLE, isActive = settings.droidbarEnabled) {
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    headlineContent = { Text(stringResource(R.string.droidbar_enable), fontWeight = FontWeight.SemiBold) },
                    leadingContent = {
                        CookieIconBox(
                            icon = Icons.Default.VerticalSplit,
                            isChecked = settings.droidbarEnabled,
                        )
                    },
                    trailingContent = {
                        CleanSwitch(
                            checked = settings.droidbarEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(droidbarEnabled = enabled) }
                                if (enabled && PermissionHelper.isOverlayGranted(context)) {
                                    IslandOverlayService.start(context)
                                }
                            },
                        )
                    },
                )
            }
        }

        item {
            com.droidisland.app.droidbar
                .ContextBarSettingsEntry()
        }

        // CHEVRON TAB TO CONFIGURE APPS
        item {
            SettingsCardItem(position = GroupPosition.SINGLE) {
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    headlineContent = { Text(stringResource(R.string.droidbar_configure_apps), fontWeight = FontWeight.SemiBold) },
                    supportingContent = {
                        Text(
                            if (settings.droidbarUseMostUsedApps) {
                                stringResource(
                                    R.string.droidbar_most_used_auto,
                                )
                            } else {
                                stringResource(R.string.droidbar_custom_selection)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    leadingContent = {
                        CookieIconBox(icon = Icons.Default.Apps)
                    },
                    trailingContent = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                            contentDescription = stringResource(R.string.cd_configure),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    modifier = Modifier.clickable { onOpenAppsConfig() },
                )
            }
        }

        // OVERLAY PERMISSION WARNING IF NEEDED
        if (!PermissionHelper.isOverlayGranted(context)) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                ) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = {
                            Text(
                                stringResource(R.string.droidbar_overlay_permission),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error,
                            )
                        },
                        supportingContent = {
                            Text(
                                stringResource(R.string.droidbar_overlay_permission_body),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        },
                        trailingContent = {
                            Button(
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(
                                                android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                                android.net.Uri.parse("package:${context.packageName}"),
                                            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) },
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(stringResource(R.string.action_grant), fontWeight = FontWeight.SemiBold)
                            }
                        },
                    )
                }
            }
        }

        // CONTROLS SECTION (NO DESCRIPTIONS)
        item {
            SectionHeader(title = stringResource(R.string.section_controls))
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                SettingsCardItem(position = GroupPosition.TOP) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(stringResource(R.string.control_flashlight), fontWeight = FontWeight.SemiBold) },
                        leadingContent = {
                            CookieIconBox(
                                icon = Icons.Default.FlashlightOn,
                                isChecked = settings.droidbarShowFlashlight,
                            )
                        },
                        trailingContent = {
                            CleanSwitch(
                                checked = settings.droidbarShowFlashlight,
                                onCheckedChange = { checked ->
                                    onUpdateSettings { it.copy(droidbarShowFlashlight = checked) }
                                },
                            )
                        },
                    )
                }

                SettingsCardItem(position = GroupPosition.MIDDLE) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(stringResource(R.string.control_ring_mode), fontWeight = FontWeight.SemiBold) },
                        leadingContent = {
                            CookieIconBox(
                                icon = Icons.Default.NotificationsActive,
                                isChecked = settings.droidbarShowRingMode,
                            )
                        },
                        trailingContent = {
                            CleanSwitch(
                                checked = settings.droidbarShowRingMode,
                                onCheckedChange = { checked ->
                                    onUpdateSettings { it.copy(droidbarShowRingMode = checked) }
                                },
                            )
                        },
                    )
                }

                SettingsCardItem(position = GroupPosition.MIDDLE) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(stringResource(R.string.control_screenshot), fontWeight = FontWeight.SemiBold) },
                        leadingContent = {
                            CookieIconBox(
                                icon = Icons.Default.Screenshot,
                                isChecked = settings.droidbarShowScreenshot,
                            )
                        },
                        trailingContent = {
                            CleanSwitch(
                                checked = settings.droidbarShowScreenshot,
                                onCheckedChange = { checked ->
                                    onUpdateSettings { it.copy(droidbarShowScreenshot = checked) }
                                },
                            )
                        },
                    )
                }

                SettingsCardItem(position = GroupPosition.MIDDLE) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(stringResource(R.string.control_wifi), fontWeight = FontWeight.SemiBold) },
                        leadingContent = {
                            CookieIconBox(
                                icon = Icons.Default.Wifi,
                                isChecked = settings.droidbarShowWifi,
                            )
                        },
                        trailingContent = {
                            CleanSwitch(
                                checked = settings.droidbarShowWifi,
                                onCheckedChange = { checked ->
                                    onUpdateSettings { it.copy(droidbarShowWifi = checked) }
                                },
                            )
                        },
                    )
                }

                SettingsCardItem(position = GroupPosition.MIDDLE) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(stringResource(R.string.control_mobile_data), fontWeight = FontWeight.SemiBold) },
                        leadingContent = {
                            CookieIconBox(
                                icon = Icons.Default.SignalCellularAlt,
                                isChecked = settings.droidbarShowMobileData,
                            )
                        },
                        trailingContent = {
                            CleanSwitch(
                                checked = settings.droidbarShowMobileData,
                                onCheckedChange = { checked ->
                                    onUpdateSettings { it.copy(droidbarShowMobileData = checked) }
                                },
                            )
                        },
                    )
                }

                SettingsCardItem(position = GroupPosition.MIDDLE) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(stringResource(R.string.control_assistant), fontWeight = FontWeight.SemiBold) },
                        leadingContent = {
                            CookieIconBox(
                                painter = painterResource(R.drawable.ic_assistant_mic),
                                isChecked = settings.droidbarShowAssistant,
                            )
                        },
                        trailingContent = {
                            CleanSwitch(
                                checked = settings.droidbarShowAssistant,
                                onCheckedChange = { checked ->
                                    onUpdateSettings { it.copy(droidbarShowAssistant = checked) }
                                },
                            )
                        },
                    )
                }

                SettingsCardItem(position = GroupPosition.MIDDLE) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = {
                            Text(
                                stringResource(R.string.control_media_playback),
                                fontWeight = FontWeight.SemiBold,
                            )
                        },
                        leadingContent = {
                            CookieIconBox(
                                icon = Icons.Default.PlayArrow,
                                isChecked = settings.droidbarShowMediaControls,
                            )
                        },
                        trailingContent = {
                            CleanSwitch(
                                checked = settings.droidbarShowMediaControls,
                                onCheckedChange = { checked ->
                                    onUpdateSettings { it.copy(droidbarShowMediaControls = checked) }
                                },
                            )
                        },
                    )
                }

                SettingsCardItem(position = GroupPosition.MIDDLE) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(stringResource(R.string.control_screen_lock), fontWeight = FontWeight.SemiBold) },
                        leadingContent = {
                            CookieIconBox(
                                icon = Icons.Default.Lock,
                                isChecked = settings.droidbarShowScreenLock,
                            )
                        },
                        trailingContent = {
                            CleanSwitch(
                                checked = settings.droidbarShowScreenLock,
                                onCheckedChange = { checked ->
                                    onUpdateSettings { it.copy(droidbarShowScreenLock = checked) }
                                },
                            )
                        },
                    )
                }

                SettingsCardItem(position = GroupPosition.MIDDLE) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(stringResource(R.string.control_power_menu), fontWeight = FontWeight.SemiBold) },
                        leadingContent = {
                            CookieIconBox(
                                icon = Icons.Default.PowerSettingsNew,
                                isChecked = settings.droidbarShowPowerMenu,
                            )
                        },
                        trailingContent = {
                            CleanSwitch(
                                checked = settings.droidbarShowPowerMenu,
                                onCheckedChange = { checked ->
                                    onUpdateSettings { it.copy(droidbarShowPowerMenu = checked) }
                                },
                            )
                        },
                    )
                }

                SettingsCardItem(position = GroupPosition.MIDDLE) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(stringResource(R.string.control_auto_rotate), fontWeight = FontWeight.SemiBold) },
                        leadingContent = {
                            CookieIconBox(
                                icon = Icons.Default.ScreenRotation,
                                isChecked = settings.droidbarShowAutoRotate,
                            )
                        },
                        trailingContent = {
                            CleanSwitch(
                                checked = settings.droidbarShowAutoRotate,
                                onCheckedChange = { checked ->
                                    onUpdateSettings { it.copy(droidbarShowAutoRotate = checked) }
                                },
                            )
                        },
                    )
                }

                SettingsCardItem(position = GroupPosition.MIDDLE) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(stringResource(R.string.control_dnd), fontWeight = FontWeight.SemiBold) },
                        leadingContent = {
                            CookieIconBox(
                                icon = Icons.Default.DoNotDisturbOn,
                                isChecked = settings.droidbarShowDnd,
                            )
                        },
                        trailingContent = {
                            CleanSwitch(
                                checked = settings.droidbarShowDnd,
                                onCheckedChange = { checked ->
                                    onUpdateSettings { it.copy(droidbarShowDnd = checked) }
                                },
                            )
                        },
                    )
                }

                SettingsCardItem(position = GroupPosition.MIDDLE) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(stringResource(R.string.control_aeroplane), fontWeight = FontWeight.SemiBold) },
                        leadingContent = {
                            CookieIconBox(
                                icon = Icons.Default.AirplanemodeActive,
                                isChecked = settings.droidbarShowAirplaneMode,
                            )
                        },
                        trailingContent = {
                            CleanSwitch(
                                checked = settings.droidbarShowAirplaneMode,
                                onCheckedChange = { checked ->
                                    onUpdateSettings { it.copy(droidbarShowAirplaneMode = checked) }
                                },
                            )
                        },
                    )
                }

                SettingsCardItem(position = GroupPosition.BOTTOM) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(stringResource(R.string.control_bluetooth), fontWeight = FontWeight.SemiBold) },
                        leadingContent = {
                            CookieIconBox(
                                icon = Icons.Default.Bluetooth,
                                isChecked = settings.droidbarShowBluetooth,
                            )
                        },
                        trailingContent = {
                            CleanSwitch(
                                checked = settings.droidbarShowBluetooth,
                                onCheckedChange = { checked ->
                                    onUpdateSettings { it.copy(droidbarShowBluetooth = checked) }
                                },
                            )
                        },
                    )
                }
            }
        }

        // TASK SHORTCUTS IN DROIDBAR SECTION
        if (allShortcuts.isNotEmpty()) {
            item {
                SectionHeader(title = stringResource(R.string.section_task_shortcuts), icon = Icons.Default.Bolt)
            }

            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    allShortcuts.forEachIndexed { index, shortcut ->
                        val pos =
                            when {
                                allShortcuts.size == 1 -> GroupPosition.SINGLE
                                index == 0 -> GroupPosition.TOP
                                index == allShortcuts.lastIndex -> GroupPosition.BOTTOM
                                else -> GroupPosition.MIDDLE
                            }
                        val isAdded = shortcut.showInDroidbar || settings.droidbarShortcutIds.contains(shortcut.id)

                        SettingsCardItem(position = pos, isActive = isAdded) {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                headlineContent = { Text(shortcut.name, fontWeight = FontWeight.SemiBold) },
                                leadingContent = {
                                    CookieIconBox(
                                        icon =
                                            com.droidisland.app.tasks.TaskIcons
                                                .getIcon(shortcut.iconName),
                                        isChecked = isAdded,
                                    )
                                },
                                trailingContent = {
                                    CleanSwitch(
                                        checked = isAdded,
                                        enabled = !taskWriteInFlight && !taskStorageReadOnly,
                                        onCheckedChange = { checked ->
                                            if (!taskWriteInFlight) {
                                                taskWriteInFlight = true
                                                taskWriteScope.launch {
                                                    try {
                                                        val result = tasksRepo.saveShortcut(shortcut.copy(showInDroidbar = checked))
                                                        if (result == TaskWriteResult.SAVED) {
                                                            onUpdateSettings { current ->
                                                                val updatedIds =
                                                                    if (checked) {
                                                                        (current.droidbarShortcutIds + shortcut.id).distinct()
                                                                    } else {
                                                                        current.droidbarShortcutIds - shortcut.id
                                                                    }
                                                                current.copy(droidbarShortcutIds = updatedIds)
                                                            }
                                                        } else {
                                                            taskWriteErrorRes(result)?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
                                                        }
                                                    } finally {
                                                        taskWriteInFlight = false
                                                    }
                                                }
                                            }
                                        },
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }

        // APPEARANCE & FEEDBACK SECTION (NO DESCRIPTIONS)
        item {
            SectionHeader(title = stringResource(R.string.island_visuals), icon = Icons.Default.Palette)
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                SettingsCardItem(position = GroupPosition.TOP) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.droidbar_element_shape),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                        )
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            val shapes =
                                listOf(
                                    DroidbarElementShape.CIRCLE to CircleShape,
                                    DroidbarElementShape.SQUIRCLE to M3SquircleShape,
                                    DroidbarElementShape.CLOVER to M3CloverShape,
                                    DroidbarElementShape.COOKIE6 to M3Cookie6Shape,
                                    DroidbarElementShape.FLOWER to M3FlowerShape,
                                    DroidbarElementShape.COOKIE to M3CookieShape,
                                )
                            shapes.forEachIndexed { index, (key, previewShape) ->
                                val isSelected = settings.droidbarElementShape == key
                                val segShape = getHorizontalSegmentShape(index, shapes.size, isSelected)
                                val backgroundColor by animateColorAsState(
                                    targetValue =
                                        if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                        },
                                    label = "droidbar_shape_bg",
                                )
                                val contentColor by animateColorAsState(
                                    targetValue =
                                        if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    label = "droidbar_shape_fg",
                                )

                                Surface(
                                    modifier =
                                        Modifier
                                            .weight(1f)
                                            .clip(segShape)
                                            .clickable {
                                                onUpdateSettings { it.copy(droidbarElementShape = key) }
                                            },
                                    shape = segShape,
                                    color = backgroundColor,
                                ) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Box(
                                            modifier =
                                                Modifier
                                                    .size(22.dp)
                                                    .clip(previewShape)
                                                    .background(contentColor),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                SettingsCardItem(position = GroupPosition.MIDDLE) {
                    SliderSettingItem(
                        label = stringResource(R.string.droidbar_bg_opacity),
                        value = (settings.droidbarBackgroundOpacity * 100f).roundToInt().toFloat(),
                        unit = "%",
                        valueRange = 0f..100f,
                        onValueChange = { pct ->
                            onUpdateSettings { it.copy(droidbarBackgroundOpacity = (pct / 100f).coerceIn(0f, 1f)) }
                        },
                    )
                }

                SettingsCardItem(position = GroupPosition.MIDDLE) {
                    SliderSettingItem(
                        label = stringResource(R.string.droidbar_corner_radius),
                        value = settings.droidbarCornerRadiusDp.toFloat(),
                        unit = "dp",
                        valueRange = 0f..36f,
                        onValueChange = { r ->
                            onUpdateSettings { it.copy(droidbarCornerRadiusDp = r.roundToInt().coerceIn(0, 36)) }
                        },
                    )
                }

                SettingsCardItem(position = GroupPosition.MIDDLE) {
                    SliderSettingItem(
                        label = stringResource(R.string.droidbar_max_height),
                        value = settings.droidbarMaxHeightDp.toFloat(),
                        unit = "dp",
                        valueRange = 160f..600f,
                        onValueChange = { h ->
                            onUpdateSettings { it.copy(droidbarMaxHeightDp = h.roundToInt()) }
                        },
                    )
                }

                SettingsCardItem(position = GroupPosition.MIDDLE) {
                    SliderSettingItem(
                        label = stringResource(R.string.droidbar_y_position),
                        value = settings.droidbarYOffsetDp.toFloat(),
                        unit = "dp",
                        valueRange = -250f..250f,
                        onValueChange = { y ->
                            onUpdateSettings { it.copy(droidbarYOffsetDp = y.roundToInt()) }
                        },
                    )
                }

                SettingsCardItem(position = GroupPosition.MIDDLE) {
                    val localView = LocalView.current
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.droidbar_screen_edge),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                        )
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            val edges =
                                listOf(
                                    DroidbarEdgeSide.LEFT to stringResource(R.string.option_left),
                                    DroidbarEdgeSide.RIGHT to stringResource(R.string.option_right),
                                )
                            edges.forEachIndexed { index, (key, label) ->
                                val isSelected = settings.droidbarEdgeSide == key
                                val segShape = getHorizontalSegmentShape(index, edges.size, isSelected)
                                val bg by animateColorAsState(
                                    targetValue =
                                        if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                                .copy(
                                                    alpha = 0.5f,
                                                )
                                        },
                                    label = "droidbar_edge_bg",
                                )
                                val fg by animateColorAsState(
                                    targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    label = "droidbar_edge_fg",
                                )
                                Surface(
                                    modifier =
                                        Modifier
                                            .weight(1f)
                                            .clip(segShape)
                                            .clickable { onUpdateSettings { it.copy(droidbarEdgeSide = key) } },
                                    shape = segShape,
                                    color = bg,
                                ) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = fg,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                SettingsCardItem(position = GroupPosition.MIDDLE) {
                    val localView = LocalView.current
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.droidbar_expanded_layout),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                        )
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            val layouts =
                                buildList {
                                    add(DroidbarLayoutMode.LIST to stringResource(R.string.layout_list))
                                    add(DroidbarLayoutMode.GRID_2 to stringResource(R.string.layout_two_col))
                                    if (settings.droidbarThreeColumnGridEnabled) {
                                        add(DroidbarLayoutMode.GRID_3 to stringResource(R.string.layout_three_col))
                                    }
                                    add(DroidbarLayoutMode.HORIZONTAL to stringResource(R.string.layout_row))
                                }
                            layouts.forEachIndexed { index, (key, label) ->
                                val isSelected = settings.droidbarLayoutMode == key
                                val segShape = getHorizontalSegmentShape(index, layouts.size, isSelected)
                                val bg by animateColorAsState(
                                    targetValue =
                                        if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                                .copy(
                                                    alpha = 0.5f,
                                                )
                                        },
                                    label = "droidbar_layout_bg",
                                )
                                val fg by animateColorAsState(
                                    targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    label = "droidbar_layout_fg",
                                )
                                Surface(
                                    modifier =
                                        Modifier
                                            .weight(1f)
                                            .clip(segShape)
                                            .clickable { onUpdateSettings { it.copy(droidbarLayoutMode = key) } },
                                    shape = segShape,
                                    color = bg,
                                ) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = fg,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                SettingsCardItem(position = GroupPosition.MIDDLE, isActive = settings.droidbarThreeColumnGridEnabled) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = {
                            Text(
                                stringResource(R.string.droidbar_three_column_grid),
                                fontWeight = FontWeight.SemiBold,
                            )
                        },
                        leadingContent = {
                            CookieIconBox(
                                icon = Icons.Default.GridView,
                                isChecked = settings.droidbarThreeColumnGridEnabled,
                            )
                        },
                        trailingContent = {
                            CleanSwitch(
                                checked = settings.droidbarThreeColumnGridEnabled,
                                onCheckedChange = { enabled ->
                                    onUpdateSettings {
                                        it.copy(
                                            droidbarThreeColumnGridEnabled = enabled,
                                            droidbarLayoutMode =
                                                if (!enabled &&
                                                    it.droidbarLayoutMode == DroidbarLayoutMode.GRID_3
                                                ) {
                                                    DroidbarLayoutMode.GRID_2
                                                } else {
                                                    it.droidbarLayoutMode
                                                },
                                        )
                                    }
                                },
                            )
                        },
                    )
                }

                SettingsCardItem(position = GroupPosition.BOTTOM, isActive = settings.droidbarHapticsEnabled) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = {
                            Text(
                                stringResource(R.string.droidbar_haptic_feedback),
                                fontWeight = FontWeight.SemiBold,
                            )
                        },
                        leadingContent = {
                            CookieIconBox(
                                icon = Icons.Default.Vibration,
                                isChecked = settings.droidbarHapticsEnabled,
                            )
                        },
                        trailingContent = {
                            CleanSwitch(
                                checked = settings.droidbarHapticsEnabled,
                                onCheckedChange = { checked ->
                                    onUpdateSettings { it.copy(droidbarHapticsEnabled = checked) }
                                },
                            )
                        },
                    )
                }
            }
        }
    }
}
