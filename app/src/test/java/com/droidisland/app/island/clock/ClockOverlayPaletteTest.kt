package com.droidisland.app.island.clock

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

class ClockOverlayPaletteTest {
    private val darkest = Color.Black
    private val screenshotLike = Color(0xFF131315)
    private val tinted = Color(0xFF201C2F)

    private fun assertContrast(
        role: String,
        foreground: Color,
        minimum: Float,
    ) {
        for (background in listOf(darkest, screenshotLike, tinted, ClockOverlayPalette.glassScrim.compositeOver(Color.White))) {
            val bg = background.luminance()
            val fg = foreground.compositeOver(background).luminance()
            val ratio = (maxOf(bg, fg) + 0.05f) / (minOf(bg, fg) + 0.05f)
            assertTrue("$role on $background: $ratio:1 < $minimum:1", ratio >= minimum)
        }
    }

    @Test fun clockTitleIsReadableOnDarkCards() = assertContrast("title", ClockOverlayPalette.title, 4.5f)

    @Test fun stopwatchAndCountdownNumbersAreReadable() = assertContrast("time", ClockOverlayPalette.time, 4.5f)

    @Test fun clockControlsAreVisible() = assertContrast("control", ClockOverlayPalette.control, 4.5f)

    @Test fun evenUnavailableControlsRemainVisible() = assertContrast("disabled control", ClockOverlayPalette.disabledControl, 3f)
}
