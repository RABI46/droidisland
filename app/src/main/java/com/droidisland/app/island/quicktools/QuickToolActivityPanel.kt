package com.droidisland.app.island.quicktools

import com.droidisland.app.island.quicktools.power.ChargeSleepTools
import com.droidisland.app.island.quicktools.time.dateCountdownLabel
import com.droidisland.app.island.quicktools.time.pomodoroLabel
import com.droidisland.app.island.quicktools.time.rememberDateCountdownState
import com.droidisland.app.island.quicktools.time.rememberPomodoroSession
import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.droidisland.app.R
import com.droidisland.app.island.formatClock
import kotlinx.coroutines.delay

@Composable
internal fun rememberQuickToolActivityStatus(): QuickToolActivityStatus {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val modes by IslandToolModes.state.collectAsState()
    val power by ChargeSleepTools.state.collectAsState()
    var canPost by remember(context) { mutableStateOf(ChargeSleepTools.canPostNotifications(context)) }
    DisposableEffect(context, owner) {
        ChargeSleepTools.loadPreferences(context)
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    canPost = ChargeSleepTools.canPostNotifications(context)
                }
            }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    val pauseDeadline = modes.pauseDeadlineElapsed
    val sleepDeadline = power.remainingDeadline.takeIf { power.serviceRunning }
    var now by remember(pauseDeadline, sleepDeadline) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(pauseDeadline, sleepDeadline) {
        while (true) {
            now = SystemClock.elapsedRealtime()
            val untilNextDeadline =
                listOfNotNull(
                    pauseDeadline.takeIf { it > now },
                    sleepDeadline?.takeIf { it > now },
                ).minOfOrNull { it - now } ?: break
            delay(untilNextDeadline.coerceAtMost(1_000L))
        }
    }
    return quickToolActivityStatus(
        modes,
        power,
        now,
        canPost,
    ).copy(pomodoro = rememberPomodoroSession(), dateCountdown = rememberDateCountdownState())
}

/** The summary deliberately takes only status flags/times, never ticket, parking, or checklist data. */
@Composable
internal fun quickToolActivityLabel(
    tool: QuickTool,
    status: QuickToolActivityStatus,
): String? =
    when (tool) {
        QuickTool.PAUSE -> {
            status.pauseRemainingMs.takeIf { it > 0L }?.let {
                stringResource(R.string.quick_tools_remaining, ((it + 59_999L) / 60_000L).toInt())
            }
        }

        QuickTool.SLEEP -> {
            status.sleepRemainingMs.takeIf { it > 0L }?.let {
                stringResource(R.string.island_sleep_timer_remaining, formatClock((it + 999L) / 1000L * 1000L))
            }
        }

        QuickTool.CHARGE -> {
            status.chargeThreshold?.let { stringResource(R.string.quick_tools_charge_alert_armed, it) }
        }

        QuickTool.POMODORO -> {
            status.pomodoro?.let { pomodoroLabel(it) }
        }

        QuickTool.DATE_COUNTDOWN -> {
            dateCountdownLabel(status.dateCountdown)
        }

        QuickTool.DISCREET -> {
            if (status.discreet) stringResource(R.string.quick_tools_active) else null
        }

        else -> {
            null
        }
    }

@Composable
internal fun QuickToolActivityPanel() {
    val context = LocalContext.current
    QuickToolActivityPanel(
        rememberQuickToolActivityStatus(),
        onOpen = { tool -> QuickToolsActivity.open(context, tool) },
        onCustomize = { QuickToolsActivity.open(context) },
    )
}

@Composable
internal fun QuickToolActivityPanel(
    status: QuickToolActivityStatus,
    onCustomize: (() -> Unit)? = null,
    onOpen: (QuickTool) -> Unit,
) {
    val layout = rememberQuickToolLayout()
    val labels = QuickTool.entries.associateWith { quickToolActivityLabel(it, status) }
    val rows =
        layout
            .visibleTools(QuickTool.entries, labels.filterValues { it != null }.keys)
            .map { it to labels[it] }
            .sortedByDescending { (_, label) -> label != null }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(stringResource(R.string.quick_tools_title), style = MaterialTheme.typography.titleMedium)
        if (onCustomize != null) {
            androidx.compose.material3.TextButton(onClick = onCustomize) {
                Text(stringResource(R.string.quick_tools_customize))
            }
        }
        rows.forEach { (tool, label) ->
            OutlinedCard(onClick = { onOpen(tool) }, modifier = Modifier.fillMaxWidth()) {
                ListItem(
                    headlineContent = { Text(stringResource(tool.title)) },
                    supportingContent =
                        if (label == null) {
                            null
                        } else {
                            (
                                {
                                    Text(label, color = MaterialTheme.colorScheme.primary)
                                }
                            )
                        },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                )
            }
        }
    }
}
