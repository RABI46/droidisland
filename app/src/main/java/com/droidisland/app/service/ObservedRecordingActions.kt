package com.droidisland.app.service

import java.text.Normalizer
import java.util.Locale

internal enum class RecordingCommand { STOP, PAUSE, RESUME }

/** A notification title names a specific action. Unknown actions are never repurposed as Stop. */
internal fun recordingCommand(title: String?): RecordingCommand? {
    val normalized = Normalizer.normalize(title.orEmpty().lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .replace(Regex("[^\\p{L}]+"), " ")
        .trim()
    return when (normalized) {
        "stop", "end", "finish", "stop recording", "stop screen recording", "stop capture", "end recording", "finish recording",
        "arreter", "arreter enregistrement", "arreter l enregistrement", "terminer enregistrement", "terminer l enregistrement" -> RecordingCommand.STOP
        "pause", "pause recording", "pause screen recording", "pause capture", "mettre en pause", "mettre l enregistrement en pause" -> RecordingCommand.PAUSE
        "resume", "resume recording", "resume screen recording", "resume capture", "reprendre", "reprendre enregistrement", "reprendre l enregistrement" -> RecordingCommand.RESUME
        else -> null
    }
}

/** Only an unambiguous source action offers proof of its opposite pause state. */
internal fun observedRecordingPaused(commands: Set<RecordingCommand>, previous: Boolean): Boolean =
    when {
        RecordingCommand.RESUME in commands && RecordingCommand.PAUSE !in commands -> true
        RecordingCommand.PAUSE in commands && RecordingCommand.RESUME !in commands -> false
        else -> previous
    }

/** For local native operations, publish a new state only after its API call returns successfully. */
internal fun applyConfirmedRecorderOperation(
    operation: (() -> Unit)?,
    publish: () -> Unit,
    onFailure: (Exception) -> Unit = {},
): Boolean {
    if (!dispatchExternalAction(true, operation, onFailure)) return false
    publish()
    return true
}
