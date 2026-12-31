package com.droidisland.app.service

import org.junit.Assert.assertEquals
import org.junit.Test

class RecordingDimensionsTest {
    @Test
    fun portraitAndLandscapeRemainEvenAndPreserveDensity() {
        assertEquals(RecordingDimensions(1080, 2340, 420), recordingDimensions(1081, 2341, 420))
        assertEquals(RecordingDimensions(2340, 1080, 420), recordingDimensions(2341, 1081, 420))
    }

    @Test(expected = IllegalArgumentException::class)
    fun emptyDisplayIsRejected() {
        recordingDimensions(0, 2340, 420)
    }
}
