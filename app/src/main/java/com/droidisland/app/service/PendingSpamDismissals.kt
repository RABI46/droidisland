package com.droidisland.app.service

/** Correlate only recent, exact listener cancellation requests with their history rows. */
internal class PendingSpamDismissals {
    private data class Request(val historyId: String, val postTime: Long, val requestedAt: Long)
    private val pending = linkedMapOf<String, Request>()

    fun remember(key: String, historyId: String, postTime: Long, now: Long) {
        pending.remove(key)
        pending[key] = Request(historyId, postTime, now)
        while (pending.size > 64) pending.remove(pending.keys.first())
    }

    fun discard(key: String) {
        pending.remove(key)
    }

    fun clear() = pending.clear()

    fun observeRemoval(key: String, postTime: Long, now: Long, listenerCancelled: Boolean): String? {
        val request = pending.remove(key) ?: return null
        return request.historyId.takeIf {
            listenerCancelled && request.postTime == postTime && now - request.requestedAt in 0L..30_000L
        }
    }
}
