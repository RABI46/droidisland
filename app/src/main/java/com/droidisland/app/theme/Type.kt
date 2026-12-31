package com.droidisland.app.theme

import android.graphics.Typeface
import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.LineBreak
import com.droidisland.app.R

val GoogleSansFlex =
    FontFamily(
        Font(R.font.google_sans_flex),
    )

data class IslandFontOption(
    val key: String,
    val name: String,
    val family: FontFamily,
)

val ISLAND_FONTS =
    listOf(
        IslandFontOption("DEFAULT", "System Default", FontFamily.Default),
        IslandFontOption("GOOGLE_SANS", "Google Sans Flex", GoogleSansFlex),
        IslandFontOption("SANS_SERIF", "Clean Sans", FontFamily.SansSerif),
        IslandFontOption("SERIF", "Classic Serif", FontFamily.Serif),
        IslandFontOption("MONOSPACE", "Monospace", FontFamily.Monospace),
        IslandFontOption("ROUNDED", "Modern Rounded", FontFamily(Typeface.create("sans-serif-rounded", Typeface.NORMAL))),
        IslandFontOption("CONDENSED", "Condensed", FontFamily(Typeface.create("sans-serif-condensed", Typeface.NORMAL))),
        IslandFontOption("CURSIVE", "Casual Script", FontFamily.Cursive),
    )

fun getIslandFontFamily(key: String): FontFamily = ISLAND_FONTS.firstOrNull { it.key == key }?.family ?: FontFamily.Default

fun createTypography(fontFamily: FontFamily): Typography {
    val defaultTypography = Typography()
    // Balanced wrapping on headings avoids single dangling words in page titles.
    val headingBreak = LineBreak.Heading
    return Typography(
        displayLarge = defaultTypography.displayLarge.copy(fontFamily = fontFamily, lineBreak = headingBreak),
        displayMedium = defaultTypography.displayMedium.copy(fontFamily = fontFamily, lineBreak = headingBreak),
        displaySmall = defaultTypography.displaySmall.copy(fontFamily = fontFamily, lineBreak = headingBreak),
        headlineLarge = defaultTypography.headlineLarge.copy(fontFamily = fontFamily, lineBreak = headingBreak),
        headlineMedium = defaultTypography.headlineMedium.copy(fontFamily = fontFamily, lineBreak = headingBreak),
        headlineSmall = defaultTypography.headlineSmall.copy(fontFamily = fontFamily, lineBreak = headingBreak),
        titleLarge = defaultTypography.titleLarge.copy(fontFamily = fontFamily, lineBreak = headingBreak),
        titleMedium = defaultTypography.titleMedium.copy(fontFamily = fontFamily, lineBreak = headingBreak),
        titleSmall = defaultTypography.titleSmall.copy(fontFamily = fontFamily),
        bodyLarge = defaultTypography.bodyLarge.copy(fontFamily = fontFamily),
        bodyMedium = defaultTypography.bodyMedium.copy(fontFamily = fontFamily),
        bodySmall = defaultTypography.bodySmall.copy(fontFamily = fontFamily),
        labelLarge = defaultTypography.labelLarge.copy(fontFamily = fontFamily),
        // Numeric labels (sliders, battery, durations) keep a stable width while updating.
        labelMedium = defaultTypography.labelMedium.copy(fontFamily = fontFamily, fontFeatureSettings = "tnum"),
        labelSmall = defaultTypography.labelSmall.copy(fontFamily = fontFamily, fontFeatureSettings = "tnum"),
    )
}

val Typography = createTypography(GoogleSansFlex)
