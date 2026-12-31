package com.droidisland.app.apps

internal enum class AppSelectionSource { USER_SELECTED, USAGE_RANKED, LAUNCHER_FALLBACK }

internal data class AppSelectionResult(
    val apps: List<InstalledAppInfo>,
    val source: AppSelectionSource,
)

/** Only authorized usage-derived rankings live here. Launcher fallback is never cached as ranking. */
internal class UsageRankingCache<T>(private val ttlMs: Long = 30_000L) {
    internal data class Lookup<T>(val generation: Long, val values: List<T>?)

    private var generation = 0L
    private var values: List<T>? = null
    private var fetchedAt = 0L

    @Synchronized
    fun invalidate() {
        generation++
        values = null
        fetchedAt = 0L
    }

    @Synchronized
    fun lookup(authorized: Boolean, nowMs: Long, limit: Int): Lookup<T> {
        if (!authorized) {
            invalidate()
            return Lookup(generation, null)
        }
        val fresh = values?.takeIf { it.size >= limit && nowMs - fetchedAt in 0 until ttlMs }
        return Lookup(generation, fresh?.take(limit))
    }

    @Synchronized
    fun isCurrent(observedGeneration: Long, authorized: Boolean): Boolean {
        if (!authorized) {
            invalidate()
            return false
        }
        return observedGeneration == generation
    }

    /** Reject a query result produced across a revocation, even if access has since returned. */
    @Synchronized
    fun store(observedGeneration: Long, authorized: Boolean, nowMs: Long, ranked: List<T>): Boolean {
        if (!authorized) {
            invalidate()
            return false
        }
        if (observedGeneration != generation) return false
        if (ranked.isEmpty()) {
            invalidate()
            return false
        }
        values = ranked.toList()
        fetchedAt = nowMs
        return true
    }
}
