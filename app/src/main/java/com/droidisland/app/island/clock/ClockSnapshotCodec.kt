package com.droidisland.app.island.clock

import com.droidisland.app.island.quicktools.time.PomodoroCheckpoint
import com.droidisland.app.island.quicktools.time.PomodoroConfig
import com.droidisland.app.island.quicktools.time.PomodoroPhase
import com.droidisland.app.island.quicktools.time.PomodoroSession
import java.util.Properties

internal data class SavedClocks(
    val checkpoint: ClockCheckpoint,
    val stopwatch: StopwatchCheckpoint,
    val countdown: CountdownCheckpoint,
)

internal data class SavedPomodoro(
    val checkpoint: ClockCheckpoint,
    val config: PomodoroConfig,
    val session: PomodoroCheckpoint?,
)

/** Only scalar local state is serialized; parse strictly and reject a malformed file. */
internal object ClockSnapshotCodec {
    private fun base(checkpoint: ClockCheckpoint) =
        Properties().apply {
            put("version", "1")
            put("boot", checkpoint.bootCount?.toString() ?: "-1")
            put("elapsedAtSave", checkpoint.elapsedMs.toString())
        }

    private fun Properties.checkpoint(): ClockCheckpoint {
        require(getProperty("version") == "1")
        val boot = requireNotNull(getProperty("boot").toIntOrNull())
        require(boot >= -1)
        val elapsed = requireNotNull(getProperty("elapsedAtSave").toLongOrNull())
        require(elapsed >= 0)
        return ClockCheckpoint(boot.takeUnless { it == -1 }, elapsed)
    }

    private fun Properties.long(key: String) = requireNotNull(getProperty(key)?.toLongOrNull())

    private fun Properties.int(key: String) = requireNotNull(getProperty(key)?.toIntOrNull())

    private fun Properties.bool(key: String) = requireNotNull(getProperty(key)?.toBooleanStrictOrNull())

    fun encodeClocks(saved: SavedClocks): Properties =
        base(saved.checkpoint).apply {
            val sw = saved.stopwatch
            val cd = saved.countdown
            put("stopwatchActive", sw.active.toString())
            put("stopwatchRunning", sw.running.toString())
            put("stopwatchElapsed", sw.elapsedMs.toString())
            put("laps", sw.laps.joinToString(","))
            put("timerDuration", cd.lastDurationMs.toString())
            put("timerActive", cd.active.toString())
            put("timerRunning", cd.running.toString())
            put("timerRemaining", cd.remainingMs.toString())
        }

    fun decodeClocks(properties: Properties): SavedClocks? =
        runCatching {
            with(properties) {
                val at = checkpoint()
                val lapsText = requireNotNull(getProperty("laps"))
                require(lapsText.length <= MAX_STOPWATCH_LAPS * 16)
                val laps = if (lapsText.isEmpty()) emptyList() else lapsText.split(",").map { it.toLong() }
                require(laps.size <= MAX_STOPWATCH_LAPS)
                SavedClocks(
                    at,
                    StopwatchCheckpoint(bool("stopwatchActive"), bool("stopwatchRunning"), long("stopwatchElapsed"), laps),
                    CountdownCheckpoint(long("timerDuration"), bool("timerActive"), bool("timerRunning"), long("timerRemaining")),
                )
            }
        }.getOrNull()

    fun encodePomodoro(saved: SavedPomodoro): Properties =
        base(saved.checkpoint).apply {
            put("focus", saved.config.focusMinutes.toString())
            put("break", saved.config.breakMinutes.toString())
            put("rounds", saved.config.rounds.toString())
            put("session", (saved.session != null).toString())
            saved.session?.let {
                put("phase", it.phase.name)
                put("round", it.round.toString())
                put("remaining", it.remainingMs.toString())
                put("running", it.running.toString())
            }
        }

    fun decodePomodoro(properties: Properties): SavedPomodoro? =
        runCatching {
            with(properties) {
                SavedPomodoro(
                    checkpoint(),
                    PomodoroConfig(int("focus"), int("break"), int("rounds")),
                    if (bool("session")) {
                        PomodoroCheckpoint(
                            PomodoroPhase.valueOf(requireNotNull(getProperty("phase"))),
                            int("round"),
                            long("remaining"),
                            bool("running"),
                        )
                    } else {
                        null
                    },
                )
            }
        }.getOrNull()
}

/** Both clock components must validate before either is restored into the singleton. */
internal data class RestoredClocks(val stopwatch: LapStopwatch, val countdown: LocalCountdown)

internal fun restoreClockSnapshot(properties: Properties, now: ClockCheckpoint): RestoredClocks? {
    val saved = ClockSnapshotCodec.decodeClocks(properties) ?: return null
    if (!saved.stopwatch.isValid() || !saved.countdown.isValid()) return null
    return RestoredClocks(
        restoreStopwatch(saved.stopwatch, saved.checkpoint, now),
        restoreCountdown(saved.countdown, saved.checkpoint, now),
    )
}

internal data class RestoredPomodoro(val config: PomodoroConfig, val session: PomodoroSession?)

internal fun restorePomodoroSnapshot(properties: Properties, now: ClockCheckpoint): RestoredPomodoro? {
    val saved = ClockSnapshotCodec.decodePomodoro(properties) ?: return null
    // A genuinely absent session is valid; a present but invalid session corrupts the snapshot.
    val session = saved.session?.let { PomodoroSession.restore(saved.config, it, saved.checkpoint, now) ?: return null }
    return RestoredPomodoro(saved.config, session)
}
