package com.droidisland.app.island.quicktools

internal data class PomodoroConfig(
    val focusMinutes: Int = 25,
    val breakMinutes: Int = 5,
    val rounds: Int = 4,
) {
    init {
        require(focusMinutes in 1..120)
        require(breakMinutes in 1..60)
        require(rounds in 1..12)
    }
    fun duration(phase: PomodoroPhase): Long =
        when (phase) {
            PomodoroPhase.FOCUS -> focusMinutes * 60_000L
            PomodoroPhase.BREAK -> breakMinutes * 60_000L
            PomodoroPhase.COMPLETE -> 0L
        }
}

internal enum class PomodoroPhase { FOCUS, BREAK, COMPLETE }

@ConsistentCopyVisibility
internal data class PomodoroSession private constructor(
    val config: PomodoroConfig,
    val phase: PomodoroPhase,
    val round: Int,
    val deadline: Long?,
    val pausedMs: Long? = null,
) {
    val isPaused get() = pausedMs != null
    fun remaining(now: Long): Long = pausedMs ?: ((deadline ?: now) - now).coerceAtLeast(0L)

    /** Derive transitions from absolute monotonic deadlines, even after long UI/background delays. */
    fun at(now: Long): PomodoroSession {
        var current = this
        while (true) {
            val end = current.deadline ?: return current
            if (end > now) return current
            current = when {
                current.phase == PomodoroPhase.FOCUS && current.round == config.rounds ->
                    current.copy(phase = PomodoroPhase.COMPLETE, deadline = null)
                current.phase == PomodoroPhase.FOCUS ->
                    current.copy(phase = PomodoroPhase.BREAK, deadline = end + config.duration(PomodoroPhase.BREAK))
                current.phase == PomodoroPhase.BREAK ->
                    current.copy(phase = PomodoroPhase.FOCUS, round = current.round + 1,
                        deadline = end + config.duration(PomodoroPhase.FOCUS))
                else -> return current
            }
        }
    }

    fun toggle(now: Long): PomodoroSession {
        val current = at(now)
        if (current.phase == PomodoroPhase.COMPLETE) return current
        return if (current.isPaused)
            current.copy(deadline = now + requireNotNull(current.pausedMs), pausedMs = null)
        else current.copy(deadline = null, pausedMs = current.remaining(now))
    }

    companion object {
        fun start(config: PomodoroConfig, now: Long) =
            PomodoroSession(config, PomodoroPhase.FOCUS, 1, now + config.duration(PomodoroPhase.FOCUS))
    }
}
