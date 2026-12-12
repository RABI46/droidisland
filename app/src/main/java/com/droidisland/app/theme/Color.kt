package com.droidisland.app.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Porcelaine & Indigo: native app surfaces, independent of the wallpaper.
val BrandLightColorScheme = lightColorScheme(
    primary = Color(0xFF403698),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFEBE5FA),
    onPrimaryContainer = Color(0xFF2D2460),
    secondary = Color(0xFF515574),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE8E4F3),
    onSecondaryContainer = Color(0xFF30344F),
    tertiary = Color(0xFF91485A),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF6E2E5),
    onTertiaryContainer = Color(0xFF591731),
    background = Color(0xFFFAF7F1),
    onBackground = Color(0xFF19192E),
    surface = Color(0xFFFCF9F4),
    onSurface = Color(0xFF19192E),
    surfaceVariant = Color(0xFFECE5EC),
    onSurfaceVariant = Color(0xFF44445E),
    outline = Color(0xFF706678),
    outlineVariant = Color(0xFFDED6CB),
    surfaceDim = Color(0xFFE3DED4),
    surfaceBright = Color(0xFFFFFEFA),
    surfaceContainerLowest = Color(0xFFFFFEFA),
    surfaceContainerLow = Color(0xFFF6F1EA),
    surfaceContainer = Color(0xFFF2EDE6),
    surfaceContainerHigh = Color(0xFFEEE9E1),
    surfaceContainerHighest = Color(0xFFE9E2D9),
    inverseSurface = Color(0xFF2E2D43),
    inverseOnSurface = Color(0xFFF6F4FF),
    inversePrimary = Color(0xFFC9BFFF),
    surfaceTint = Color(0xFF403698),
)

val BrandDarkColorScheme = darkColorScheme(
    primary = Color(0xFFC9BFFF),
    onPrimary = Color(0xFF2B225E),
    primaryContainer = Color(0xFF343058),
    onPrimaryContainer = Color(0xFFE9E3FA),
    secondary = Color(0xFFC3C5E9),
    onSecondary = Color(0xFF252743),
    secondaryContainer = Color(0xFF38354C),
    onSecondaryContainer = Color(0xFFE7E8FC),
    tertiary = Color(0xFFE3A4B5),
    onTertiary = Color(0xFF56132F),
    tertiaryContainer = Color(0xFF5A3948),
    onTertiaryContainer = Color(0xFFFFDAE8),
    background = Color(0xFF191A2A),
    onBackground = Color(0xFFF1EFFA),
    surface = Color(0xFF1C1C2E),
    onSurface = Color(0xFFF1EFFA),
    surfaceVariant = Color(0xFF3B384E),
    onSurfaceVariant = Color(0xFFC8C5DC),
    outline = Color(0xFF9694B0),
    outlineVariant = Color(0xFF48455C),
    surfaceDim = Color(0xFF191A2A),
    surfaceBright = Color(0xFF37364A),
    surfaceContainerLowest = Color(0xFF151625),
    surfaceContainerLow = Color(0xFF1F1E30),
    surfaceContainer = Color(0xFF252437),
    surfaceContainerHigh = Color(0xFF2D2C40),
    surfaceContainerHighest = Color(0xFF353448),
    inverseSurface = Color(0xFFF1EFFA),
    inverseOnSurface = Color(0xFF2E2D43),
    inversePrimary = Color(0xFF403698),
    surfaceTint = Color(0xFFC9BFFF),
)

// Kept for the island overlays, which need fixed brand accents independent of
// the system wallpaper picker.
val IslandBlue80 = Color(0xFFAFC6FF)
val IslandCyan80 = Color(0xFF7DE3D3)
val IslandRose80 = Color(0xFFF3B6CF)

val IslandBlue40 = Color(0xFF2F5BD0)
val IslandCyan40 = Color(0xFF00695C)
val IslandRose40 = Color(0xFF8E3A5C)
