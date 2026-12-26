package com.droidisland.app.island.quicktools

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class DateCountdownPolicyTest {
    private val utc = ZoneId.of("UTC")
    private val now = Instant.parse("2026-12-26T01:00:00Z").toEpochMilli()

    @Test fun futureDeadlineRequiresStrictlyFutureTime() {
        assertNull(resolveFutureDeadline(LocalDateTime.of(2026, 12, 26, 1, 0), utc, now))
        assertNull(resolveFutureDeadline(LocalDateTime.of(2026, 12, 26, 0, 59), utc, now))
        assertEquals(60_000L, resolveFutureDeadline(LocalDateTime.of(2026, 12, 26, 1, 1), utc, now)!! - now)
    }

    @Test fun ambiguousAndMissingDaylightSavingsTime() {
        val paris = ZoneId.of("Europe/Paris")
        val missing = LocalDateTime.of(2027, 3, 28, 2, 30)
        assertNull(resolveFutureDeadline(missing, paris, now))
        val repeated = LocalDateTime.of(2027, 10, 31, 2, 30)
        val earlier = Instant.parse("2027-10-31T00:30:00Z").toEpochMilli()
        val later = Instant.parse("2027-10-31T01:30:00Z").toEpochMilli()
        assertEquals(earlier, resolveFutureDeadline(repeated, paris, now))
        assertEquals(later, resolveFutureDeadline(repeated, paris, earlier))
        assertNull(resolveFutureDeadline(repeated, paris, later))
    }

    @Test fun formatsDaysAndCeilingSecondsWithoutWrapping() {
        assertEquals(CountdownParts(1, 1, 2, 4), countdownParts(90_123_001L))
        assertEquals(CountdownParts(0, 0, 0, 1), countdownParts(1L))
        assertEquals(CountdownParts(0, 0, 0, 0), countdownParts(0L))
        assertEquals(0L, DateCountdownState(now, now + 30).remainingMs)
        assertTrue(DateCountdownState(now, now + 30).isComplete)
        assertFalse(DateCountdownState().hasDeadline)
    }

    @Test fun normalizedVolumeUsesActualRangeNotFixedMaximum() {
        assertEquals(50, DeviceLevel(8, 1, 15).percentage)
        assertEquals(1, DeviceLevel(8, 1, 15).valueAt(0f))
        assertEquals(15, DeviceLevel(8, 1, 15).valueAt(1f))
        assertEquals(8, DeviceLevel(8, 1, 15).valueAt(0.5f))
        assertEquals(100, DeviceLevel(255, 0, 255).percentage)
        assertNull(DeviceLevel.from(0, 0, 0))
        assertNull(DeviceLevel.from(-1, 0, 15))
        assertNull(DeviceLevel.from(16, 0, 15))
    }
}
