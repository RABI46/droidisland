package com.droidisland.app.island.quicktools.time

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.SharedPreferences
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.droidisland.app.R
import com.droidisland.app.island.quicktools.readCountdownDeadline
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Date

/** Private app preference only. No wake lock, network, exact alarm, or background scheduler. */
internal object DateCountdownTool {
    private const val PREFS = "island_date_countdown_v1"
    private const val DEADLINE = "deadline_epoch_ms"
    private val _record = MutableStateFlow<Result<Long?>?>(null)
    val record = _record.asStateFlow()
    private var prefs: SharedPreferences? = null

    @Synchronized fun initialize(context: Context) {
        if (prefs != null) return
        val opened = runCatching { context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
        val local = opened.getOrElse {
            _record.value = Result.failure(it)
            return
        }
        val saved = readCountdownDeadline(
            contains = { local.contains(DEADLINE) },
            read = { local.getLong(DEADLINE, 0L) },
        )
        _record.value = saved
        // Leave initialization retryable on read failure and do not enable mutations.
        if (saved.isSuccess) prefs = local
    }

    /** Do not advertise a deadline if its local persistence failed. */
    @Synchronized fun start(
        deadline: Long,
    ): Boolean {
        if (prefs == null || _record.value?.isSuccess != true) return false
        if (deadline <= System.currentTimeMillis()) return false
        val persisted = runCatching { prefs?.edit()?.putLong(DEADLINE, deadline)?.commit() == true }.getOrDefault(false)
        if (persisted) _record.value = Result.success(deadline)
        return persisted
    }

    @Synchronized fun clear(): Boolean {
        if (prefs == null || _record.value?.isSuccess != true) return false
        val persisted = runCatching { prefs?.edit()?.remove(DEADLINE)?.commit() == true }.getOrDefault(false)
        if (persisted) _record.value = Result.success(null)
        return persisted
    }
}

@Composable
internal fun rememberDateCountdownState(): DateCountdownState {
    val context = LocalContext.current
    LaunchedEffect(context) { DateCountdownTool.initialize(context) }
    val record by DateCountdownTool.record.collectAsState()
    val deadline = record?.getOrNull()
    var now by remember(deadline) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(deadline) {
        if (deadline == null) return@LaunchedEffect
        while (true) {
            now = System.currentTimeMillis()
            val remaining = DateCountdownState(deadline, now).remainingMs
            // Keep a slow check after completion in case the device clock is corrected.
            delay(if (remaining > 0L) remaining.coerceIn(1L, 1_000L) else 5_000L)
        }
    }
    return DateCountdownState(deadline, now)
}

@Composable
internal fun dateCountdownLabel(state: DateCountdownState): String? {
    if (!state.hasDeadline) return null
    if (state.isComplete) return stringResource(R.string.quick_date_countdown_finished)
    val part = countdownParts(state.remainingMs)
    return if (part.days > 0L) {
        stringResource(R.string.quick_date_countdown_days_hms, part.days, part.hours, part.minutes, part.seconds)
    } else {
        stringResource(R.string.quick_date_countdown_hms, part.hours, part.minutes, part.seconds)
    }
}

@Composable
internal fun QuickDateCountdownCard() {
    val context = LocalContext.current
    val current = rememberDateCountdownState()
    val record by DateCountdownTool.record.collectAsState()
    var error by rememberSaveable { mutableStateOf(false) }
    var persistenceError by rememberSaveable { mutableStateOf(false) }

    fun openDatePicker() {
        error = false
        persistenceError = false
        val zone = ZoneId.systemDefault()
        val base =
            current.deadlineEpochMs
                ?.takeIf { it > System.currentTimeMillis() }
                ?.let { runCatching { LocalDateTime.ofInstant(Instant.ofEpochMilli(it), zone) }.getOrNull() }
                ?: LocalDateTime.now(zone).plusHours(1)
        DatePickerDialog(context, { _, year, month, day ->
            TimePickerDialog(context, { _, hour, minute ->
                val deadline =
                    runCatching {
                        resolveFutureDeadline(
                            LocalDateTime.of(year, month + 1, day, hour, minute),
                            ZoneId.systemDefault(),
                            System.currentTimeMillis(),
                        )
                    }.getOrNull()
                if (deadline == null) {
                    error = true
                } else if (!DateCountdownTool.start(deadline)) {
                    persistenceError = true
                }
            }, base.hour, base.minute, DateFormat.is24HourFormat(context)).show()
        }, base.year, base.monthValue - 1, base.dayOfMonth).show()
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.quick_date_countdown_help))
        current.deadlineEpochMs?.let { deadline ->
            val date = Date(deadline)
            val dateLabel = DateFormat.getDateFormat(context).format(date)
            val timeLabel = DateFormat.getTimeFormat(context).format(date)
            Text(
                stringResource(R.string.quick_date_countdown_target, dateLabel, timeLabel),
                style = MaterialTheme.typography.titleMedium,
            )
            dateCountdownLabel(current)?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.headlineSmall,
                )
            }
        }
        if (record?.isFailure == true) {
            Text(stringResource(R.string.quick_record_read_error), color = MaterialTheme.colorScheme.error)
            OutlinedButton(onClick = { DateCountdownTool.initialize(context) }) {
                Text(stringResource(R.string.quick_list_retry))
            }
        }
        if (error) Text(stringResource(R.string.quick_date_countdown_invalid), color = MaterialTheme.colorScheme.error)
        if (persistenceError) Text(stringResource(R.string.quick_date_countdown_save_error), color = MaterialTheme.colorScheme.error)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = record?.isSuccess == true, onClick = ::openDatePicker, modifier = Modifier.weight(1f)) {
                Text(stringResource(if (current.hasDeadline) R.string.quick_date_countdown_change else R.string.quick_date_countdown_pick))
            }
            if (current.hasDeadline) {
                OutlinedButton(onClick = {
                    error = false
                    persistenceError = !DateCountdownTool.clear()
                }) { Text(stringResource(R.string.quick_date_countdown_clear)) }
            }
        }
    }
}
