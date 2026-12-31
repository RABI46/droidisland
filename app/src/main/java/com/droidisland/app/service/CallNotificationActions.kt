package com.droidisland.app.service

import java.text.Normalizer
import java.util.Locale

private val hangUpLabelSeparators = Regex("[^\\p{L}]+")
private val hangUpLabelAccents = Regex("\\p{M}+")
private val hangUpLabels =
    setOf(
        "hang up",
        "hangup",
        "end call",
        "end",
        "leave call",
        "disconnect",
        "raccrocher",
        "terminer l appel",
        "terminer appel",
        "mettre fin a l appel",
        "mettre fin a appel",
        "fin d appel",
        "fin appel",
        "anruf beenden",
        "auflegen",
        "finalizar llamada",
        "colgar",
        "terminar llamada",
        "termina chiamata",
        "riaggancia",
        "encerrar chamada",
        "desligar",
    )

private fun normalizeCallLabel(text: String): String =
    Normalizer
        .normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(hangUpLabelAccents, "")
        .replace(hangUpLabelSeparators, " ")
        .trim()

internal fun findHangUpAction(titles: List<String?>): Int? =
    titles.indexOfFirst { normalizeCallLabel(it.orEmpty()) in hangUpLabels }.takeIf { it >= 0 }

internal enum class CallNotificationPhase { ONGOING, INCOMING, SCREENING }

private val incomingCallActions =
    setOf(
        "answer",
        "answer call",
        "accept",
        "accept call",
        "decline",
        "decline call",
        "reject",
        "reject call",
        "repondre",
        "repondre a l appel",
        "decrocher",
        "accepter",
        "refuser",
        "refuser l appel",
        "rejeter",
    )

internal fun isOngoingCallDetails(
    phase: CallNotificationPhase?,
    actionTitles: List<String>,
    isCallCategory: Boolean,
    isDialer: Boolean,
    text: String,
    subText: String,
): Boolean {
    if (phase != null) return phase == CallNotificationPhase.ONGOING && isCallCategory
    if (actionTitles.any { normalizeCallLabel(it) in incomingCallActions }) return false
    val details = listOf(text, subText).map(::normalizeCallLabel)
    if (details.any { "incoming call" in it || "ringing" in it || "appel entrant" in it }) return false
    val hasHangUp = findHangUpAction(actionTitles) != null
    val knownOngoingText = details.any { "ongoing call" in it || "call in progress" in it || "appel en cours" in it }
    return (isCallCategory && (hasHangUp || isDialer || knownOngoingText)) || (isDialer && hasHangUp)
}

/** The title describes the action offered, not the state after sending it. */
internal enum class CallAudioAction(val isSpeakerControl: Boolean, val highlighted: Boolean) {
    MUTE(false, false),
    UNMUTE(false, true),
    SPEAKER_ON(true, false),
    SPEAKER_OFF(true, true),
    AUDIO_ROUTE(true, false),
}

internal fun callAudioAction(title: String?): CallAudioAction? =
    when (normalizeCallLabel(title.orEmpty())) {
        "mute", "mute microphone", "couper le micro", "couper microphone", "desactiver le micro" -> CallAudioAction.MUTE
        "unmute", "unmute microphone", "reactiver le micro", "activer le micro" -> CallAudioAction.UNMUTE
        "speaker on", "turn on speaker", "enable speaker", "activer le haut parleur" -> CallAudioAction.SPEAKER_ON
        "speaker off", "turn off speaker", "disable speaker", "desactiver le haut parleur" -> CallAudioAction.SPEAKER_OFF
        "speaker", "speakerphone", "audio", "audio output", "haut parleur", "sortie audio" -> CallAudioAction.AUDIO_ROUTE
        else -> null
    }

/** Prefer an explicit microphone action, then a clearly identified speaker/audio action. */
internal fun findCallAudioAction(titles: List<String?>): Int? {
    val classified = titles.map(::callAudioAction)
    return classified.indexOfFirst { it?.isSpeakerControl == false }.takeIf { it >= 0 }
        ?: classified.indexOfFirst { it?.isSpeakerControl == true }.takeIf { it >= 0 }
}
