package com.droidisland.app.service

import com.droidisland.app.model.ActiveTimerState
import java.util.Locale

internal data class TimerRemoteViewsData(
    val chronometerBaseElapsedMs: Long = 0L,
    val isChronometerCountDown: Boolean = false,
    val parsedDurationMs: Long? = null,
    val isNegativeOvertime: Boolean = false,
    val extractedTexts: List<String> = emptyList(),
    val labelCandidate: String? = null,
)

internal data class TimerNotificationActions<T>(
    val pause: T?,
    val resume: T?,
    val end: T?,
)

/** Later pause/resume buttons win; stop/delete take precedence over generic end actions. */
internal fun <T : Any> timerNotificationActions(actions: Iterable<Pair<String, T>>): TimerNotificationActions<T> {
    var pause: T? = null
    var resume: T? = null
    var end: T? = null
    for ((title, action) in actions) {
        val label = title.lowercase(Locale.ROOT)
        when {
            label.contains("pause") -> pause = action
            label.contains("resume") || label.contains("start") -> resume = action
            label.contains("stop") || label.contains("delete") || label.contains("dismiss") ||
                label.contains("cancel") || label.contains("reset") || label.contains("end") -> {
                if (end == null || label.contains("stop") || label.contains("delete")) end = action
            }
        }
    }
    return TimerNotificationActions(pause, resume, end)
}

internal fun isExternalClockPackage(packageName: String): Boolean {
    val pkg = packageName.lowercase(Locale.ROOT)
    return pkg.contains("deskclock") || pkg.contains("clock") || pkg.contains("timer")
}

internal data class TimerNotificationEvidence(
    val packageName: String,
    val title: String,
    val remainingExtraTexts: List<String> = emptyList(),
    val remoteViews: TimerRemoteViewsData = TimerRemoteViewsData(),
    val hasResumeAction: Boolean = false,
    val isCountdown: Boolean = false,
    val showChronometer: Boolean = false,
    val whenWallMs: Long = 0L,
)

/**
 * Derive a timer from a single authorized observation. RemoteViews chronometer bases
 * and the resulting deadline are elapsed-realtime milliseconds; notification when
 * is wall-clock milliseconds. Only their separately calculated durations are compared.
 * No pending action is sent and no listener state is read or written here.
 */
internal fun resolveExternalTimerObservation(
    evidence: TimerNotificationEvidence,
    previous: ActiveTimerState,
    nowWallMs: Long,
    nowElapsedMs: Long,
): ActiveTimerState {
    val title = evidence.title
    val rv = evidence.remoteViews
    val extraTexts = listOf(title) + evidence.remainingExtraTexts
    val combined =
        (extraTexts + rv.extractedTexts)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .lowercase(Locale.ROOT)
    val paused = evidence.hasResumeAction || combined.contains("paused")
    val parsedExtrasMs = extraTexts.firstNotNullOfOrNull(::parseDurationMsFromText)

    val remainingMs =
        when {
            !paused && rv.chronometerBaseElapsedMs > nowElapsedMs ->
                (rv.chronometerBaseElapsedMs - nowElapsedMs).coerceAtLeast(0L)

            !paused && (evidence.isCountdown || evidence.showChronometer) && evidence.whenWallMs > nowWallMs ->
                (evidence.whenWallMs - nowWallMs).coerceAtLeast(0L)

            !paused && isExternalClockPackage(evidence.packageName) && evidence.whenWallMs > nowWallMs + 500L ->
                (evidence.whenWallMs - nowWallMs).coerceAtLeast(0L)

            rv.parsedDurationMs != null -> rv.parsedDurationMs

            paused && rv.chronometerBaseElapsedMs > nowElapsedMs ->
                (rv.chronometerBaseElapsedMs - nowElapsedMs).coerceAtLeast(0L)

            parsedExtrasMs != null -> parsedExtrasMs

            previous.isActive && previous.packageName == evidence.packageName && !previous.isFinished ->
                previous.computeRemainingMs(nowElapsedMs)

            else -> 0L
        }

    val finished =
        !paused && (
            combined.contains("time's up") ||
                combined.contains("expired") ||
                combined.contains("timer finished") ||
                rv.isNegativeOvertime ||
                (remainingMs == 0L && (combined.contains("00:00") || combined.contains("0:00")))
        )
    val label =
        when {
            title.isNotBlank() && parseDurationMsFromText(title) == null && !title.equals("Timer", ignoreCase = true) -> title
            !rv.labelCandidate.isNullOrBlank() -> rv.labelCandidate
            else -> "Timer"
        }

    return ActiveTimerState(
        isActive = true,
        label = label,
        remainingMs = remainingMs,
        endTimeElapsedMs = if (!paused && !finished && remainingMs > 0L) nowElapsedMs + remainingMs else 0L,
        isPaused = paused,
        isFinished = finished,
        packageName = evidence.packageName,
    )
}
