package com.droidisland.app.island.quicktools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeviceLevelTest {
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
    @Test
    fun nonFiniteInputKeepsCurrentValueAndFiniteInputClamps() {
        val level = DeviceLevel(8, 1, 15)
        assertEquals(8, level.valueAt(Float.NaN))
        assertEquals(8, level.valueAt(Float.POSITIVE_INFINITY))
        assertEquals(1, level.valueAt(-2f))
        assertEquals(15, level.valueAt(2f))
    }
}
