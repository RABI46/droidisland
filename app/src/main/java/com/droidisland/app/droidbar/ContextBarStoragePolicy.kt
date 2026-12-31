package com.droidisland.app.droidbar

import java.util.concurrent.CancellationException

internal sealed interface ContextBarStorageState {
    data class Ready(val rules: ContextBarRules) : ContextBarStorageState
    data class Unavailable(val retrySave: Boolean) : ContextBarStorageState
}

/** Stored under noBackup only until both parts of the explicitly requested save are confirmed. */
internal data class ContextBarPending(val before: ContextBarRules, val candidate: ContextBarRules)

internal class ContextBarStoragePolicy(
    private val read: () -> ContextBarRules,
    private val readPending: () -> ContextBarPending?,
    private val persistPending: (ContextBarPending) -> Boolean,
    private val clearPending: () -> Boolean,
    private val writePreferences: (ContextBarRules) -> Boolean,
    private val writeAddress: (String) -> Boolean,
) {
    var state: ContextBarStorageState = ContextBarStorageState.Unavailable(false)
        private set

    private var uncertain: ContextBarPending? = null

    init {
        reload()
    }

    private fun reload() {
        state = try {
            val pending = readPending()
            if (pending != null) ContextBarStorageState.Unavailable(true)
            else if (uncertain != null) ContextBarStorageState.Unavailable(true)
            else ContextBarStorageState.Ready(read())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            ContextBarStorageState.Unavailable(uncertain != null)
        }
    }

    fun save(candidate: ContextBarRules): Boolean {
        val before = (state as? ContextBarStorageState.Ready)?.rules ?: return false
        if (!validFavoriteAddress(candidate.favoriteAddress)) return false
        val attempt = ContextBarPending(before, candidate.copy(favoriteAddress = candidate.favoriteAddress.trim()))
        return try {
            if (readPending() != null) {
                state = ContextBarStorageState.Unavailable(true)
                return false
            }
            if (read() != before) {
                state = ContextBarStorageState.Unavailable(false)
                return false
            }
            if (attempt.before == attempt.candidate) return true
            uncertain = attempt
            state = ContextBarStorageState.Unavailable(true)
            if (!persistPending(attempt) || readPending() != attempt) return false
            complete(attempt)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            state = ContextBarStorageState.Unavailable(uncertain != null)
            false
        }
    }

    /** Explicit recovery resumes only the last requested candidate, not an arbitrary new edit. */
    fun retry(): Boolean {
        return try {
            val pending = readPending()
            val attempt = pending ?: uncertain
            if (attempt == null) {
                reload()
                state is ContextBarStorageState.Ready
            } else {
                state = ContextBarStorageState.Unavailable(true)
                if (uncertain != null && uncertain != attempt) return false
                if (!matchesKnownParts(read(), attempt)) return false
                if (pending == null && (!persistPending(attempt) || readPending() != attempt)) return false
                uncertain = attempt
                complete(attempt)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
    }

    private fun complete(attempt: ContextBarPending): Boolean {
        val observed = read()
        if (!matchesKnownParts(observed, attempt)) return false
        if (observed.favoriteAddress != attempt.candidate.favoriteAddress &&
            !writeAddress(attempt.candidate.favoriteAddress)
        ) return false
        // Always commit preferences again on recovery: a failed commit can expose the
        // candidate in SharedPreferences' RAM cache without having persisted it.
        if (!writePreferences(attempt.candidate) || read() != attempt.candidate) return false
        if (!clearPending() || readPending() != null) return false
        uncertain = null
        state = ContextBarStorageState.Ready(attempt.candidate)
        return true
    }

    private fun matchesKnownParts(observed: ContextBarRules, attempt: ContextBarPending): Boolean {
        val prefs = observed.copy(favoriteAddress = "")
        val address = observed.favoriteAddress
        return (prefs == attempt.before.copy(favoriteAddress = "") || prefs == attempt.candidate.copy(favoriteAddress = "")) &&
            (address == attempt.before.favoriteAddress || address == attempt.candidate.favoriteAddress)
    }
}
