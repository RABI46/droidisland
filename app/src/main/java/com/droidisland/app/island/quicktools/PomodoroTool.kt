package com.droidisland.app.island.quicktools

import android.content.Context
import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.droidisland.app.R
import com.droidisland.app.island.formatClock
import com.droidisland.app.island.ClockCheckpointStore
import com.droidisland.app.island.ClockSnapshotCodec
import com.droidisland.app.island.SavedPomodoro
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Locally checkpointed session, shared by toolbox, app and overlay. No exact alarm or new permission. */
internal object PomodoroTool {
    private val _session = MutableStateFlow<PomodoroSession?>(null)
    val session = _session.asStateFlow()
    private val _config = MutableStateFlow(PomodoroConfig())
    val config = _config.asStateFlow()
    private var store: ClockCheckpointStore? = null

    @Synchronized fun initialize(context: Context) {
        if (store != null) return
        val local = ClockCheckpointStore(context, "island_pomodoro_v1")
        val now = local.now()
        local.read()?.let(ClockSnapshotCodec::decodePomodoro)?.let { saved ->
            _config.value = saved.config
            _session.value = saved.session?.let { PomodoroSession.restore(saved.config, it, saved.checkpoint, now) }
        }
        store = local
        persist()
    }

    private fun persist() {
        val local = store ?: return
        val now = local.now()
        local.write(ClockSnapshotCodec.encodePomodoro(SavedPomodoro(
            now, _config.value, _session.value?.checkpoint(now.elapsedMs)
        )))
    }

    @Synchronized fun updateConfig(change: (PomodoroConfig) -> PomodoroConfig) {
        if (_session.value == null) {
            _config.update(change)
            persist()
        }
    }
    @Synchronized fun start() { _session.value = PomodoroSession.start(_config.value, SystemClock.elapsedRealtime()); persist() }
    @Synchronized fun toggle() { _session.update { it?.toggle(SystemClock.elapsedRealtime()) }; persist() }
    @Synchronized fun reset() { _session.value = null; persist() }
}

@Composable
internal fun rememberPomodoroSession(): PomodoroStatus? {
    val session by PomodoroTool.session.collectAsState()
    var now by remember(session) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(session) {
        while (true) {
            now = SystemClock.elapsedRealtime()
            val current = session?.at(now) ?: break
            if (current.deadline == null) break
            delay(current.remaining(now).coerceIn(1L, 1_000L))
        }
    }
    return session?.at(now)?.let { PomodoroStatus(it, it.remaining(now)) }
}

internal data class PomodoroStatus(val session: PomodoroSession, val remainingMs: Long)

@Composable
internal fun pomodoroLabel(status: PomodoroStatus): String {
    val session = status.session
    if (session.phase == PomodoroPhase.COMPLETE) return stringResource(R.string.pomodoro_complete)
    val phase = stringResource(if (session.phase == PomodoroPhase.FOCUS) R.string.pomodoro_focus_phase else R.string.pomodoro_break_phase)
    val label = stringResource(R.string.pomodoro_progress, phase, session.round, session.config.rounds,
        formatClock((status.remainingMs + 999L) / 1_000L * 1_000L))
    return if (session.isPaused) stringResource(R.string.pomodoro_paused_label, label) else label
}

@Composable
internal fun QuickPomodoroCard() {
    val status = rememberPomodoroSession()
    val config by PomodoroTool.config.collectAsState()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.pomodoro_help))
        if (status == null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(PomodoroConfig(15, 3, 3), PomodoroConfig(), PomodoroConfig(50, 10, 4)).forEach { preset ->
                    FilterChip(
                        selected = config == preset,
                        onClick = { PomodoroTool.updateConfig { preset } },
                        label = { Text("${preset.focusMinutes}/${preset.breakMinutes}") }
                    )
                }
            }
            PomodoroStepper(stringResource(R.string.pomodoro_focus), config.focusMinutes, 1..120,
                { value -> PomodoroTool.updateConfig { it.copy(focusMinutes = value) } })
            PomodoroStepper(stringResource(R.string.pomodoro_break), config.breakMinutes, 1..60,
                { value -> PomodoroTool.updateConfig { it.copy(breakMinutes = value) } })
            PomodoroStepper(stringResource(R.string.pomodoro_rounds), config.rounds, 1..12,
                { value -> PomodoroTool.updateConfig { it.copy(rounds = value) } })
            Button(onClick = PomodoroTool::start, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.pomodoro_start))
            }
        } else {
            Text(pomodoroLabel(status), style = MaterialTheme.typography.headlineSmall)
            if (status.session.phase != PomodoroPhase.COMPLETE) {
                val duration = status.session.config.duration(status.session.phase)
                LinearProgressIndicator(
                    progress = { 1f - (status.remainingMs.toFloat() / duration).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(onClick = PomodoroTool::toggle, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(if (status.session.isPaused) R.string.quick_tools_resume else R.string.pomodoro_pause))
                }
            }
            OutlinedButton(onClick = PomodoroTool::reset, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.pomodoro_reset))
            }
        }
    }
}

@Composable
private fun PomodoroStepper(label: String, value: Int, limits: IntRange, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, modifier = Modifier.weight(1f))
        OutlinedButton(onClick = { onChange(value - 1) }, enabled = value > limits.first) { Text("−") }
        Text(value.toString(), style = MaterialTheme.typography.titleMedium)
        OutlinedButton(onClick = { onChange(value + 1) }, enabled = value < limits.last) { Text("+") }
    }
}
