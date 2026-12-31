package com.droidisland.app.tasks

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.util.concurrent.CancellationException

internal class GlobalVariableReadException(cause: Throwable) : Exception("Saved task variables cannot be read", cause)

/** The repository owns one store per backing map. Reads, writes and recovery share a process-local lock. */
internal class GlobalVariableStore(
    private val read: () -> String?,
    private val write: (String) -> Boolean,
) {
    companion object {
        private val transactionLock = Any()
    }

    private data class FailedWrite(
        val before: Map<String, String>,
        val candidate: Map<String, String>,
    )

    private var failedWrite: FailedWrite? = null
    private val _recoveryRequired = MutableStateFlow(false)
    val recoveryRequired = _recoveryRequired.asStateFlow()

    private fun readMap(): Map<String, String> =
        try {
            val values = read()?.let { JSONObject(it) } ?: JSONObject()
            // Every persisted value is a string. Do not silently coerce damaged records to zero.
            values.keys().asSequence().associateWith { key ->
                (values.get(key) as? String) ?: error("Invalid saved variable value")
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            throw GlobalVariableReadException(failure)
        }

    private fun loadConfirmed(): Map<String, String> {
        if (failedWrite != null) {
            // SharedPreferences can expose a failed commit candidate in its RAM cache.
            // A reread alone cannot establish that the candidate reached persistent storage.
            throw GlobalVariableReadException(IllegalStateException("Previous variable save was not confirmed"))
        }
        return readMap()
    }

    fun get(name: String): String =
        synchronized(transactionLock) {
            val values = loadConfirmed()
            val key = name.trim()
            if (key.isEmpty()) return@synchronized "0"
            values[key] ?: "0"
        }

    fun snapshot(): Map<String, String> =
        synchronized(transactionLock) { loadConfirmed() }

    /**
     * Resolve the new value and persist the entire map under one lock. A resolver may
     * reenter get() to read this or another global variable without releasing the lock.
     * An ambiguous write blocks all further reads/mutations until explicitly retried.
     */
    fun mutate(
        name: String,
        resolve: () -> String,
    ): Boolean =
        synchronized(transactionLock) {
            val key = name.trim()
            if (key.isEmpty() || failedWrite != null) return@synchronized false
            val attempt =
                try {
                    val before = loadConfirmed()
                    val candidate = before + (key to resolve())
                    FailedWrite(before, candidate)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    return@synchronized false
                }
            commit(attempt)
        }

    /** Retry only the original candidate; never re-run a task or overwrite an unexpected map. */
    fun retryFailedWrite(): Boolean =
        synchronized(transactionLock) {
            val pending = failedWrite ?: return@synchronized false
            val observed =
                try {
                    readMap()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    return@synchronized false
                }
            if (observed != pending.before && observed != pending.candidate) return@synchronized false
            commit(pending)
        }

    private fun commit(attempt: FailedWrite): Boolean {
        // Latch before entering the backend, including when a write throws after changing RAM.
        failedWrite = attempt
        var confirmed = false
        try {
            val encoded = JSONObject().apply { attempt.candidate.forEach { (key, value) -> put(key, value) } }.toString()
            confirmed = write(encoded) && readMap() == attempt.candidate
            return confirmed
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return false
        } finally {
            if (confirmed) failedWrite = null
            _recoveryRequired.value = failedWrite != null
        }
    }
}
