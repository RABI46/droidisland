package com.droidisland.app.island.quicktools

import com.droidisland.app.island.quicktools.checklist.QuickChecklistCard
import com.droidisland.app.island.quicktools.power.QuickPowerAlertCard
import com.droidisland.app.island.quicktools.power.QuickSleepTimerCard
import com.droidisland.app.island.quicktools.time.QuickDateCountdownCard
import com.droidisland.app.island.quicktools.time.QuickPomodoroCard
import com.droidisland.app.island.quicktools.library.QuickDrawingCard
import com.droidisland.app.island.quicktools.library.QuickLocalLibraryCard
import com.droidisland.app.island.quicktools.library.QuickScannerCard

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.droidisland.app.R
import com.droidisland.app.theme.DroidislandTheme
import kotlinx.coroutines.delay

class QuickToolsActivity : ComponentActivity() {
    private var requestedTool by mutableStateOf<QuickTool?>(null)
    private var requestSequence by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestedTool = requestedToolFrom(intent)
        setContent {
            DroidislandTheme {
                QuickToolsSheet(onClose = ::finish, requestedTool = requestedTool, requestSequence = requestSequence)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        requestedTool = requestedToolFrom(intent)
        requestSequence++
    }

    override fun onStart() {
        super.onStart()
        IslandToolModes.setToolsVisible(true)
    }

    override fun onStop() {
        IslandToolModes.setToolsVisible(false)
        super.onStop()
    }

    companion object {
        private const val REQUESTED_TOOL = "quick_tool"

        private fun requestedToolFrom(intent: Intent): QuickTool? =
            QuickTool.fromStoredName(intent.getStringExtra(REQUESTED_TOOL))

        internal fun launchIntent(
            context: Context,
            tool: QuickTool? = null,
        ): Intent =
            Intent(context, QuickToolsActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .apply { if (tool != null) putExtra(REQUESTED_TOOL, tool.name) }

        internal fun open(
            context: Context,
            tool: QuickTool? = null,
        ): Boolean = runCatching { context.startActivity(launchIntent(context, tool)) }.isSuccess
    }
}

@Composable
internal fun QuickToolsSheet(
    onClose: () -> Unit,
    requestedTool: QuickTool? = null,
    requestSequence: Int = 0,
) {
    var selectedTool by rememberSaveable(requestedTool, requestSequence) { mutableStateOf(requestedTool) }
    val selected = selectedTool
    val modes by IslandToolModes.state.collectAsState()
    val status = rememberQuickToolActivityStatus()
    val context = LocalContext.current
    val catalog = QuickTool.entries
    val layout = rememberQuickToolLayout().normalized(catalog)
    val toolLabels = QuickTool.entries.associate { it to quickToolActivityLabel(it, status) }
    val visible = layout.visibleTools(catalog, toolLabels.filterValues { it != null }.keys)
    var editing by rememberSaveable(requestedTool, requestSequence) { mutableStateOf(false) }
    BackHandler(enabled = selected != null || editing) {
        if (editing) editing = false else selectedTool = null
    }
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.82f).dp
    val gridColumns = QuickToolGridColumns.forWidthDp(LocalConfiguration.current.screenWidthDp)
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .matchParentSize()
                .background(Color.Black.copy(alpha = 0.42f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
        )
        Surface(
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .imePadding()
                    .widthIn(max = 540.dp)
                    .fillMaxWidth()
                    .heightIn(max = maxHeight),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (selected != null || editing) {
                        TextButton(
                            onClick = { if (editing) editing = false else selectedTool = null },
                        ) { Text(stringResource(R.string.quick_tools_back)) }
                    }
                    Text(
                        stringResource(if (editing) R.string.quick_tools_customize else selected?.title ?: R.string.quick_tools_title),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onClose) { Text(stringResource(R.string.quick_tools_close)) }
                }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 8.dp),
                ) {
                    if (editing) {
                        item {
                            Text(stringResource(R.string.quick_tools_customize_help))
                            TextButton(onClick = { QuickToolLayoutStore.write(context, QuickToolLayout()) }) {
                                Text(stringResource(R.string.quick_tools_reset_layout))
                            }
                        }
                        items(layout.order, key = { it }) { tool ->
                            val label = stringResource(tool.title)
                            val up = stringResource(R.string.quick_tools_move_up, label)
                            val down = stringResource(R.string.quick_tools_move_down, label)
                            val latestLayout by rememberUpdatedState(layout)
                            val dragLabel = stringResource(R.string.quick_tools_drag_reorder, label)
                            OutlinedCard(Modifier.fillMaxWidth().animateItem()) {
                                Column(Modifier.padding(10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            Modifier
                                                .size(44.dp)
                                                .semantics { contentDescription = dragLabel }
                                                .pointerInput(tool, catalog) {
                                                    var drag = 0f
                                                    detectVerticalDragGestures(
                                                        onDragStart = { drag = 0f },
                                                        onDragCancel = { drag = 0f },
                                                        onVerticalDrag = { change, amount ->
                                                            change.consume()
                                                            drag += amount
                                                        },
                                                        onDragEnd = {
                                                            if (kotlin.math.abs(drag) >= 24.dp.toPx()) {
                                                                QuickToolLayoutStore.write(
                                                                    context,
                                                                    latestLayout.move(
                                                                        tool,
                                                                        if (drag <
                                                                            0f
                                                                        ) {
                                                                            -1
                                                                        } else {
                                                                            1
                                                                        },
                                                                        catalog,
                                                                    ),
                                                                )
                                                            }
                                                            drag = 0f
                                                        },
                                                    )
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                Icons.Default.DragHandle,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Text(label, Modifier.weight(1f))
                                        Switch(
                                            checked = tool !in layout.hidden,
                                            onCheckedChange = { QuickToolLayoutStore.write(context, layout.setVisible(tool, it, catalog)) },
                                            modifier = Modifier.semantics { contentDescription = label },
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        TextButton(
                                            enabled = layout.order.indexOf(tool) > 0,
                                            onClick = { QuickToolLayoutStore.write(context, layout.move(tool, -1, catalog)) },
                                            modifier = Modifier.semantics { contentDescription = up },
                                        ) { Text("↑") }
                                        TextButton(
                                            enabled = layout.order.indexOf(tool) < layout.order.lastIndex,
                                            onClick = { QuickToolLayoutStore.write(context, layout.move(tool, 1, catalog)) },
                                            modifier = Modifier.semantics { contentDescription = down },
                                        ) { Text("↓") }
                                        toolLabels[tool]?.let {
                                            Text(
                                                it,
                                                Modifier.align(Alignment.CenterVertically),
                                                style = MaterialTheme.typography.labelMedium,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else if (selected == null) {
                        item {
                            TextButton(onClick = { editing = true }, modifier = Modifier.fillMaxWidth()) {
                                Text(stringResource(R.string.quick_tools_customize))
                            }
                            if (visible.isEmpty()) Text(stringResource(R.string.quick_tools_none_visible))
                        }
                        val columns = gridColumns
                        items(visible.chunked(columns), key = { row -> ArrayList(row) }) { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                row.forEach { tool ->
                                    QuickToolTile(
                                        tool = tool,
                                        activeLabel = toolLabels[tool],
                                        onClick = { selectedTool = tool },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    } else {
                        item(key = selected) {
                            when (selected) {
                                QuickTool.PAUSE -> QuickPauseIslandCard(modes)
                                QuickTool.CHARGE -> QuickPowerAlertCard()
                                QuickTool.PARKING -> QuickParkingCard()
                                QuickTool.SLEEP -> QuickSleepTimerCard()
                                QuickTool.DISCREET -> QuickDiscreetCard(modes)
                                QuickTool.TICKET -> QuickTicketCard()
                                QuickTool.CALCULATOR -> QuickCalculatorCard()
                                QuickTool.CHECKLIST -> QuickChecklistCard()
                                QuickTool.POMODORO -> QuickPomodoroCard()
                                QuickTool.SCANNER -> QuickScannerCard()
                                QuickTool.LIBRARY -> QuickLocalLibraryCard()
                                QuickTool.DRAWING -> QuickDrawingCard()
                                QuickTool.DATE_COUNTDOWN -> QuickDateCountdownCard()
                                QuickTool.DEVICE_CONTROLS -> QuickDeviceSlidersCard()
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun quickToolIcon(tool: QuickTool): ImageVector =
    when (tool) {
        QuickTool.PAUSE -> Icons.Default.Pause
        QuickTool.CHARGE -> Icons.Default.BatteryChargingFull
        QuickTool.PARKING -> Icons.Default.Place
        QuickTool.SLEEP -> Icons.Default.Bedtime
        QuickTool.DISCREET -> Icons.Default.VisibilityOff
        QuickTool.TICKET -> Icons.Default.ConfirmationNumber
        QuickTool.CALCULATOR -> Icons.Default.Calculate
        QuickTool.CHECKLIST -> Icons.Default.Checklist
        QuickTool.POMODORO -> Icons.Default.Timer
        QuickTool.SCANNER -> Icons.Default.QrCodeScanner
        QuickTool.LIBRARY -> Icons.Default.FolderOpen
        QuickTool.DRAWING -> Icons.Default.Edit
        QuickTool.DATE_COUNTDOWN -> Icons.Default.Event
        QuickTool.DEVICE_CONTROLS -> Icons.Default.Tune
    }

@Composable
private fun QuickToolTile(
    tool: QuickTool,
    activeLabel: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val active = activeLabel != null
    OutlinedCard(
        onClick = onClick,
        modifier = modifier.heightIn(min = 106.dp),
        colors =
            CardDefaults.outlinedCardColors(
                containerColor =
                    if (active) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
            ),
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(
                quickToolIcon(tool),
                contentDescription = null,
                tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary,
            )
            Text(
                stringResource(tool.title),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            activeLabel?.let { label ->
                Text(
                    label,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun QuickPauseIslandCard(modes: IslandToolModeState) {
    val deadline = modes.pauseDeadlineElapsed
    val now by produceState(SystemClock.elapsedRealtime(), deadline) {
        value = SystemClock.elapsedRealtime()
        while (islandPauseRemaining(value, deadline) > 0L) {
            delay(minOf(1_000L, islandPauseRemaining(value, deadline)))
            value = SystemClock.elapsedRealtime()
        }
        if (deadline > 0L) IslandToolModes.expirePause(deadline)
    }
    val remaining = modes.remaining(now)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.quick_tools_pause_help))
        if (remaining > 0L) {
            Text(stringResource(R.string.quick_tools_remaining, ((remaining + 59_999L) / 60_000L).toInt()))
            Button(onClick = IslandToolModes::resume) { Text(stringResource(R.string.quick_tools_resume)) }
        }
        islandPausePresets.forEach { minutes ->
            OutlinedButton(onClick = { IslandToolModes.pause(minutes) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.quick_tools_pause_minutes, minutes))
            }
        }
    }
}

@Composable
private fun QuickDiscreetCard(modes: IslandToolModeState) {
    ListItem(
        headlineContent = { Text(stringResource(R.string.quick_tools_discreet)) },
        supportingContent = { Text(stringResource(R.string.quick_tools_discreet_help)) },
        trailingContent = { Switch(checked = modes.discreet, onCheckedChange = IslandToolModes::setDiscreet) },
    )
}
