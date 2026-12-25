package com.droidisland.app.assistant

import com.droidisland.app.island.IslandClockTools
import com.droidisland.app.island.IslandStateManager
import com.droidisland.app.island.quicktools.PomodoroTool
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Only fixed existing island operations; no shell, arbitrary intents or accessibility expansion. */
object AssistantBridge {
    private val _aiBusy = MutableStateFlow(false)
    val aiBusy = _aiBusy.asStateFlow()
    private val _captureBusy = MutableStateFlow(false)
    val captureBusy = _captureBusy.asStateFlow()
    @JvmStatic fun setAiBusy(value: Boolean) { _aiBusy.value = value }
    @JvmStatic fun setCaptureBusy(value: Boolean) { _captureBusy.value = value }

    @JvmStatic fun recordingActive(): Boolean = IslandStateManager.screenRecordingState.value.isRecording

    @JvmStatic fun run(command: AssistantCommand): String = when (command.kind) {
        AssistantCommand.Kind.TIMER -> {
            if (IslandClockTools.countdown.value.active) "Un minuteur est déjà présent. Arrête-le avant de le remplacer."
            else {
                IslandClockTools.startTimer(command.number)
                if (IslandClockTools.countdown.value.active)
                    "Minuteur lancé dans l’îlot : ${command.number / 1_000} secondes."
                else "Le minuteur n’a pas démarré."
            }
        }
        AssistantCommand.Kind.TIMER_STOP -> {
            IslandClockTools.stopTimer()
            "Minuteur arrêté."
        }
        AssistantCommand.Kind.TIMER_PAUSE -> {
            val timer = IslandClockTools.countdown.value
            if (!timer.active || timer.remainingAt(android.os.SystemClock.elapsedRealtime()) == 0L) "Aucun minuteur actif."
            else {
                if (timer.deadline != null) IslandClockTools.toggleTimer()
                "Minuteur en pause."
            }
        }
        AssistantCommand.Kind.TIMER_RESUME -> {
            val timer = IslandClockTools.countdown.value
            if (!timer.active || timer.remainingAt(android.os.SystemClock.elapsedRealtime()) == 0L) "Aucun minuteur actif."
            else {
                if (timer.pausedMs != null) IslandClockTools.toggleTimer()
                "Minuteur en cours."
            }
        }
        AssistantCommand.Kind.STOPWATCH_START -> {
            if (IslandClockTools.stopwatch.value.startedAt == null) IslandClockTools.toggleStopwatch()
            "Chronomètre en cours."
        }
        AssistantCommand.Kind.STOPWATCH_PAUSE -> {
            if (IslandClockTools.stopwatch.value.startedAt != null) IslandClockTools.toggleStopwatch()
            "Chronomètre en pause."
        }
        AssistantCommand.Kind.STOPWATCH_RESET -> {
            IslandClockTools.resetStopwatch()
            "Chronomètre remis à zéro."
        }
        AssistantCommand.Kind.POMODORO -> {
            if (PomodoroTool.session.value == null) {
                PomodoroTool.start()
                "Pomodoro lancé avec tes réglages actuels."
            } else "Un Pomodoro est déjà présent."
        }
        AssistantCommand.Kind.MEDIA_PLAY, AssistantCommand.Kind.MEDIA_PAUSE,
        AssistantCommand.Kind.MEDIA_NEXT, AssistantCommand.Kind.MEDIA_PREVIOUS -> media(command.kind)
        else -> "Cette commande n’est pas une action de l’îlot."
    }

    private fun media(kind: AssistantCommand.Kind): String {
        val current = IslandStateManager.activeMedia.value ?: return "Aucune session média active."
        val callback = when (kind) {
            AssistantCommand.Kind.MEDIA_PLAY ->
                if (current.isPlaying) return "La lecture est déjà en cours." else IslandStateManager.onPlayPause
            AssistantCommand.Kind.MEDIA_PAUSE ->
                if (!current.isPlaying) return "La lecture est déjà en pause." else IslandStateManager.onPauseMedia ?: IslandStateManager.onPlayPause
            AssistantCommand.Kind.MEDIA_NEXT -> IslandStateManager.onSkipNext
            AssistantCommand.Kind.MEDIA_PREVIOUS -> IslandStateManager.onSkipPrevious
            else -> null
        }
        callback ?: return "Contrôle indisponible pour ce lecteur."
        return runCatching { callback(); "Commande transmise au lecteur. Vérifie le nouvel état dans l’îlot." }
            .getOrElse { "Le lecteur n’a pas accepté la commande." }
    }
}
