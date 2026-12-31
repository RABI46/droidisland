package com.droidisland.app.island

import org.junit.Assert.assertEquals
import org.junit.Test

class DurationFormattingTest {
    @Test
    fun clockClampsNegativeAndKeepsHours() {
        assertEquals("00:00", formatClock(-1))
        assertEquals("00:00", formatClock(999))
        assertEquals("01:00", formatClock(60_000))
        assertEquals("1:01:01", formatClock(3_661_000))
    }

    @Test
    fun mediaPreservesEmptyLabelAndUsesSharedClockForRealValues() {
        assertEquals("0:00", formatDuration(0))
        assertEquals("00:00", formatDuration(1))
        assertEquals(formatClock(3_661_000), formatDuration(3_661_000))
    }
}
