package com.droidisland.app.service

import java.text.Normalizer
import java.util.Locale

private val hangUpLabelSeparators = Regex("[^\\p{L}]+")
private val hangUpLabelAccents = Regex("\\p{M}+")
private val hangUpLabels = setOf(
    "hang up", "hangup", "end call", "end", "leave call", "disconnect",
    "raccrocher", "terminer l appel", "terminer appel", "mettre fin a l appel",
    "mettre fin a appel", "fin d appel", "fin appel",
    "anruf beenden", "auflegen", "finalizar llamada", "colgar", "terminar llamada",
    "termina chiamata", "riaggancia", "encerrar chamada", "desligar"
)

private fun normalizeCallLabel(text: String): String =
    Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(hangUpLabelAccents, "")
        .replace(hangUpLabelSeparators, " ")
        .trim()

internal fun findHangUpAction(titles: List<String?>): Int? =
    titles.indexOfFirst { normalizeCallLabel(it.orEmpty()) in hangUpLabels }.takeIf { it >= 0 }

internal enum class CallNotificationPhase { ONGOING, INCOMING, SCREENING }

private val incomingCallActions = setOf(
    "answer", "answer call", "accept", "accept call", "decline", "decline call",
    "reject", "reject call", "repondre", "repondre a l appel", "decrocher", "accepter",
    "refuser", "refuser l appel", "rejeter"
)

internal fun isOngoingCallDetails(
    phase: CallNotificationPhase?,
    actionTitles: List<String>,
    isCallCategory: Boolean,
    isDialer: Boolean,
    text: String,
    subText: String
): Boolean {
    if (phase != null) return phase == CallNotificationPhase.ONGOING && isCallCategory
    if (actionTitles.any { normalizeCallLabel(it) in incomingCallActions }) return false
    val details = listOf(text, subText).map(::normalizeCallLabel)
    if (details.any { "incoming call" in it || "ringing" in it || "appel entrant" in it }) return false
    val hasHangUp = findHangUpAction(actionTitles) != null
    val knownOngoingText = details.any { "ongoing call" in it || "call in progress" in it || "appel en cours" in it }
    return (isCallCategory && (hasHangUp || isDialer || knownOngoingText)) || (isDialer && hasHangUp)
}
