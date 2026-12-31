package com.droidisland.app.model

import org.junit.Assert.assertEquals
import org.junit.Test

class CutoutModeTest {
    @Test
    fun allLegacyFlagCombinationsResolveDeterministically() {
        val expected = listOf(
            CutoutMode.CENTER, CutoutMode.LEFT, CutoutMode.RIGHT, CutoutMode.LEFT,
            CutoutMode.TEARDROP, CutoutMode.TEARDROP, CutoutMode.TEARDROP, CutoutMode.TEARDROP,
        )
        expected.forEachIndexed { bits, mode ->
            val selected = CutoutMode.fromLegacyFlags(bits and 1 != 0, bits and 2 != 0, bits and 4 != 0)
            assertEquals(mode, selected)
            val settings = IslandSettings().copy(cutoutMode = selected)
            assertEquals(mode == CutoutMode.LEFT, settings.isLeftCutout)
            assertEquals(mode == CutoutMode.RIGHT, settings.isRightCutout)
            assertEquals(mode == CutoutMode.TEARDROP, settings.isTeardropCutout)
        }
    }
}
