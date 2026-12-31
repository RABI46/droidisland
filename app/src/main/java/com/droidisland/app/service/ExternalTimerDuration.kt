package com.droidisland.app.service

import java.util.Locale

// Match entire colon-separated candidates before validating their component widths.
// Otherwise find() can start again at a suffix of a signed or malformed duration.
private val colonDuration = Regex("""(?<![\p{L}\p{N}:])([0-9]+(?::[0-9]+)+)(?![\p{L}\p{N}:])""")
private val unitDuration =
    Regex(
        """(?<![\p{L}\p{N}:])([0-9]+(?:[.,][0-9]+)?|[.,][0-9]+)[\s\u00a0\u202f]*(heures?|hours?|hrs?|h|minutes?|mins?|mn|m|secondes?|seconds?|secs?|s)(?![\p{L}\p{N}])""",
        RegexOption.IGNORE_CASE,
    )
private val adjoiningUnits = Regex("""[\s,\u00a0\u202f]*(?:(?:et|and)[\s,\u00a0\u202f]*)?""", RegexOption.IGNORE_CASE)
private val durationSigns = setOf('+', '-', '−', '﹣', '－', '＋')

// Leave ample headroom for the listener's elapsed-realtime deadline arithmetic.
// This still permits durations far beyond any practical Android timer.
private const val MAX_EXTERNAL_DURATION_MS = Long.MAX_VALUE / 2L

private fun signedPrefix(text: String, start: Int): Boolean {
    var previous = start - 1
    while (previous >= 0 && text[previous].isWhitespace()) previous--
    return previous >= 0 && text[previous] in durationSigns
}

private fun colonDurationMs(token: String): Long? {
    val components = token.split(':')
    if (components.size !in 2..3 || components.last().length != 2 || components.dropLast(1).any { it.length !in 1..2 }) return null
    val seconds = components.last().toLong()
    val minutes = components[components.lastIndex - 1].toLong()
    val hours = if (components.size == 3) components.first().toLong() else 0L
    if (seconds >= 60L || (components.size == 3 && minutes >= 60L)) return null
    // Field widths above bound this arithmetic: two-part minutes may be 00..99.
    return (hours * 3600L + minutes * 60L + seconds) * 1000L
}

/** Parse an unsigned timer duration, not a signed overtime or add-time control. */
internal fun parseDurationMsFromText(text: String): Long? {
    val signedColons = mutableListOf<IntRange>()
    for (match in colonDuration.findAll(text)) {
        if (signedPrefix(text, match.range.first)) {
            signedColons += match.range
            continue
        }
        colonDurationMs(match.value)?.let { return it }
    }

    var totalSeconds = 0L
    var matchedAny = false
    var skippingSignedGroup = false
    var previousEnd = -1
    return try {
        for (match in unitDuration.findAll(text)) {
            val start = match.range.first
            val signedContinuation =
                skippingSignedGroup && adjoiningUnits.matches(text.substring(previousEnd + 1, start))
            val followsSignedColon =
                signedColons.any { it.last < start && adjoiningUnits.matches(text.substring(it.last + 1, start)) }
            previousEnd = match.range.last

            if (signedPrefix(text, start) || signedContinuation || followsSignedColon) {
                // In "-1 h 20 min" both units belong to the rejected signed duration.
                // A separately labelled unsigned duration can still be parsed.
                skippingSignedGroup = true
                continue
            }
            skippingSignedGroup = false
            val value = match.groupValues[1].toLongOrNull() ?: return null
            val unit = match.groupValues[2].lowercase(Locale.ROOT)
            val multiplier =
                when (unit.first()) {
                    'h' -> 3600L
                    'm' -> 60L
                    else -> 1L // s, sec, second, seconde
                }
            totalSeconds = Math.addExact(totalSeconds, Math.multiplyExact(value, multiplier))
            matchedAny = true
        }
        if (!matchedAny) null else Math.multiplyExact(totalSeconds, 1000L).takeIf { it <= MAX_EXTERNAL_DURATION_MS }
    } catch (_: ArithmeticException) {
        null
    }
}
