package com.droidisland.app.tasks

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.droidisland.app.R
import com.droidisland.app.ui.components.AppPickerSheet
import com.droidisland.app.ui.components.CookieIconBox
import com.droidisland.app.ui.components.GroupPosition
import com.droidisland.app.ui.components.ProgressiveTopBlurBox
import com.droidisland.app.ui.components.getGroupedShape

private data class ActionCatalogEntry(
    val key: String,
    val title: String,
    val subtitle: String,
    val category: String,
    val icon: ImageVector,
    val onSelect: () -> Unit,
)

@Composable
internal fun TaskActionPicker(
    destination: ActionPickerDestination,
    onNavigate: (ActionPickerDestination) -> Unit,
    onAdd: (List<TaskAction>) -> Unit,
    onDismiss: () -> Unit,
) {
    when (destination) {
        ActionPickerDestination.Catalog -> ActionCatalogSheet(onNavigate, onAdd, onDismiss)
        ActionPickerDestination.OpenApp ->
            AppPickerSheet(
                onDismiss = onDismiss,
                onSelectApp = { app ->
                    onAdd(listOf(TaskAction.OpenApp(packageName = app.packageName, appLabel = app.label)))
                },
            )

        is ActionPickerDestination.Options -> ActionOptionsSheet(destination, onAdd, onDismiss)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActionCatalogSheet(
    onNavigate: (ActionPickerDestination) -> Unit,
    onAdd: (List<TaskAction>) -> Unit,
    onDismiss: () -> Unit,
) {
    var addActionSearchQuery by remember { mutableStateOf("") }
    val latestNavigate by rememberUpdatedState(onNavigate)
    val latestAdd by rememberUpdatedState(onAdd)
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val catalogResources = androidx.compose.ui.platform.LocalResources.current
    val allCatalogActions =
        remember(configuration) {
            listOf(
                ActionCatalogEntry(
                    key = "variable",
                    title = catalogResources.getString(R.string.action_variables),
                    subtitle = catalogResources.getString(R.string.action_variables_sub),
                    category = catalogResources.getString(R.string.action_category_logic),
                    icon = Icons.Default.DataObject,
                    onSelect = {
                        latestAdd(
                            listOf(
                                TaskAction.SetVariable(
                                    name = "count",
                                    value = "0",
                                    scope = VariableScope.LOCAL,
                                ),
                            ),
                        )
                    },
                ),
                ActionCatalogEntry(
                    key = "add_to_variable",
                    title = catalogResources.getString(R.string.action_add_variable),
                    subtitle = catalogResources.getString(R.string.action_add_variable_sub),
                    category = catalogResources.getString(R.string.action_category_logic),
                    icon = Icons.Default.ExposurePlus1,
                    onSelect = {
                        latestAdd(
                            listOf(
                                TaskAction.AddToVariable(
                                    name = "count",
                                    amount = "1",
                                    scope = VariableScope.LOCAL,
                                ),
                            ),
                        )
                    },
                ),
                ActionCatalogEntry(
                    key = "math_operations",
                    title = catalogResources.getString(R.string.action_math),
                    subtitle = catalogResources.getString(R.string.action_math_sub),
                    category = catalogResources.getString(R.string.action_category_logic),
                    icon = Icons.Default.Calculate,
                    onSelect = {
                        latestAdd(
                            listOf(
                                TaskAction.MathOperation(
                                    targetVar = "result",
                                    targetScope = VariableScope.LOCAL,
                                    leftOperand = "{count}",
                                    operator = MathOperator.ADD,
                                    rightOperand = "1",
                                ),
                            ),
                        )
                    },
                ),
                ActionCatalogEntry(
                    key = "repeat",
                    title = catalogResources.getString(R.string.action_repeat),
                    subtitle = catalogResources.getString(R.string.action_repeat_sub),
                    category = catalogResources.getString(R.string.action_category_logic),
                    icon = Icons.Default.Repeat,
                    onSelect = {
                        val blockId =
                            java.util.UUID
                                .randomUUID()
                                .toString()
                        latestAdd(
                            listOf(
                                TaskAction.RepeatStart(countExpression = "5", blockId = blockId),
                                TaskAction.RepeatEnd(blockId = blockId),
                            )
                        )
                    },
                ),
                ActionCatalogEntry(
                    key = "live_progress",
                    title = catalogResources.getString(R.string.action_live_progress),
                    subtitle = catalogResources.getString(R.string.action_live_progress_sub),
                    category = catalogResources.getString(R.string.action_category_logic),
                    icon = Icons.Default.LinearScale,
                    onSelect = {
                        latestAdd(
                            listOf(
                                TaskAction.LiveProgressNotification(
                                    notificationId = "progress_1",
                                    title = catalogResources.getString(R.string.task_progress),
                                    text = "{count}%",
                                    currentValue = "{count}",
                                    maxValue = "100",
                                    dismissWhenComplete = false,
                                ),
                            ),
                        )
                    },
                ),
                ActionCatalogEntry(
                    key = "remove_notification",
                    title = catalogResources.getString(R.string.action_remove_notification),
                    subtitle = catalogResources.getString(R.string.action_remove_notification_sub),
                    category = catalogResources.getString(R.string.action_category_system),
                    icon = Icons.Default.NotificationsOff,
                    onSelect = {
                        latestAdd(
                            listOf(
                                TaskAction.RemoveNotification(
                                    targetTagOrTitle = "progress_1",
                                    removeAll = false,
                                ),
                            ),
                        )
                    },
                ),
                ActionCatalogEntry(
                    key = "wait",
                    title = catalogResources.getString(R.string.action_wait),
                    subtitle = catalogResources.getString(R.string.action_wait_sub),
                    category = catalogResources.getString(R.string.action_category_logic),
                    icon = Icons.Default.HourglassBottom,
                    onSelect = {
                        latestAdd(
                            listOf(
                                TaskAction.WaitBlock(
                                    durationValue = "1",
                                    isMilliseconds = false,
                                ),
                            ),
                        )
                    },
                ),
                ActionCatalogEntry(
                    key = "open_app",
                    title = catalogResources.getString(R.string.action_open_app),
                    subtitle = catalogResources.getString(R.string.action_open_app_sub),
                    category = catalogResources.getString(R.string.action_category_system),
                    icon = Icons.Default.Apps,
                    onSelect = {
                        latestNavigate(ActionPickerDestination.OpenApp)
                    },
                ),
                ActionCatalogEntry(
                    key = "wifi",
                    title = catalogResources.getString(R.string.control_wifi),
                    subtitle = catalogResources.getString(R.string.action_wifi_sub),
                    category = catalogResources.getString(R.string.action_category_system),
                    icon = Icons.Default.Wifi,
                    onSelect = {
                        latestNavigate(ActionPickerDestination.Toggle(ToggleActionFamily.WIFI))
                    },
                ),
                ActionCatalogEntry(
                    key = "mobile_data",
                    title = catalogResources.getString(R.string.control_mobile_data),
                    subtitle = catalogResources.getString(R.string.action_mobile_data_sub),
                    category = catalogResources.getString(R.string.action_category_system),
                    icon = Icons.Default.SignalCellularAlt,
                    onSelect = {
                        latestNavigate(ActionPickerDestination.Toggle(ToggleActionFamily.MOBILE_DATA))
                    },
                ),
                ActionCatalogEntry(
                    key = "flashlight",
                    title = catalogResources.getString(R.string.control_flashlight),
                    subtitle = catalogResources.getString(R.string.action_flashlight_sub),
                    category = catalogResources.getString(R.string.action_category_system),
                    icon = Icons.Default.FlashlightOn,
                    onSelect = {
                        latestNavigate(ActionPickerDestination.Toggle(ToggleActionFamily.FLASHLIGHT))
                    },
                ),
                ActionCatalogEntry(
                    key = "low_power",
                    title = catalogResources.getString(R.string.action_low_power_mode),
                    subtitle = catalogResources.getString(R.string.action_low_power_sub),
                    category = catalogResources.getString(R.string.action_category_system),
                    icon = Icons.Default.BatteryChargingFull,
                    onSelect = {
                        latestNavigate(ActionPickerDestination.Toggle(ToggleActionFamily.LOW_POWER))
                    },
                ),
                ActionCatalogEntry(
                    key = "airplane_mode",
                    title = catalogResources.getString(R.string.control_aeroplane),
                    subtitle = catalogResources.getString(R.string.action_aeroplane_sub),
                    category = catalogResources.getString(R.string.action_category_system),
                    icon = Icons.Default.AirplanemodeActive,
                    onSelect = {
                        latestNavigate(ActionPickerDestination.Toggle(ToggleActionFamily.AIRPLANE_MODE))
                    },
                ),
                ActionCatalogEntry(
                    key = "bluetooth",
                    title = catalogResources.getString(R.string.control_bluetooth),
                    subtitle = catalogResources.getString(R.string.action_bluetooth_sub),
                    category = catalogResources.getString(R.string.action_category_system),
                    icon = Icons.Default.Bluetooth,
                    onSelect = {
                        latestNavigate(ActionPickerDestination.Toggle(ToggleActionFamily.BLUETOOTH))
                    },
                ),
                ActionCatalogEntry(
                    key = "ringer_mode",
                    title = catalogResources.getString(R.string.action_ringer_mode),
                    subtitle = catalogResources.getString(R.string.action_ringer_sub),
                    category = catalogResources.getString(R.string.action_category_system),
                    icon = Icons.Default.NotificationsActive,
                    onSelect = {
                        latestNavigate(ActionPickerDestination.Ringer)
                    },
                ),
                ActionCatalogEntry(
                    key = "set_brightness",
                    title = catalogResources.getString(R.string.action_set_brightness),
                    subtitle = catalogResources.getString(R.string.action_set_brightness_sub),
                    category = catalogResources.getString(R.string.action_category_system),
                    icon = Icons.Default.BrightnessMedium,
                    onSelect = {
                        latestAdd(listOf(TaskAction.SetBrightness(50)))
                    },
                ),
                ActionCatalogEntry(
                    key = "set_volume",
                    title = catalogResources.getString(R.string.action_set_volume),
                    subtitle = catalogResources.getString(R.string.action_set_volume_sub),
                    category = catalogResources.getString(R.string.action_category_system),
                    icon = Icons.Default.VolumeUp,
                    onSelect = {
                        latestAdd(listOf(TaskAction.SetVolume(50)))
                    },
                ),
                ActionCatalogEntry(
                    key = "take_screenshot",
                    title = catalogResources.getString(R.string.action_take_screenshot),
                    subtitle = catalogResources.getString(R.string.action_take_screenshot_sub),
                    category = catalogResources.getString(R.string.action_category_system),
                    icon = Icons.Default.Screenshot,
                    onSelect = {
                        latestAdd(listOf(TaskAction.TakeScreenshot))
                    },
                ),
                ActionCatalogEntry(
                    key = "go_home",
                    title = catalogResources.getString(R.string.action_home),
                    subtitle = catalogResources.getString(R.string.action_home_sub),
                    category = catalogResources.getString(R.string.action_category_system),
                    icon = Icons.Default.Home,
                    onSelect = {
                        latestAdd(listOf(TaskAction.GoHome))
                    },
                ),
                ActionCatalogEntry(
                    key = "media_controls",
                    title = catalogResources.getString(R.string.action_media_controls),
                    subtitle = catalogResources.getString(R.string.action_media_controls_sub),
                    category = catalogResources.getString(R.string.action_category_system),
                    icon = Icons.Default.PlayCircleOutline,
                    onSelect = {
                        latestNavigate(ActionPickerDestination.Media)
                    },
                ),
                ActionCatalogEntry(
                    key = "send_notification",
                    title = catalogResources.getString(R.string.action_send_notification),
                    subtitle = catalogResources.getString(R.string.action_send_notification_sub),
                    category = catalogResources.getString(R.string.action_category_system),
                    icon = Icons.Default.NotificationAdd,
                    onSelect = {
                        latestAdd(
                            listOf(
                                TaskAction.SendNotification(
                                    title = catalogResources.getString(R.string.task_notification_default),
                                    text = catalogResources.getString(R.string.task_shortcut_executed),
                                ),
                            ),
                        )
                    },
                ),
                ActionCatalogEntry(
                    key = "run_shortcut",
                    title = catalogResources.getString(R.string.action_run_shortcut),
                    subtitle = catalogResources.getString(R.string.action_run_shortcut_sub),
                    category = catalogResources.getString(R.string.action_category_flow),
                    icon = Icons.Default.PlayCircleOutline,
                    onSelect = {
                        latestAdd(listOf(TaskAction.RunShortcut()))
                    },
                ),
                ActionCatalogEntry(
                    key = "stop_shortcut",
                    title = catalogResources.getString(R.string.action_stop_shortcut),
                    subtitle = catalogResources.getString(R.string.action_stop_shortcut_sub),
                    category = catalogResources.getString(R.string.action_category_flow),
                    icon = Icons.Default.StopCircle,
                    onSelect = {
                        latestAdd(listOf(TaskAction.StopShortcut))
                    },
                ),
                ActionCatalogEntry(
                    key = "vibrate",
                    title = catalogResources.getString(R.string.action_vibrate),
                    subtitle = catalogResources.getString(R.string.action_vibrate_sub),
                    category = catalogResources.getString(R.string.action_category_system),
                    icon = Icons.Default.Vibration,
                    onSelect = {
                        latestAdd(listOf(TaskAction.Vibrate()))
                    },
                ),
                ActionCatalogEntry(
                    key = "open_link",
                    title = catalogResources.getString(R.string.action_open_link),
                    subtitle = catalogResources.getString(R.string.action_open_link_sub),
                    category = catalogResources.getString(R.string.action_category_system),
                    icon = Icons.Default.Language,
                    onSelect = {
                        latestAdd(listOf(TaskAction.OpenLink()))
                    },
                ),
                ActionCatalogEntry(
                    key = "lock_device",
                    title = catalogResources.getString(R.string.action_lock_device),
                    subtitle = catalogResources.getString(R.string.action_lock_device_sub),
                    category = catalogResources.getString(R.string.action_category_system),
                    icon = Icons.Default.Lock,
                    onSelect = {
                        latestAdd(listOf(TaskAction.LockDevice))
                    },
                ),
            )
        }

    val filteredCatalog =
        remember(addActionSearchQuery, allCatalogActions) {
            allCatalogActions.filter {
                matchesActionCatalogSearch(addActionSearchQuery, it.title, it.subtitle, it.category)
            }
        }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetNestedScroll =
        remember {
            object : NestedScrollConnection {
                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset = available.copy(x = 0f)

                override suspend fun onPostFling(
                    consumed: Velocity,
                    available: Velocity,
                ): Velocity = available.copy(x = 0f)
            }
        }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.88f)
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TextField(
                value = addActionSearchQuery,
                onValueChange = { addActionSearchQuery = it },
                placeholder = { Text(stringResource(R.string.task_search_actions)) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (addActionSearchQuery.isNotEmpty()) {
                        IconButton(onClick = { addActionSearchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_clear))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                colors =
                    TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent,
                    ),
                modifier = Modifier.fillMaxWidth(),
            )

            val actionListState = rememberLazyListState()
            val actionListScrolled by remember {
                derivedStateOf {
                    actionListState.firstVisibleItemIndex > 0 || actionListState.firstVisibleItemScrollOffset > 6
                }
            }

            ProgressiveTopBlurBox(
                isScrolled = actionListScrolled,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .weight(1f),
            ) {
                LazyColumn(
                    state = actionListState,
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .nestedScroll(sheetNestedScroll),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (filteredCatalog.isEmpty()) {
                        item(key = "empty") {
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 32.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = stringResource(R.string.task_no_matching_actions),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        itemsIndexed(
                            items = filteredCatalog,
                            key = { _, entry -> entry.key },
                        ) { idx, entry ->
                            val pos =
                                when {
                                    filteredCatalog.size == 1 -> GroupPosition.SINGLE
                                    idx == 0 -> GroupPosition.TOP
                                    idx == filteredCatalog.lastIndex -> GroupPosition.BOTTOM
                                    else -> GroupPosition.MIDDLE
                                }
                            ActionBlockRow(
                                title = entry.title,
                                icon = entry.icon,
                                position = pos,
                                onClick = entry.onSelect,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActionOptionsSheet(
    destination: ActionPickerDestination.Options,
    onAdd: (List<TaskAction>) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val title =
                when (destination) {
                    ActionPickerDestination.Ringer -> stringResource(R.string.task_ringer_action)
                    ActionPickerDestination.Media -> stringResource(R.string.task_media_action)
                    is ActionPickerDestination.Toggle -> destination.family.title
                }
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            destination.options().forEach { option ->
                ActionOptionButton(option.label ?: option.action.getDisplayName(context)) {
                    onAdd(listOf(option.action))
                }
            }
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    }
}

@Composable
private fun ActionBlockRow(
    title: String,
    icon: ImageVector,
    position: GroupPosition = GroupPosition.SINGLE,
    onClick: () -> Unit,
) {
    val shape = getGroupedShape(position)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .clickable(onClick = onClick),
    ) {
        ListItem(
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            headlineContent = {
                Text(
                    text = title,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                )
            },
            leadingContent = {
                CookieIconBox(
                    icon = icon,
                    contentDescription = title,
                )
            },
            trailingContent = {
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(20.dp),
                )
            },
        )
    }
}

@Composable
private fun ActionOptionButton(
    label: String,
    onClick: () -> Unit,
) {
    FilledTonalButton(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        modifier =
            Modifier
                .fillMaxWidth()
                .height(48.dp),
    ) {
        Text(text = label, fontWeight = FontWeight.SemiBold)
    }
}
