package com.droidisland.app.service

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import java.io.IOException

/** Null is unavailable, never an effective settings snapshot. */
internal fun <T : Any> observeListenerPolicy(
    upstream: Flow<T>,
    waitBeforeRetry: suspend (Long) -> Unit = { attempt -> delay(1_000L * (attempt + 1).coerceAtMost(5)) },
): Flow<T?> = upstream.map<T, T?> { it }.retryWhen { failure, attempt ->
    emit(null)
    if (failure !is IOException) return@retryWhen false
    waitBeforeRetry(attempt)
    true
}

internal fun listenerAllowsPackage(
    settingsReady: Boolean,
    connected: Boolean,
    sourcePackage: String,
    ownPackage: String,
    blockedPackages: Set<String>,
): Boolean = settingsReady && connected && sourcePackage != ownPackage && sourcePackage !in blockedPackages

/** Authorization is evaluated before inspecting the candidate's notification contents. */
internal fun <T> selectRestorableTimer(
    candidates: Iterable<T>,
    allowed: (T) -> Boolean,
    isTimer: (T) -> Boolean,
    postedAt: (T) -> Long,
): T? = candidates.asSequence().filter(allowed).filter(isTimer).maxByOrNull(postedAt)
