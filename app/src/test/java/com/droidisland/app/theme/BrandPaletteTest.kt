package com.droidisland.app.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BrandPaletteTest {
    @Test fun indigoAndPorcelainAreTheDefaultLightPalette() {
        assertEquals(Color(0xFF403698), BrandLightColorScheme.primary)
        assertEquals(Color(0xFFFAF7F1), BrandLightColorScheme.background)
        assertEquals(Color(0xFFEBE5FA), BrandLightColorScheme.primaryContainer)
        assertEquals(Color(0xFFF6E2E5), BrandLightColorScheme.tertiaryContainer)
    }

    @Test fun theDefaultDarkPaletteMatchesTheIndigoIdentity() {
        assertEquals(Color(0xFFC9BFFF), BrandDarkColorScheme.primary)
        assertEquals(Color(0xFF191A2A), BrandDarkColorScheme.background)
        assertEquals(Color(0xFF343058), BrandDarkColorScheme.primaryContainer)
        assertEquals(Color(0xFF5A3948), BrandDarkColorScheme.tertiaryContainer)
    }

    @Test fun semanticTextAndInteractiveSurfacesHaveReadableContrast() {
        for ((theme, scheme) in listOf("light" to BrandLightColorScheme, "dark" to BrandDarkColorScheme)) {
            for ((role, foreground, background) in pairs(scheme)) {
                val max = maxOf(foreground.luminance(), background.luminance())
                val min = minOf(foreground.luminance(), background.luminance())
                val contrast = (max + 0.05f) / (min + 0.05f)
                assertTrue("$theme $role: $contrast:1 is below 4.5:1", contrast >= 4.5f)
            }
        }
    }

    private fun pairs(s: ColorScheme) =
        listOf(
            Triple("primary", s.onPrimary, s.primary),
            Triple("primary container", s.onPrimaryContainer, s.primaryContainer),
            Triple("secondary", s.onSecondary, s.secondary),
            Triple("secondary container", s.onSecondaryContainer, s.secondaryContainer),
            Triple("tertiary", s.onTertiary, s.tertiary),
            Triple("tertiary container", s.onTertiaryContainer, s.tertiaryContainer),
            Triple("background", s.onBackground, s.background),
            Triple("surface", s.onSurface, s.surface),
            Triple("section text", s.onSurfaceVariant, s.surface),
            Triple("inactive navigation", s.onSurfaceVariant, s.surfaceContainerHigh),
            Triple("settings text", s.onSurface, s.surfaceContainerHighest),
        )
}
