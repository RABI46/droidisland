package com.droidisland.app.tasks

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.droidisland.app.R
import com.droidisland.app.island.M3CloverShape
import com.droidisland.app.theme.CleanSwitch
import com.droidisland.app.ui.components.CookieIconBox
import com.droidisland.app.ui.components.GroupPosition
import com.droidisland.app.ui.components.ProgressiveTopBlurBox
import com.droidisland.app.ui.components.SettingsCardItem
import com.droidisland.app.ui.components.getGroupedShape
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskEditorScreen(
    initialShortcut: TaskShortcut?,
    onSave: (TaskShortcut) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()
    var name by remember { mutableStateOf(initialShortcut?.name ?: "") }
    var selectedIconName by remember { mutableStateOf(initialShortcut?.iconName ?: "Bolt") }
    var showInBubble by remember { mutableStateOf(initialShortcut?.showInBubble ?: true) }
    var showInDroidbar by remember { mutableStateOf(initialShortcut?.showInDroidbar ?: false) }
    var automationEnabled by remember { mutableStateOf(initialShortcut?.automationEnabled ?: true) }
    var triggers by remember { mutableStateOf(initialShortcut?.triggers ?: emptyList()) }
    var actions by remember { mutableStateOf(initialShortcut?.actions ?: emptyList()) }

    var simulating by remember { mutableStateOf(false) }
    if (simulating) SimulationDialog(actions, triggers) { simulating = false }

    var showIconPicker by remember { mutableStateOf(false) }
    var showAddTriggerSheet by remember { mutableStateOf(false) }
    var actionPicker by remember { mutableStateOf<ActionPickerDestination?>(null) }

    BackHandler {
        when {
            showIconPicker -> showIconPicker = false
            showAddTriggerSheet -> showAddTriggerSheet = false
            actionPicker != null -> actionPicker = null
            else -> onBack()
        }
    }

    val repeatStructure = remember(actions) { RepeatStructure.analyze(actions) }
    val nestingDepths = repeatStructure.nestingDepths

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                title = {
                    Text(
                        text = if (initialShortcut == null) "New Shortcut" else "Edit Shortcut",
                        fontWeight = FontWeight.Bold,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { simulating = true }, enabled = actions.isNotEmpty()) {
                        Icon(Icons.Default.Preview, contentDescription = stringResource(R.string.simulate_title))
                    }
                    val canSave = name.isNotBlank() && actions.isNotEmpty() && repeatStructure.isValid
                    val saveBtnContainer by animateColorAsState(
                        targetValue = if (canSave) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                        animationSpec = tween(180),
                        label = "saveBtnContainer",
                    )
                    Button(
                        onClick = {
                            if (canSave) {
                                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                onSave(
                                    TaskShortcut(
                                        id =
                                            initialShortcut?.id ?: java.util.UUID
                                                .randomUUID()
                                                .toString(),
                                        name = name.trim(),
                                        iconName = selectedIconName,
                                        showInBubble = showInBubble,
                                        showInDroidbar = showInDroidbar,
                                        automationEnabled = automationEnabled,
                                        triggers = triggers,
                                        actions = actions,
                                    ),
                                )
                            }
                        },
                        enabled = canSave,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 0.dp),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = saveBtnContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            ),
                        modifier =
                            Modifier
                                .padding(end = 12.dp)
                                .height(36.dp),
                    ) {
                        Text(stringResource(R.string.action_save), fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                    }
                },
            )
        },
    ) { innerPadding ->
        val editorListState = rememberLazyListState()
        val editorIsScrolled by remember {
            derivedStateOf {
                editorListState.firstVisibleItemIndex > 0 || editorListState.firstVisibleItemScrollOffset > 6
            }
        }
        ProgressiveTopBlurBox(
            isScrolled = editorIsScrolled,
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
        ) {
            LazyColumn(
                state = editorListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // 1. Icon & Name Row
                item {
                    val iconPop = remember { Animatable(1f) }
                    LaunchedEffect(selectedIconName) {
                        iconPop.snapTo(0.84f)
                        iconPop.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(dampingRatio = 0.52f, stiffness = 480f),
                        )
                    }
                    SettingsCardItem(position = GroupPosition.SINGLE) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Surface(
                                modifier =
                                    Modifier
                                        .size(56.dp)
                                        .graphicsLayer {
                                            scaleX = iconPop.value
                                            scaleY = iconPop.value
                                        }.clip(M3CloverShape)
                                        .clickable {
                                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                            showIconPicker = true
                                        },
                                shape = M3CloverShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.primary,
                            ) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = TaskIcons.getIcon(selectedIconName),
                                        contentDescription = stringResource(R.string.cd_pick_icon),
                                        modifier = Modifier.size(26.dp),
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = name,
                                onValueChange = { name = it },
                                label = { Text(stringResource(R.string.task_shortcut_name)) },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors =
                                    OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                        unfocusedBorderColor = Color.Transparent,
                                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    ),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                // 2. Droidisland & Droidbar toggles
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        SettingsCardItem(position = GroupPosition.TOP, isActive = showInBubble) {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                headlineContent = {
                                    Text(
                                        stringResource(R.string.task_show_in_droidisland),
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                },
                                leadingContent = {
                                    CookieIconBox(
                                        icon = Icons.Default.Widgets,
                                        isChecked = showInBubble,
                                    )
                                },
                                trailingContent = {
                                    CleanSwitch(
                                        checked = showInBubble,
                                        onCheckedChange = { showInBubble = it },
                                    )
                                },
                            )
                        }

                        SettingsCardItem(position = GroupPosition.BOTTOM, isActive = showInDroidbar) {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                headlineContent = { Text(stringResource(R.string.task_add_to_droidbar), fontWeight = FontWeight.SemiBold) },
                                leadingContent = {
                                    CookieIconBox(
                                        icon = Icons.Default.VerticalSplit,
                                        isChecked = showInDroidbar,
                                    )
                                },
                                trailingContent = {
                                    CleanSwitch(
                                        checked = showInDroidbar,
                                        onCheckedChange = { showInDroidbar = it },
                                    )
                                },
                            )
                        }
                    }
                }

                // 3. Automations & Triggers Section Header
                item {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.task_automations),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = "${triggers.size}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                        if (triggers.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = if (automationEnabled) "Active" else "Paused",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (automationEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                CleanSwitch(
                                    checked = automationEnabled,
                                    onCheckedChange = { automationEnabled = it },
                                )
                            }
                        }
                    }
                }

                // 4. Triggers List + "Add Automation Trigger" Item
                item {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .animateContentSize(animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f)),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        triggers.forEachIndexed { idx, trigger ->
                            val pos = if (idx == 0) GroupPosition.TOP else GroupPosition.MIDDLE
                            SettingsCardItem(position = pos) {
                                ListItem(
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                    headlineContent = {
                                        Text(
                                            text = trigger.getDisplayName(context),
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp,
                                        )
                                    },
                                    supportingContent = {
                                        val sub =
                                            when (trigger) {
                                                is TaskTrigger.TimeSchedule -> stringResource(R.string.task_trigger_recurring)
                                                is TaskTrigger.SpecificDate -> stringResource(R.string.task_trigger_one_time)
                                                is TaskTrigger.DeviceEvent -> stringResource(trigger.eventType.descriptionRes)
                                            }
                                        Text(
                                            text = sub,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    },
                                    leadingContent = {
                                        CookieIconBox(icon = trigger.getIcon(), isChecked = true)
                                    },
                                    trailingContent = {
                                        IconButton(
                                            onClick = {
                                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                                triggers = triggers.filterIndexed { i, _ -> i != idx }
                                            },
                                            modifier = Modifier.size(30.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = stringResource(R.string.cd_remove_trigger),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    },
                                )
                            }
                        }

                        val addTriggerPos = if (triggers.isEmpty()) GroupPosition.SINGLE else GroupPosition.BOTTOM
                        SettingsCardItem(
                            position = addTriggerPos,
                            isActive = true,
                            modifier =
                                Modifier.clickable {
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    showAddTriggerSheet = true
                                },
                        ) {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                headlineContent = {
                                    Text(
                                        text = stringResource(R.string.task_add_automation),
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.5.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                },
                                leadingContent = {
                                    CookieIconBox(icon = Icons.Default.AutoAwesome, isChecked = true)
                                },
                                trailingContent = {
                                    Icon(
                                        imageVector = Icons.Default.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                                        modifier = Modifier.size(20.dp),
                                    )
                                },
                            )
                        }
                    }
                }

                // 5. Actions Section Header
                item {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.task_actions),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = "${actions.size}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }

                if (!repeatStructure.isValid) {
                    item {
                        Text(
                            text = stringResource(R.string.task_repeat_invalid),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }

                // 6. Chained Action Blocks List + Integrated "Add Action" List Item
                item {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .animateContentSize(animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f)),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        actions.forEachIndexed { index, action ->
                            val depth = nestingDepths.getOrElse(index) { 0 }
                            val isRepeatBoundary = action is TaskAction.RepeatStart || action is TaskAction.RepeatEnd
                            val position =
                                when {
                                    index == 0 -> GroupPosition.TOP
                                    else -> GroupPosition.MIDDLE
                                }
                            val cardShape = getGroupedShape(position)
                            val cardBg =
                                if (isRepeatBoundary) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                }

                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(start = (depth * 14).coerceAtMost(42).dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (depth > 0) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .width(3.dp)
                                                .height(44.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                }

                                Surface(
                                    shape = cardShape,
                                    color = cardBg,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        ListItem(
                                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                            headlineContent = {
                                                Text(
                                                    text = action.getDisplayName(context),
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 15.sp,
                                                )
                                            },
                                            leadingContent = {
                                                CookieIconBox(icon = action.getIcon(), isChecked = isRepeatBoundary)
                                            },
                                            trailingContent = {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    IconButton(
                                                        onClick = {
                                                            if (index > 0) {
                                                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                                                val m = actions.toMutableList()
                                                                val tmp = m[index - 1]
                                                                m[index - 1] = m[index]
                                                                m[index] = tmp
                                                                actions = m
                                                            }
                                                        },
                                                        enabled = index > 0,
                                                        modifier = Modifier.size(28.dp),
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.KeyboardArrowUp,
                                                            contentDescription = stringResource(R.string.cd_move_up),
                                                            tint =
                                                                if (index >
                                                                    0
                                                                ) {
                                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                                } else {
                                                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
                                                                },
                                                            modifier = Modifier.size(18.dp),
                                                        )
                                                    }
                                                    IconButton(
                                                        onClick = {
                                                            if (index < actions.lastIndex) {
                                                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                                                val m = actions.toMutableList()
                                                                val tmp = m[index + 1]
                                                                m[index + 1] = m[index]
                                                                m[index] = tmp
                                                                actions = m
                                                            }
                                                        },
                                                        enabled = index < actions.lastIndex,
                                                        modifier = Modifier.size(28.dp),
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.KeyboardArrowDown,
                                                            contentDescription = stringResource(R.string.cd_move_down),
                                                            tint =
                                                                if (index <
                                                                    actions.lastIndex
                                                                ) {
                                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                                } else {
                                                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
                                                                },
                                                            modifier = Modifier.size(18.dp),
                                                        )
                                                    }
                                                    IconButton(
                                                        onClick = {
                                                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                                            actions = actions.removeRepeatAwareAction(index, repeatStructure)
                                                        },
                                                        modifier = Modifier.size(30.dp),
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Close,
                                                            contentDescription = stringResource(R.string.cd_remove),
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                                            modifier = Modifier.size(18.dp),
                                                        )
                                                    }
                                                }
                                            },
                                        )

                                        if (action is TaskAction.SetVariable || action is TaskAction.AddToVariable) {
                                            VariableWriteEditor(
                                                action = action,
                                                onChange = { updated ->
                                                    actions = actions.replaceActionAt(index, updated)
                                                },
                                            )
                                        }

                                        // Inline customization for MathOperation
                                        if (action is TaskAction.MathOperation) {
                                            Column(
                                                modifier =
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    OutlinedTextField(
                                                        value = action.targetVar,
                                                        onValueChange = { v ->
                                                            actions = actions.replaceActionAt(index, action.copy(targetVar = v))
                                                        },
                                                        label = { Text(stringResource(R.string.task_save_to_variable), fontSize = 11.sp) },
                                                        singleLine = true,
                                                        shape = RoundedCornerShape(12.dp),
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    FilterChip(
                                                        selected = action.targetScope == VariableScope.GLOBAL,
                                                        onClick = {
                                                            val nextScope =
                                                                if (action.targetScope ==
                                                                    VariableScope.GLOBAL
                                                                ) {
                                                                    VariableScope.LOCAL
                                                                } else {
                                                                    VariableScope.GLOBAL
                                                                }
                                                            actions = actions.replaceActionAt(index, action.copy(targetScope = nextScope))
                                                        },
                                                        label = {
                                                            Text(
                                                                if (action.targetScope ==
                                                                    VariableScope.GLOBAL
                                                                ) {
                                                                    "Global"
                                                                } else {
                                                                    "Local"
                                                                },
                                                            )
                                                        },
                                                    )
                                                }

                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    MathOperator.entries.forEach { op ->
                                                        val isSelected = action.operator == op
                                                        Surface(
                                                            shape = RoundedCornerShape(10.dp),
                                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                                                            contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                            modifier =
                                                                Modifier
                                                                    .weight(1f)
                                                                    .height(36.dp)
                                                                    .clip(RoundedCornerShape(10.dp))
                                                                    .clickable {
                                                                        actions = actions.replaceActionAt(index, action.copy(operator = op))
                                                                    },
                                                        ) {
                                                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                                Text(op.symbol, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                                            }
                                                        }
                                                    }
                                                }

                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                ) {
                                                    OutlinedTextField(
                                                        value = action.leftOperand,
                                                        onValueChange = { v ->
                                                            actions = actions.replaceActionAt(index, action.copy(leftOperand = v))
                                                        },
                                                        label = { Text(stringResource(R.string.task_first_value), fontSize = 11.sp) },
                                                        singleLine = true,
                                                        shape = RoundedCornerShape(12.dp),
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    OutlinedTextField(
                                                        value = action.rightOperand,
                                                        onValueChange = { v ->
                                                            actions = actions.replaceActionAt(index, action.copy(rightOperand = v))
                                                        },
                                                        label = { Text(stringResource(R.string.task_second_value), fontSize = 11.sp) },
                                                        singleLine = true,
                                                        shape = RoundedCornerShape(12.dp),
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                }
                                            }
                                        }

                                        // Inline customization for RepeatStart
                                        if (action is TaskAction.RepeatStart) {
                                            Column(
                                                modifier =
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                OutlinedTextField(
                                                    value = action.countExpression,
                                                    onValueChange = { v ->
                                                        actions = actions.replaceActionAt(index, action.copy(countExpression = v))
                                                    },
                                                    label = { Text(stringResource(R.string.task_repeat_count), fontSize = 11.sp) },
                                                    singleLine = true,
                                                    shape = RoundedCornerShape(12.dp),
                                                    modifier = Modifier.fillMaxWidth(),
                                                )
                                                Text(
                                                    text = stringResource(R.string.task_repeat_help),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontSize = 11.sp,
                                                )
                                            }
                                        }

                                        // Inline customization for LiveProgressNotification
                                        if (action is TaskAction.LiveProgressNotification) {
                                            Column(
                                                modifier =
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                ) {
                                                    OutlinedTextField(
                                                        value = action.title,
                                                        onValueChange = { v ->
                                                            actions = actions.replaceActionAt(index, action.copy(title = v))
                                                        },
                                                        label = { Text(stringResource(R.string.task_title_var), fontSize = 11.sp) },
                                                        singleLine = true,
                                                        shape = RoundedCornerShape(12.dp),
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    OutlinedTextField(
                                                        value = action.text,
                                                        onValueChange = { v ->
                                                            actions = actions.replaceActionAt(index, action.copy(text = v))
                                                        },
                                                        label = { Text(stringResource(R.string.task_subtitle_example), fontSize = 11.sp) },
                                                        singleLine = true,
                                                        shape = RoundedCornerShape(12.dp),
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                }
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                ) {
                                                    OutlinedTextField(
                                                        value = action.currentValue,
                                                        onValueChange = { v ->
                                                            actions = actions.replaceActionAt(index, action.copy(currentValue = v))
                                                        },
                                                        label = { Text(stringResource(R.string.task_progress_value), fontSize = 11.sp) },
                                                        singleLine = true,
                                                        shape = RoundedCornerShape(12.dp),
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    OutlinedTextField(
                                                        value = action.maxValue,
                                                        onValueChange = { v ->
                                                            actions = actions.replaceActionAt(index, action.copy(maxValue = v))
                                                        },
                                                        label = { Text(stringResource(R.string.task_max_value), fontSize = 11.sp) },
                                                        singleLine = true,
                                                        shape = RoundedCornerShape(12.dp),
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                }
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    OutlinedTextField(
                                                        value = action.notificationId,
                                                        onValueChange = { v ->
                                                            actions = actions.replaceActionAt(index, action.copy(notificationId = v))
                                                        },
                                                        label = { Text(stringResource(R.string.task_progress_tag), fontSize = 11.sp) },
                                                        singleLine = true,
                                                        shape = RoundedCornerShape(12.dp),
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    FilterChip(
                                                        selected = action.dismissWhenComplete,
                                                        onClick = {
                                                            actions =
                                                                actions.replaceActionAt(
                                                                    index,
                                                                    action.copy(dismissWhenComplete = !action.dismissWhenComplete),
                                                                )
                                                        },
                                                        label = { Text(stringResource(R.string.task_auto_dismiss), fontSize = 11.sp) },
                                                    )
                                                }
                                            }
                                        }

                                        // Inline customization for RemoveNotification
                                        if (action is TaskAction.RemoveNotification) {
                                            Column(
                                                modifier =
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    OutlinedTextField(
                                                        value = action.targetTagOrTitle,
                                                        onValueChange = { v ->
                                                            actions = actions.replaceActionAt(index, action.copy(targetTagOrTitle = v))
                                                        },
                                                        enabled = !action.removeAll,
                                                        label = { Text(stringResource(R.string.task_progress_tag_hint), fontSize = 11.sp) },
                                                        singleLine = true,
                                                        shape = RoundedCornerShape(12.dp),
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    FilterChip(
                                                        selected = action.removeAll,
                                                        onClick = {
                                                            actions = actions.replaceActionAt(index, action.copy(removeAll = !action.removeAll))
                                                        },
                                                        label = { Text(stringResource(R.string.task_all), fontSize = 11.sp) },
                                                    )
                                                }
                                                Text(
                                                    text = stringResource(R.string.task_remove_notif_help),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontSize = 11.sp,
                                                )
                                            }
                                        }

                                        // Inline customization for RunShortcut
                                        if (action is TaskAction.RunShortcut) {
                                            val availableShortcuts by TasksRepository.getInstance(context).shortcuts.collectAsState()
                                            val selectableShortcuts = availableShortcuts.filter { it.id != initialShortcut?.id }
                                            Column(
                                                modifier =
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.task_shortcut_to_run),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                if (selectableShortcuts.isEmpty()) {
                                                    Text(
                                                        text = stringResource(R.string.task_no_other_shortcuts),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                } else {
                                                    Row(
                                                        modifier =
                                                            Modifier
                                                                .fillMaxWidth()
                                                                .horizontalScroll(rememberScrollState()),
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    ) {
                                                        selectableShortcuts.forEach { target ->
                                                            FilterChip(
                                                                selected = action.shortcutId == target.id,
                                                                onClick = {
                                                                    actions =
                                                                        actions.replaceActionAt(
                                                                            index,
                                                                            action.copy(
                                                                                shortcutId = target.id,
                                                                                shortcutName = target.name,
                                                                            ),
                                                                        )
                                                                },
                                                                label = { Text(target.name) },
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        // Inline customization for Vibrate
                                        if (action is TaskAction.Vibrate) {
                                            Column(
                                                modifier =
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                ) {
                                                    Text(
                                                        stringResource(R.string.task_duration),
                                                        style = MaterialTheme.typography.labelMedium,
                                                    )
                                                    Text(
                                                        "${action.durationMs} ms",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.primary,
                                                    )
                                                }
                                                Slider(
                                                    value = action.durationMs.toFloat(),
                                                    onValueChange = { v ->
                                                        val snapped = ((v / 10f).roundToInt() * 10).coerceIn(20, 2000)
                                                        actions = actions.replaceActionAt(index, action.copy(durationMs = snapped))
                                                    },
                                                    valueRange = 20f..2000f,
                                                    modifier = Modifier.height(28.dp),
                                                )
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                ) {
                                                    Text(
                                                        stringResource(R.string.task_intensity),
                                                        style = MaterialTheme.typography.labelMedium,
                                                    )
                                                    Text(
                                                        "${(action.intensity * 100 / 255).coerceIn(1, 100)}%",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.primary,
                                                    )
                                                }
                                                Slider(
                                                    value = action.intensity.toFloat(),
                                                    onValueChange = { v ->
                                                        actions =
                                                            actions.replaceActionAt(
                                                                index,
                                                                action.copy(intensity = v.roundToInt().coerceIn(1, 255)),
                                                            )
                                                    },
                                                    valueRange = 1f..255f,
                                                    modifier = Modifier.height(28.dp),
                                                )
                                            }
                                        }

                                        // Inline customization for OpenLink
                                        if (action is TaskAction.OpenLink) {
                                            OutlinedTextField(
                                                value = action.url,
                                                onValueChange = { newUrl ->
                                                    actions = actions.replaceActionAt(index, action.copy(url = newUrl))
                                                },
                                                label = { Text(stringResource(R.string.task_url), fontSize = 12.sp) },
                                                placeholder = { Text(stringResource(R.string.task_url_placeholder)) },
                                                singleLine = true,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier =
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                                            )
                                        }

                                        // Inline customization for WaitBlock
                                        if (action is TaskAction.WaitBlock) {
                                            Row(
                                                modifier =
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                OutlinedTextField(
                                                    value = action.durationValue,
                                                    onValueChange = { v ->
                                                        actions = actions.replaceActionAt(index, action.copy(durationValue = v))
                                                    },
                                                    label = { Text(stringResource(R.string.task_duration_var), fontSize = 11.sp) },
                                                    singleLine = true,
                                                    shape = RoundedCornerShape(12.dp),
                                                    modifier = Modifier.weight(1f),
                                                )
                                                FilterChip(
                                                    selected = !action.isMilliseconds,
                                                    onClick = {
                                                        actions = actions.replaceActionAt(index, action.copy(isMilliseconds = false))
                                                    },
                                                    label = { Text(stringResource(R.string.task_unit_sec)) },
                                                )
                                                FilterChip(
                                                    selected = action.isMilliseconds,
                                                    onClick = {
                                                        actions = actions.replaceActionAt(index, action.copy(isMilliseconds = true))
                                                    },
                                                    label = { Text(stringResource(R.string.task_unit_ms)) },
                                                )
                                            }
                                        }

                                        // Inline customization for Send Notification
                                        if (action is TaskAction.SendNotification) {
                                            Column(
                                                modifier =
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                OutlinedTextField(
                                                    value = action.title,
                                                    onValueChange = { newTitle ->
                                                        actions = actions.replaceActionAt(index, action.copy(title = newTitle))
                                                    },
                                                    label = { Text(stringResource(R.string.task_notification_title), fontSize = 12.sp) },
                                                    singleLine = true,
                                                    shape = RoundedCornerShape(12.dp),
                                                    modifier = Modifier.fillMaxWidth(),
                                                )
                                                OutlinedTextField(
                                                    value = action.text,
                                                    onValueChange = { newText ->
                                                        actions = actions.replaceActionAt(index, action.copy(text = newText))
                                                    },
                                                    label = { Text(stringResource(R.string.task_notification_text), fontSize = 12.sp) },
                                                    singleLine = true,
                                                    shape = RoundedCornerShape(12.dp),
                                                    modifier = Modifier.fillMaxWidth(),
                                                )
                                            }
                                        }

                                        // Brightness and volume use the same percentage editor.
                                        if (action is TaskAction.SetBrightness) {
                                            TaskActionLevelSlider(
                                                level = action.level,
                                                onLevelChange = { level ->
                                                    actions = actions.replaceActionAt(index, TaskAction.SetBrightness(level))
                                                },
                                            )
                                        }

                                        if (action is TaskAction.SetVolume) {
                                            TaskActionLevelSlider(
                                                level = action.level,
                                                onLevelChange = { level ->
                                                    actions = actions.replaceActionAt(index, TaskAction.SetVolume(level))
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // "Add Action" item as part of the grouped list
                        val addPosition = if (actions.isEmpty()) GroupPosition.SINGLE else GroupPosition.BOTTOM
                        SettingsCardItem(
                            position = addPosition,
                            isActive = true,
                            modifier =
                                Modifier.clickable {
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    actionPicker = ActionPickerDestination.Catalog
                                },
                        ) {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                headlineContent = {
                                    Text(
                                        text = stringResource(R.string.task_add_action),
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 15.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                },
                                leadingContent = {
                                    CookieIconBox(icon = Icons.Default.Add, isChecked = true)
                                },
                                trailingContent = {
                                    Icon(
                                        imageVector = Icons.Default.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                                        modifier = Modifier.size(20.dp),
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    // Modal Bottom Sheet for Adding Automation Trigger (Time, Date, or Device Event)
    if (showAddTriggerSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var selectedTab by remember { mutableIntStateOf(0) } // 0 = Time & Days, 1 = Specific Date, 2 = Device Event

        val nowCal = remember { Calendar.getInstance() }
        var schedHour by remember { mutableIntStateOf(8) }
        var schedMinute by remember { mutableIntStateOf(0) }
        var selectedDays by remember { mutableStateOf(setOf(1, 2, 3, 4, 5, 6, 7)) }

        var specYear by remember { mutableIntStateOf(nowCal.get(Calendar.YEAR)) }
        var specMonth by remember { mutableIntStateOf(nowCal.get(Calendar.MONTH) + 1) }
        var specDay by remember { mutableIntStateOf(nowCal.get(Calendar.DAY_OF_MONTH)) }
        var specHour by remember { mutableIntStateOf(9) }
        var specMinute by remember { mutableIntStateOf(0) }

        var selectedEventType by remember { mutableStateOf(DeviceEventType.WIFI_CONNECTED) }
        var batteryThreshold by remember { mutableFloatStateOf(20f) }

        ModalBottomSheet(
            onDismissRequest = { showAddTriggerSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = stringResource(R.string.task_add_task_automation),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )

                // 3-Way Tab Selector: Time Schedule / Date / Device Event
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val tabs =
                        listOf(
                            Triple(0, "Time & Days", Icons.Default.Schedule),
                            Triple(1, "Date", Icons.Default.Event),
                            Triple(2, "Device Event", Icons.Default.Sensors),
                        )
                    tabs.forEach { (idx, label, icon) ->
                        val isSel = selectedTab == idx
                        FilterChip(
                            selected = isSel,
                            onClick = { selectedTab = idx },
                            label = { Text(label, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1) },
                            leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                when (selectedTab) {
                    0 -> {
                        // Recurring Time + Selected Days of Week
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column {
                                        Text(stringResource(R.string.task_trigger_time), fontWeight = FontWeight.SemiBold)
                                        Text(
                                            String.format(Locale.US, "%02d:%02d", schedHour, schedMinute),
                                            fontSize = 26.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            TimePickerDialog(
                                                context,
                                                { _, h, m ->
                                                    schedHour = h
                                                    schedMinute = m
                                                },
                                                schedHour,
                                                schedMinute,
                                                true,
                                            ).show()
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                    ) {
                                        Icon(Icons.Default.AccessTime, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.task_pick_time), fontWeight = FontWeight.Bold)
                                    }
                                }

                                HorizontalDivider()

                                Text(
                                    stringResource(R.string.task_active_days),
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.bodyMedium,
                                )

                                val days =
                                    listOf(
                                        1 to "M",
                                        2 to "T",
                                        3 to "W",
                                        4 to "T",
                                        5 to "F",
                                        6 to "S",
                                        7 to "S",
                                    )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    days.forEach { (dayNum, shortLabel) ->
                                        val isChosen = selectedDays.contains(dayNum)
                                        Surface(
                                            shape = CircleShape,
                                            color = if (isChosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                                            contentColor = if (isChosen) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier =
                                                Modifier
                                                    .size(40.dp)
                                                    .clip(CircleShape)
                                                    .clickable {
                                                        selectedDays =
                                                            if (isChosen && selectedDays.size > 1) {
                                                                selectedDays - dayNum
                                                            } else {
                                                                selectedDays + dayNum
                                                            }
                                                    },
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(shortLabel, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    AssistChip(
                                        onClick = { selectedDays = setOf(1, 2, 3, 4, 5, 6, 7) },
                                        label = { Text(stringResource(R.string.task_every_day), fontSize = 11.sp) },
                                    )
                                    AssistChip(
                                        onClick = { selectedDays = setOf(1, 2, 3, 4, 5) },
                                        label = { Text(stringResource(R.string.task_weekdays), fontSize = 11.sp) },
                                    )
                                    AssistChip(
                                        onClick = { selectedDays = setOf(6, 7) },
                                        label = { Text(stringResource(R.string.task_weekends), fontSize = 11.sp) },
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            OutlinedButton(
                                onClick = { showAddTriggerSheet = false },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text(stringResource(R.string.action_cancel))
                            }
                            Button(
                                onClick = {
                                    triggers = triggers +
                                        TaskTrigger.TimeSchedule(
                                            hour = schedHour,
                                            minute = schedMinute,
                                            daysOfWeek = selectedDays,
                                        )
                                    showAddTriggerSheet = false
                                },
                                modifier = Modifier.weight(1.4f),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text(stringResource(R.string.task_add_time_schedule), fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    1 -> {
                        // Specific Date & Time
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column {
                                        Text(stringResource(R.string.task_date), fontWeight = FontWeight.SemiBold)
                                        Text(
                                            String.format(Locale.US, "%04d-%02d-%02d", specYear, specMonth, specDay),
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            DatePickerDialog(
                                                context,
                                                { _, y, m, d ->
                                                    specYear = y
                                                    specMonth = m + 1
                                                    specDay = d
                                                },
                                                specYear,
                                                specMonth - 1,
                                                specDay,
                                            ).show()
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                    ) {
                                        Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.task_pick_date), fontWeight = FontWeight.Bold)
                                    }
                                }

                                HorizontalDivider()

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column {
                                        Text(stringResource(R.string.task_time), fontWeight = FontWeight.SemiBold)
                                        Text(
                                            String.format(Locale.US, "%02d:%02d", specHour, specMinute),
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            TimePickerDialog(
                                                context,
                                                { _, h, m ->
                                                    specHour = h
                                                    specMinute = m
                                                },
                                                specHour,
                                                specMinute,
                                                true,
                                            ).show()
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                    ) {
                                        Icon(Icons.Default.AccessTime, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.task_pick_time), fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            OutlinedButton(
                                onClick = { showAddTriggerSheet = false },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text(stringResource(R.string.action_cancel))
                            }
                            Button(
                                onClick = {
                                    triggers = triggers +
                                        TaskTrigger.SpecificDate(
                                            year = specYear,
                                            month = specMonth,
                                            dayOfMonth = specDay,
                                            hour = specHour,
                                            minute = specMinute,
                                        )
                                    showAddTriggerSheet = false
                                },
                                modifier = Modifier.weight(1.4f),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text(stringResource(R.string.task_add_date_trigger), fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    else -> {
                        // Device Event
                        val allEvents = DeviceEventType.entries
                        LazyColumn(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 320.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            itemsIndexed(allEvents) { idx, ev ->
                                val pos =
                                    when {
                                        idx == 0 -> GroupPosition.TOP
                                        idx == allEvents.lastIndex -> GroupPosition.BOTTOM
                                        else -> GroupPosition.MIDDLE
                                    }
                                val shape = getGroupedShape(pos)
                                val isSel = selectedEventType == ev
                                Surface(
                                    shape = shape,
                                    color = if (isSel) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(shape)
                                            .clickable { selectedEventType = ev },
                                ) {
                                    ListItem(
                                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                        headlineContent = {
                                            Text(
                                                stringResource(ev.displayNameRes),
                                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.SemiBold,
                                                fontSize = 14.sp,
                                            )
                                        },
                                        supportingContent = {
                                            Text(stringResource(ev.descriptionRes), fontSize = 12.sp)
                                        },
                                        trailingContent = {
                                            RadioButton(
                                                selected = isSel,
                                                onClick = { selectedEventType = ev },
                                            )
                                        },
                                    )
                                }
                            }
                        }

                        if (selectedEventType.requiresBatteryThreshold) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            stringResource(R.string.task_battery_threshold),
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp,
                                        )
                                        Text(
                                            "${batteryThreshold.roundToInt()}%",
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    Slider(
                                        value = batteryThreshold,
                                        onValueChange = { batteryThreshold = it },
                                        valueRange = 5f..100f,
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            OutlinedButton(
                                onClick = { showAddTriggerSheet = false },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text(stringResource(R.string.action_cancel))
                            }
                            Button(
                                onClick = {
                                    triggers = triggers +
                                        TaskTrigger.DeviceEvent(
                                            eventType = selectedEventType,
                                            batteryThreshold = batteryThreshold.roundToInt().coerceIn(1, 100),
                                        )
                                    showAddTriggerSheet = false
                                },
                                modifier = Modifier.weight(1.4f),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text(stringResource(R.string.task_add_event_trigger), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    // Modal Bottom Sheet Icon Picker (converted from AlertDialog)
    if (showIconPicker) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showIconPicker = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = stringResource(R.string.task_choose_icon),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Box(modifier = Modifier.fillMaxWidth().height(340.dp)) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(5),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(TaskIcons.icons) { (iconName, vector) ->
                            val isSelected = iconName == selectedIconName
                            Surface(
                                modifier =
                                    Modifier
                                        .size(54.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            selectedIconName = iconName
                                            showIconPicker = false
                                        }.then(
                                            if (isSelected) {
                                                Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp))
                                            } else {
                                                Modifier
                                            },
                                        ),
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            ) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = vector,
                                        contentDescription = iconName,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = { showIconPicker = false },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(stringResource(R.string.action_close))
                }
            }
        }
    }

    actionPicker?.let { destination ->
        TaskActionPicker(
            destination = destination,
            onNavigate = { actionPicker = it },
            onAdd = { additions ->
                actions = actions + additions
                actionPicker = null
            },
            onDismiss = { actionPicker = null },
        )
    }
}

@Composable
private fun TaskActionLevelSlider(
    level: Int,
    onLevelChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Slider(
            value = level.toFloat(),
            onValueChange = { onLevelChange(it.roundToInt()) },
            valueRange = 0f..100f,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = "$level%",
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.width(42.dp),
        )
    }
}
