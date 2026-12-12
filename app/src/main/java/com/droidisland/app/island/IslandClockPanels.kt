package com.droidisland.app.island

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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.droidisland.app.R
import com.droidisland.app.model.IslandSettings
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
internal fun interactiveElapsed(update: Boolean, intervalMs: Long = 1000, until: Long? = null): Long {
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

internal fun formatClock(ms: Long): String {
    val s = ms.coerceAtLeast(0) / 1000
    return if (s >= 3600) String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60)
    else String.format(Locale.ROOT, "%02d:%02d", s / 60, s % 60)
}

@Composable
internal fun alarmCountdownText(totalMinutes: Long, compact: Boolean): String {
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

@Composable
internal fun IslandClockMenu(
    settings: IslandSettings,
    onSettings: ((IslandSettings) -> IslandSettings) -> Unit
) {
    val chrono by IslandClockTools.stopwatch.collectAsState()
    val timer by IslandClockTools.countdown.collectAsState()
    val now = interactiveElapsed(chrono.startedAt != null || timer.deadline != null, until = timer.deadline.takeIf { chrono.startedAt == null })
    val currentTimer = timer.remainingAt(now)
    var minutes by rememberSaveable { mutableStateOf("") }
    val start: (Long) -> Unit = { duration ->
        IslandClockTools.startTimer(duration)
        onSettings { it.copy(lastIslandTimerMinutes = (duration / 60_000L).toInt()) }
    }
    val lastDuration = timer.lastDurationMs.takeIf { it > 0 }
        ?: settings.lastIslandTimerMinutes.takeIf { it > 0 }?.times(60_000L)
    val playText = stringResource(when {
        chrono.startedAt != null -> R.string.island_clock_pause
        chrono.active -> R.string.island_clock_resume
        else -> R.string.island_clock_start
    })
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text(stringResource(R.string.island_clock_stopwatch), style = MaterialTheme.typography.titleMedium)
                Text(formatClock(chrono.elapsedMs(now)), style = MaterialTheme.typography.headlineSmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = IslandClockTools::toggleStopwatch) { Text(playText) }
                    TextButton(onClick = IslandClockTools::lap, enabled = chrono.startedAt != null) {
                        Text(stringResource(R.string.island_clock_lap))
                    }
                    IconButton(onClick = IslandClockTools::resetStopwatch, enabled = chrono.active) {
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
                if (timer.active) Text(
                    if (currentTimer == 0L) stringResource(R.string.island_clock_finished) else formatClock(currentTimer + 999),
                    style = MaterialTheme.typography.headlineSmall
                )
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
                    isError = minutes.isNotEmpty() && parseTimerMinutes(minutes) == null,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { parseTimerMinutes(minutes)?.let(start) }, enabled = parseTimerMinutes(minutes) != null) {
                        Text(stringResource(R.string.island_clock_start))
                    }
                    IconButton(onClick = { lastDuration?.let(start) }, enabled = lastDuration != null) {
                        Icon(Icons.Rounded.Replay, stringResource(R.string.island_clock_restart))
                    }
                    if (timer.active) {
                        IconButton(onClick = IslandClockTools::toggleTimer, enabled = currentTimer > 0) {
                            Icon(if (timer.pausedMs != null) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                stringResource(if (timer.pausedMs != null) R.string.island_clock_resume else R.string.island_clock_pause))
                        }
                        IconButton(onClick = IslandClockTools::stopTimer) {
                            Icon(Icons.Rounded.Close, stringResource(R.string.island_clock_stop))
                        }
                    }
                }
            }
        }
        OutlinedCard(Modifier.fillMaxWidth()) {
            ListItem(
                headlineContent = { Text(stringResource(R.string.island_charge_tracking)) },
                supportingContent = { Text(stringResource(R.string.island_charge_tracking_help)) },
                trailingContent = {
                    Switch(
                        checked = settings.persistentCharging,
                        onCheckedChange = { enabled -> onSettings { it.copy(persistentCharging = enabled) } }
                    )
                }
            )
        }
        OutlinedCard(Modifier.fillMaxWidth()) {
            ListItem(
                headlineContent = { Text(stringResource(R.string.island_clock_alarm_option)) },
                supportingContent = { Text(stringResource(R.string.island_clock_alarm_help)) },
                trailingContent = {
                    Switch(
                        checked = settings.alarmCompactCountdown,
                        onCheckedChange = { enabled -> onSettings { it.copy(alarmCompactCountdown = enabled) } }
                    )
                }
            )
        }
    }
}

@Composable
internal fun LocalClockFace(kind: ClockTarget, onCollapse: () -> Unit, glassEnabled: Boolean) {
    val chrono by IslandClockTools.stopwatch.collectAsState()
    val countdown by IslandClockTools.countdown.collectAsState()
    val stopwatch = kind == ClockTarget.STOPWATCH
    val now = interactiveElapsed(
        update = if (stopwatch) chrono.startedAt != null else countdown.deadline != null,
        until = countdown.deadline.takeUnless { stopwatch }
    )
    val remaining = countdown.remainingAt(now)
    val paused = if (stopwatch) chrono.startedAt == null else countdown.pausedMs != null
    val title = if (stopwatch) R.string.island_clock_stopwatch else if (remaining == 0L) R.string.island_clock_finished else R.string.island_clock_timer
    val colors = ClockOverlayPalette
    val controlColors = IconButtonDefaults.iconButtonColors(
        contentColor = colors.control,
        disabledContentColor = colors.disabledControl
    )
    val contentModifier = if (glassEnabled) {
        Modifier.background(colors.glassScrim, RoundedCornerShape(12.dp)).padding(horizontal = 4.dp)
    } else Modifier
    Column(Modifier.fillMaxSize().then(contentModifier)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(title),
                    color = colors.title,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatClock(if (stopwatch) chrono.elapsedMs(now) else remaining + 999),
                    color = colors.time,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
            IconButton(onClick = if (stopwatch) IslandClockTools::toggleStopwatch else IslandClockTools::toggleTimer,
                enabled = stopwatch || remaining > 0, colors = controlColors) {
                Icon(if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    stringResource(if (paused) R.string.island_clock_resume else R.string.island_clock_pause))
            }
            if (stopwatch) {
                IconButton(onClick = IslandClockTools::lap, enabled = chrono.startedAt != null, colors = controlColors) {
                    Icon(Icons.Rounded.Flag, stringResource(R.string.island_clock_lap))
                }
            } else {
                IconButton(onClick = IslandClockTools::restartTimer, colors = controlColors) {
                    Icon(Icons.Rounded.Replay, stringResource(R.string.island_clock_restart))
                }
                IconButton(onClick = { IslandClockTools.stopTimer(); onCollapse() }, colors = controlColors) {
                    Icon(Icons.Rounded.Close, stringResource(R.string.island_clock_stop))
                }
            }
        }
        if (stopwatch) {
            val laps = chrono.lapDurations()
            Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
                laps.forEachIndexed { i, split ->
                    Text(
                        text = stringResource(R.string.island_clock_lap_detail, i + 1, formatClock(split)),
                        color = colors.title
                    )
                }
            }
        }
    }
}
