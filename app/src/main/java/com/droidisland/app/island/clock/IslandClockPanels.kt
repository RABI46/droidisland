package com.droidisland.app.island.clock

import com.droidisland.app.island.formatClock
import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.droidisland.app.R
import com.droidisland.app.model.IslandSettings
import kotlinx.coroutines.delay

@Composable
internal fun interactiveElapsed(
    update: Boolean,
    intervalMs: Long = 1000,
    until: Long? = null,
): Long {
    val interactive by IslandClockTools.screenInteractive.collectAsState()
    return produceState(SystemClock.elapsedRealtime(), interactive, update, intervalMs, until) {
        value = SystemClock.elapsedRealtime()
        if (interactive && update) {
            while (until == null || value < until) {
                val now = SystemClock.elapsedRealtime()
                val next = intervalMs - now % intervalMs
                delay(minOf(next, until?.minus(now)?.coerceAtLeast(1L) ?: next))
                value = SystemClock.elapsedRealtime()
            }
        }
    }.value
}

@Composable
internal fun alarmCountdownText(
    totalMinutes: Long,
    compact: Boolean,
): String {
    val hours = (totalMinutes / 60).toInt()
    val minutes = (totalMinutes % 60).toInt()
    return when {
        totalMinutes == 0L -> stringResource(R.string.island_clock_alarm_soon)
        compact && hours > 0 -> stringResource(R.string.island_clock_alarm_compact_hours, hours, minutes)
        compact -> stringResource(R.string.island_clock_alarm_compact_minutes, minutes)
        hours > 0 -> stringResource(R.string.island_clock_alarm_hours, hours, minutes)
        else -> stringResource(R.string.island_clock_alarm_minutes, minutes)
    }
}

private const val CLOCK_DISPLAY_FILE = "island_clock_display"
private const val EXPANDED_DUO_KEY = "expanded_duo"

@Composable
internal fun rememberClockDuoEnabled(): State<Boolean> {
    val context = LocalContext.current.applicationContext
    val prefs = remember(context) { context.getSharedPreferences(CLOCK_DISPLAY_FILE, Context.MODE_PRIVATE) }
    return produceState(prefs.getBoolean(EXPANDED_DUO_KEY, true), prefs) {
        val listener =
            SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                if (key == EXPANDED_DUO_KEY || key == null) value = prefs.getBoolean(EXPANDED_DUO_KEY, true)
            }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        value = prefs.getBoolean(EXPANDED_DUO_KEY, true)
        awaitDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
}

@Composable
internal fun IslandClockMenu(
    settings: IslandSettings,
    onSettings: ((IslandSettings) -> IslandSettings) -> Unit,
) {
    val context = LocalContext.current.applicationContext
    LaunchedEffect(context) { IslandClockTools.initialize(context) }
    val persistenceStatus by IslandClockTools.persistenceStatus.collectAsState()
    val showDuo by rememberClockDuoEnabled()
    val chrono by IslandClockTools.stopwatch.collectAsState()
    val timer by IslandClockTools.countdown.collectAsState()
    val now =
        interactiveElapsed(
            chrono.startedAt != null || timer.deadline != null,
            until =
                timer.deadline.takeIf {
                    chrono.startedAt ==
                        null
                },
        )
    val currentTimer = timer.remainingAt(now)
    var minutes by rememberSaveable { mutableStateOf("") }
    val start: (Long) -> Unit = { duration ->
        IslandClockTools.startTimer(context, duration)
        onSettings { it.copy(lastIslandTimerMinutes = (duration / 60_000L).toInt()) }
    }
    val lastDuration =
        timer.lastDurationMs.takeIf { it > 0 }
            ?: settings.lastIslandTimerMinutes.takeIf { it > 0 }?.times(60_000L)
    val playText =
        stringResource(
            when {
                chrono.startedAt != null -> R.string.island_clock_pause
                chrono.active -> R.string.island_clock_resume
                else -> R.string.island_clock_start
            },
        )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.island_clock_persistence_help), style = MaterialTheme.typography.bodySmall)
        ClockPersistenceWarning(persistenceStatus)
        OutlinedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text(stringResource(R.string.island_clock_stopwatch), style = MaterialTheme.typography.titleMedium)
                ClockDigitFlow(formatClock(chrono.elapsedMs(now)), style = MaterialTheme.typography.headlineSmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { IslandClockTools.toggleStopwatch(context) }) { Text(playText) }
                    TextButton(onClick = { IslandClockTools.lap(context) }, enabled = chrono.startedAt != null) {
                        Text(stringResource(R.string.island_clock_lap))
                    }
                    IconButton(onClick = { IslandClockTools.resetStopwatch(context) }, enabled = chrono.active) {
                        Icon(Icons.Rounded.Replay, stringResource(R.string.island_clock_reset))
                    }
                }
                val allLaps = chrono.lapDurations()
                if (allLaps.isNotEmpty()) {
                    Column(Modifier.heightIn(max = 160.dp).verticalScroll(rememberScrollState())) {
                        allLaps.forEachIndexed { index, length ->
                            Text(stringResource(R.string.island_clock_lap_detail, index + 1, formatClock(length)))
                        }
                    }
                }
            }
        }
        OutlinedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text(stringResource(R.string.island_clock_timer), style = MaterialTheme.typography.titleMedium)
                if (timer.active) {
                    if (currentTimer ==
                        0L
                    ) {
                        Text(stringResource(R.string.island_clock_finished), style = MaterialTheme.typography.headlineSmall)
                    } else {
                        ClockDigitFlow(formatClock(currentTimer + 999), style = MaterialTheme.typography.headlineSmall)
                    }
                }
                if (!settings.showTimer) {
                    TextButton(onClick = { onSettings { it.copy(showTimer = true) } }) {
                        Text(stringResource(R.string.island_clock_enable_timer))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(1, 5, 10).forEach { amount ->
                        TextButton(onClick = { start(amount * 60_000L) }) {
                            Text(stringResource(R.string.island_clock_duration_minutes, amount))
                        }
                    }
                }
                OutlinedTextField(
                    value = minutes,
                    onValueChange = { value -> if (value.length <= 4 && value.all { it in '0'..'9' }) minutes = value },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.island_clock_custom)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    isError = minutes.isNotEmpty() && parseTimerDurationMs(minutes) == null,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { parseTimerDurationMs(minutes)?.let(start) }, enabled = parseTimerDurationMs(minutes) != null) {
                        Text(stringResource(R.string.island_clock_start))
                    }
                    IconButton(onClick = { lastDuration?.let(start) }, enabled = lastDuration != null) {
                        Icon(Icons.Rounded.Replay, stringResource(R.string.island_clock_restart))
                    }
                    if (timer.active) {
                        IconButton(onClick = { IslandClockTools.toggleTimer(context) }, enabled = currentTimer > 0) {
                            Icon(
                                if (timer.pausedMs != null) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                stringResource(if (timer.pausedMs != null) R.string.island_clock_resume else R.string.island_clock_pause),
                            )
                        }
                        IconButton(onClick = { IslandClockTools.stopTimer(context) }) {
                            Icon(Icons.Rounded.Close, stringResource(R.string.island_clock_stop))
                        }
                    }
                }
            }
        }
        OutlinedCard(Modifier.fillMaxWidth()) {
            ListItem(
                headlineContent = { Text(stringResource(R.string.island_clock_duo_title)) },
                supportingContent = { Text(stringResource(R.string.island_clock_duo_help)) },
                trailingContent = {
                    Switch(
                        checked = showDuo,
                        onCheckedChange = { enabled ->
                            context
                                .getSharedPreferences(CLOCK_DISPLAY_FILE, Context.MODE_PRIVATE)
                                .edit()
                                .putBoolean(EXPANDED_DUO_KEY, enabled)
                                .apply()
                        },
                    )
                },
            )
        }
        OutlinedCard(Modifier.fillMaxWidth()) {
            ListItem(
                headlineContent = { Text(stringResource(R.string.island_charge_tracking)) },
                supportingContent = { Text(stringResource(R.string.island_charge_tracking_help)) },
                trailingContent = {
                    Switch(
                        checked = settings.persistentCharging,
                        onCheckedChange = { enabled -> onSettings { it.copy(persistentCharging = enabled) } },
                    )
                },
            )
        }
        OutlinedCard(Modifier.fillMaxWidth()) {
            ListItem(
                headlineContent = { Text(stringResource(R.string.island_clock_alarm_option)) },
                supportingContent = { Text(stringResource(R.string.island_clock_alarm_help)) },
                trailingContent = {
                    Switch(
                        checked = settings.alarmCompactCountdown,
                        onCheckedChange = { enabled -> onSettings { it.copy(alarmCompactCountdown = enabled) } },
                    )
                },
            )
        }
    }
}

@Composable
internal fun LocalClockFace(
    kind: ClockTarget,
    onCollapse: () -> Unit,
    glassEnabled: Boolean,
    showDuo: Boolean = false,
) {
    val context = LocalContext.current.applicationContext
    LaunchedEffect(context) { IslandClockTools.initialize(context) }
    val persistenceStatus by IslandClockTools.persistenceStatus.collectAsState()
    val chrono by IslandClockTools.stopwatch.collectAsState()
    val countdown by IslandClockTools.countdown.collectAsState()
    val showStopwatch = showDuo || kind == ClockTarget.STOPWATCH
    val showCountdown = showDuo || kind == ClockTarget.LOCAL_TIMER
    val stopwatchRunning = showStopwatch && chrono.startedAt != null
    val countdownDeadline = countdown.deadline.takeIf { showCountdown }
    val now =
        interactiveElapsed(
            update = stopwatchRunning || countdownDeadline != null,
            until = countdownDeadline.takeUnless { stopwatchRunning },
        )
    val colors = ClockOverlayPalette
    val contentModifier =
        if (glassEnabled) {
            Modifier.background(colors.glassScrim, RoundedCornerShape(12.dp)).padding(horizontal = 4.dp)
        } else {
            Modifier
        }
    Column(Modifier.fillMaxSize().then(contentModifier)) {
        ClockPersistenceWarning(persistenceStatus)
        if (showStopwatch) {
            ClockFaceRow(
                title = stringResource(R.string.island_clock_stopwatch),
                time = formatClock(chrono.elapsedMs(now)),
                paused = !stopwatchRunning,
                pauseEnabled = true,
                onToggle = { IslandClockTools.toggleStopwatch(context) },
            ) { controlColors ->
                IconButton(onClick = { IslandClockTools.lap(context) }, enabled = stopwatchRunning, colors = controlColors) {
                    Icon(Icons.Rounded.Flag, stringResource(R.string.island_clock_lap))
                }
            }
        }
        if (showDuo) {
            HorizontalDivider(color = colors.title.copy(alpha = 0.22f))
        }
        if (showCountdown) {
            val remaining = countdown.remainingAt(now)
            ClockFaceRow(
                title = stringResource(if (remaining == 0L) R.string.island_clock_finished else R.string.island_clock_timer),
                time = formatClock(remaining + 999L),
                paused = countdown.pausedMs != null,
                pauseEnabled = remaining > 0L,
                onToggle = { IslandClockTools.toggleTimer(context) },
            ) { controlColors ->
                IconButton(onClick = { IslandClockTools.restartTimer(context) }, colors = controlColors) {
                    Icon(Icons.Rounded.Replay, stringResource(R.string.island_clock_restart))
                }
                IconButton(onClick = {
                    IslandClockTools.stopTimer(context)
                    if (!showDuo) onCollapse()
                }, colors = controlColors) {
                    Icon(Icons.Rounded.Close, stringResource(R.string.island_clock_stop))
                }
            }
        }
        if (showStopwatch && chrono.lapDurations().isNotEmpty()) {
            val laps = chrono.lapDurations()
            Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
                laps.forEachIndexed { i, split ->
                    Text(
                        text = stringResource(R.string.island_clock_lap_detail, i + 1, formatClock(split)),
                        color = colors.title,
                    )
                }
            }
        }
    }
}

@Composable
private fun ClockFaceRow(
    title: String,
    time: String,
    paused: Boolean,
    pauseEnabled: Boolean,
    onToggle: () -> Unit,
    actions: @Composable RowScope.(IconButtonColors) -> Unit,
) {
    val colors = ClockOverlayPalette
    val controlColors =
        IconButtonDefaults.iconButtonColors(
            contentColor = colors.control,
            disabledContentColor = colors.disabledControl,
        )
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.title,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            ClockDigitFlow(
                value = time,
                color = colors.time,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        IconButton(onClick = onToggle, enabled = pauseEnabled, colors = controlColors) {
            val operation = stringResource(if (paused) R.string.island_clock_resume else R.string.island_clock_pause)
            Icon(if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, "$title: $operation")
        }
        actions(controlColors)
    }
}

/** State changes remain usable for the current process, but are never advertised as durable. */
@Composable
internal fun ClockPersistenceWarning(status: ClockPersistenceStatus) {
    val message = when (status) {
        ClockPersistenceStatus.CORRUPT, ClockPersistenceStatus.READ_FAILED -> R.string.island_clock_restore_failed
        ClockPersistenceStatus.WRITE_FAILED -> R.string.island_clock_write_failed
        else -> return
    }
    Text(stringResource(message), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
}
