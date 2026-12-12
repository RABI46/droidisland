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

internal fun findHangUpAction(titles: List<String?>): Int? =
    titles.indexOfFirst { title ->
        val normalized = Normalizer.normalize(title.orEmpty().lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(hangUpLabelAccents, "")
            .replace(hangUpLabelSeparators, " ")
            .trim()
        normalized in hangUpLabels
    }.takeIf { it >= 0 }
