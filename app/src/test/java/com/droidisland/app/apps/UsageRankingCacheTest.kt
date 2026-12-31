package com.droidisland.app.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageRankingCacheTest {
    @Test
    fun deniedLookupNeverReturnsCachedRankingAndClearsIt() {
        val cache = UsageRankingCache<String>()
        val first = cache.lookup(true, 100, 2)
        assertTrue(cache.store(first.generation, true, 100, listOf("one", "two")))
        assertEquals(listOf("one"), cache.lookup(true, 101, 1).values)
        assertNull(cache.lookup(false, 102, 1).values)
        assertNull(cache.lookup(true, 103, 1).values)
        assertFalse(cache.isCurrent(first.generation, true))
    }

    @Test
    fun revokeAndRegrantRejectsInFlightQueryEvenWhenPermissionReturns() {
        val cache = UsageRankingCache<String>()
        val query = cache.lookup(true, 100, 1)
        cache.invalidate()
        assertFalse(cache.store(query.generation, true, 200, listOf("stale")))
        val fresh = cache.lookup(true, 200, 1)
        assertTrue(cache.store(fresh.generation, true, 200, listOf("fresh")))
        assertEquals(listOf("fresh"), cache.lookup(true, 201, 1).values)
    }

    @Test
    fun emptyRankingIsNotCachedAsLauncherFallback() {
        val cache = UsageRankingCache<String>()
        val first = cache.lookup(true, 100, 1)
        assertTrue(cache.store(first.generation, true, 100, listOf("one")))
        assertFalse(cache.store(first.generation, true, 101, emptyList()))
        assertNull(cache.lookup(true, 102, 1).values)
    }

    @Test
    fun expiredRankingAndMonotonicClockRollbackAreNotUsed() {
        val cache = UsageRankingCache<String>(ttlMs = 30)
        val query = cache.lookup(true, 100, 2)
        assertTrue(cache.store(query.generation, true, 100, listOf("one", "two")))
        assertEquals(listOf("one", "two"), cache.lookup(true, 129, 2).values)
        assertNull(cache.lookup(true, 130, 2).values)
        assertNull(cache.lookup(true, 99, 2).values)
        assertNull(cache.lookup(true, 101, 3).values)
    }
}
