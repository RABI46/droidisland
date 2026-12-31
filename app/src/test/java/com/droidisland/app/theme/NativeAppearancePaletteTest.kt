package com.droidisland.app.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeAppearancePaletteTest {
    private val families = AppAppearancePolicy.Palette.values().toList()

    @Test fun explicitLightPaletteIsWhiteAndAmoledIsBlack() {
        assertEquals(Color.White, appearanceColorScheme(AppAppearancePolicy.Palette.LAGOON_LIGHT).background)
        assertEquals(Color.White, appearanceColorScheme(AppAppearancePolicy.Palette.BLUE_LIGHT).background)
        assertEquals(Color.Black, appearanceColorScheme(AppAppearancePolicy.Palette.LAGOON_AMOLED).background)
        assertEquals(Color.Black, appearanceColorScheme(AppAppearancePolicy.Palette.BLUE_AMOLED).background)
    }

    @Test fun lagoonAndBlueAreDistinctAndClassicStaysUnchanged() {
        assertNotEquals(
            appearanceColorScheme(AppAppearancePolicy.Palette.LAGOON_LIGHT).primary,
            appearanceColorScheme(AppAppearancePolicy.Palette.BLUE_LIGHT).primary,
        )
        assertEquals(BrandLightColorScheme, appearanceColorScheme(AppAppearancePolicy.Palette.PORCELAIN_LIGHT))
        assertEquals(BrandDarkColorScheme, appearanceColorScheme(AppAppearancePolicy.Palette.PORCELAIN_DARK))
    }

    @Test fun everyPaletteKeepsBodyTextAndActiveControlsAtAaContrast() {
        for (family in families) {
            for ((role, foreground, background) in pairs(appearanceColorScheme(family))) {
                val a = foreground.luminance()
                val b = background.luminance()
                val ratio = (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
                assertTrue("$family $role: $ratio", ratio >= 4.5f)
            }
        }
    }

    private fun pairs(s: ColorScheme) =
        listOf(
            Triple("body background", s.onBackground, s.background),
            Triple("body surface", s.onSurface, s.surface),
            Triple("section text", s.onSurfaceVariant, s.surfaceContainerHigh),
            Triple("settings text", s.onSurface, s.surfaceContainerHighest),
            Triple("primary", s.onPrimary, s.primary),
            Triple("primary container", s.onPrimaryContainer, s.primaryContainer),
            Triple("secondary", s.onSecondary, s.secondary),
            Triple("secondary container", s.onSecondaryContainer, s.secondaryContainer),
            Triple("tertiary", s.onTertiary, s.tertiary),
            Triple("tertiary container", s.onTertiaryContainer, s.tertiaryContainer),
            Triple("error", s.onError, s.error),
            Triple("error container", s.onErrorContainer, s.errorContainer),
        )
}
