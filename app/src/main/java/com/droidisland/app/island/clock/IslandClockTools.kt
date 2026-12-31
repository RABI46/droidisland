package com.droidisland.app.island.clock

import android.content.Context
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

internal data class LapStopwatch(
    val startedAt: Long? = null,
    private val accumulatedMs: Long = 0,
    private val laps: List<Long> = emptyList(),
    val active: Boolean = false,
) {
    fun elapsedMs(now: Long): Long = accumulatedMs + (startedAt?.let { (now - it).coerceAtLeast(0) } ?: 0)

    fun toggle(now: Long) =
        if (startedAt == null) {
            copy(startedAt = now, active = true)
        } else {
            copy(startedAt = null, accumulatedMs = elapsedMs(now))
        }

    fun markLap(now: Long): LapStopwatch {
        val elapsed = elapsedMs(now)
        return if (startedAt == null || elapsed <= (laps.lastOrNull() ?: 0) || laps.size >= MAX_STOPWATCH_LAPS) {
            this
        } else {
            copy(laps = laps + elapsed)
        }
    }

    fun checkpoint(now: Long) = StopwatchCheckpoint(active, startedAt != null, elapsedMs(now), laps)

    fun lapDurations() = laps.mapIndexed { i, total -> total - (laps.getOrNull(i - 1) ?: 0) }
}

internal fun parseTimerDurationMs(value: String): Long? =
    value
        .trim()
        .toLongOrNull()
        ?.takeIf { it in 1L..1440L }
        ?.times(60_000L)

internal data class LocalCountdown(
    val lastDurationMs: Long = 0,
    val deadline: Long? = null,
    val pausedMs: Long? = null,
) {
    val active get() = deadline != null || pausedMs != null

    fun remainingAt(now: Long): Long = pausedMs ?: ((deadline ?: now) - now).coerceAtLeast(0)

    fun start(
        duration: Long,
        now: Long,
    ) = if (duration in 1L..86_400_000L) LocalCountdown(duration, now + duration) else this

    fun restart(now: Long) = start(lastDurationMs, now)

    fun pauseOrResume(now: Long): LocalCountdown {
        if (!active || remainingAt(now) == 0L) return this
        return if (deadline != null) {
            copy(deadline = null, pausedMs = remainingAt(now))
        } else {
            copy(deadline = now + (pausedMs ?: 0), pausedMs = null)
        }
    }

    fun stop() = LocalCountdown(lastDurationMs = lastDurationMs)
}

internal data class ChargeObservation(
    val observedSince: Long,
    val observedPlugIn: Boolean,
    val pluggedAtPercent: Int?,
    val currentPercent: Int?,
) {
    fun observedMinutes(now: Long) = (now - observedSince).coerceAtLeast(0) / 60_000L
}

internal fun updateChargeSession(
    previous: ChargeObservation?,
    plugged: Boolean,
    observedConnection: Boolean,
    currentPercent: Int?,
    elapsedRealtimeMs: Long,
): ChargeObservation? {
    if (!plugged) return null
    val current = currentPercent?.takeIf { it in 0..100 }
    if (previous == null || (observedConnection && !previous.observedPlugIn)) {
        return ChargeObservation(elapsedRealtimeMs, observedConnection, current.takeIf { observedConnection }, current)
    }
    return previous.copy(currentPercent = current)
}

internal fun alarmCountdownMinutes(
    triggerMs: Long?,
    nowMs: Long,
): Long? = triggerMs?.let { it - nowMs }?.takeIf { it in 1L..43_200_000L }?.let { ((it - 1) / 60_000L) + 1 }

internal enum class ClockTarget { EXTERNAL_TIMER, LOCAL_TIMER, STOPWATCH }

internal fun clockTarget(
    showTimers: Boolean,
    externalTimer: Boolean,
    localTimer: Boolean,
    stopwatch: Boolean,
) = when {
    showTimers && externalTimer -> ClockTarget.EXTERNAL_TIMER
    showTimers && localTimer -> ClockTarget.LOCAL_TIMER
    stopwatch -> ClockTarget.STOPWATCH
    else -> null
}

internal object IslandClockTools {
    private val _stopwatch = MutableStateFlow(LapStopwatch())
    val stopwatch = _stopwatch.asStateFlow()
    private val _countdown = MutableStateFlow(LocalCountdown())
    val countdown = _countdown.asStateFlow()
    private val _charge = MutableStateFlow<ChargeObservation?>(null)
    val charge = _charge.asStateFlow()
    private val _screenInteractive = MutableStateFlow(true)
    val screenInteractive = _screenInteractive.asStateFlow()

    fun setInteractive(value: Boolean) {
        _screenInteractive.value = value
    }

    private var store: ClockCheckpointStore? = null
    private val recovery = ClockRecovery()
    val persistenceStatus = recovery.status

    @Synchronized fun initialize(context: Context) {
        if (persistenceStatus.value != ClockPersistenceStatus.NOT_INITIALIZED) return
        val local = runCatching { ClockCheckpointStore(context.applicationContext, "island_clocks_v1") }.getOrNull()
        store = local
        recovery.initialize(
            read = local?.read() ?: CheckpointRead.Unavailable,
            restore = { properties -> local?.let { restoreClockSnapshot(properties, it.now()) } },
            applyRestored = { restored ->
                _stopwatch.value = restored.stopwatch
                _countdown.value = restored.countdown
            },
            writeNormalized = ::writeCheckpoint,
        )
    }

    private fun writeCheckpoint(): Boolean {
        val local = store ?: return false
        val now = local.now()
        return local.write(
            ClockSnapshotCodec.encodeClocks(
                SavedClocks(
                    now,
                    _stopwatch.value.checkpoint(now.elapsedMs),
                    _countdown.value.checkpoint(now.elapsedMs),
                ),
            ),
        )
    }

    // Every mutator obtains the correct application-scoped store before changing the flows.
    // The Application still restores eagerly, but callers no longer depend on that ordering.
    @Synchronized fun toggleStopwatch(context: Context) {
        initialize(context)
        _stopwatch.update { it.toggle(SystemClock.elapsedRealtime()) }
        recovery.persist(::writeCheckpoint)
    }

    @Synchronized fun lap(context: Context) {
        initialize(context)
        _stopwatch.update { it.markLap(SystemClock.elapsedRealtime()) }
        recovery.persist(::writeCheckpoint)
    }

    @Synchronized fun resetStopwatch(context: Context) {
        initialize(context)
        _stopwatch.value = LapStopwatch()
        recovery.persist(::writeCheckpoint)
    }

    @Synchronized fun startTimer(context: Context, ms: Long) {
        initialize(context)
        _countdown.update { it.start(ms, SystemClock.elapsedRealtime()) }
        recovery.persist(::writeCheckpoint)
    }

    @Synchronized fun toggleTimer(context: Context) {
        initialize(context)
        _countdown.update { it.pauseOrResume(SystemClock.elapsedRealtime()) }
        recovery.persist(::writeCheckpoint)
    }

    @Synchronized fun restartTimer(context: Context) {
        initialize(context)
        _countdown.update { it.restart(SystemClock.elapsedRealtime()) }
        recovery.persist(::writeCheckpoint)
    }

    @Synchronized fun stopTimer(context: Context) {
        initialize(context)
        _countdown.update { it.stop() }
        recovery.persist(::writeCheckpoint)
    }

    fun batterySample(
        plugged: Boolean,
        connectedEvent: Boolean,
        percent: Int?,
    ) {
        _charge.update { updateChargeSession(it, plugged, connectedEvent, percent, SystemClock.elapsedRealtime()) }
    }
}

internal fun showExpandedClockDuo(
    selectedClock: ClockTarget?,
    stopwatchActive: Boolean,
    enabled: Boolean,
): Boolean = enabled && selectedClock == ClockTarget.LOCAL_TIMER && stopwatchActive
