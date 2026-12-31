package com.droidisland.app.data

import com.droidisland.app.model.IslandSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.retryWhen
import java.io.IOException

internal fun safeSettingsOnReadFailure(): IslandSettings = IslandSettings(isEnabled = false, droidbarEnabled = false)

/** Keep observing after a recoverable read failure without activating the overlay from defaults. */
internal fun observeSettingsSafely(
    upstream: Flow<IslandSettings>,
    onReadFailure: (Boolean) -> Unit,
    waitBeforeRetry: suspend (Long) -> Unit = { attempt -> delay(1_000L * (attempt + 1).coerceAtMost(5)) },
): Flow<IslandSettings> =
    upstream.onEach { onReadFailure(false) }.retryWhen { cause, attempt ->
        if (cause !is IOException) return@retryWhen false
        onReadFailure(true)
        emit(safeSettingsOnReadFailure())
        waitBeforeRetry(attempt)
        true
    }

/** A storage error is a failed write; cancellation or programming errors still propagate. */
internal suspend fun attemptSettingsWrite(write: suspend () -> Unit): Boolean =
    try {
        write()
        true
    } catch (_: IOException) {
        false
    }
