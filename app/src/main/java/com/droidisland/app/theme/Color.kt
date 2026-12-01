package com.droidisland.app.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Droidisland brand: a deep indigo core, a teal accent for controls and a warm
// rose highlight. The schemes define every role the app actually reads, so a
// device without dynamic colour still gets a coherent Material 3 surface set.
val BrandLightColorScheme = lightColorScheme(
    primary = Color(0xFF3A56C4),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDEE0FF),
    onPrimaryContainer = Color(0xFF00105B),
    secondary = Color(0xFF00696B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFF9CF1F0),
    onSecondaryContainer = Color(0xFF002020),
    tertiary = Color(0xFF8A4A72),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD8E8),
    onTertiaryContainer = Color(0xFF39002B),
    background = Color(0xFFFBF8FF),
    onBackground = Color(0xFF1A1B21),
    surface = Color(0xFFFBF8FF),
    onSurface = Color(0xFF1A1B21),
    surfaceVariant = Color(0xFFE2E1EC),
    onSurfaceVariant = Color(0xFF45464F),
    outline = Color(0xFF767680),
    outlineVariant = Color(0xFFC6C5D0),
    surfaceDim = Color(0xFFDBD9E1),
    surfaceBright = Color(0xFFFBF8FF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF5F2FA),
    surfaceContainer = Color(0xFFEFEDF5),
    surfaceContainerHigh = Color(0xFFE9E7EF),
    surfaceContainerHighest = Color(0xFFE3E1E9),
    inverseSurface = Color(0xFF2F3036),
    inverseOnSurface = Color(0xFFF1EFF7),
    inversePrimary = Color(0xFFB9C3FF),
)

val BrandDarkColorScheme = darkColorScheme(
    primary = Color(0xFFB9C3FF),
    onPrimary = Color(0xFF00218A),
    primaryContainer = Color(0xFF1B389F),
    onPrimaryContainer = Color(0xFFDEE0FF),
    secondary = Color(0xFF80D5D4),
    onSecondary = Color(0xFF003737),
    secondaryContainer = Color(0xFF004F50),
    onSecondaryContainer = Color(0xFF9CF1F0),
    tertiary = Color(0xFFFFAFD4),
    onTertiary = Color(0xFF531D45),
    tertiaryContainer = Color(0xFF6D355D),
    onTertiaryContainer = Color(0xFFFFD8E8),
    background = Color(0xFF121318),
    onBackground = Color(0xFFE3E1E9),
    surface = Color(0xFF121318),
    onSurface = Color(0xFFE3E1E9),
    surfaceVariant = Color(0xFF45464F),
    onSurfaceVariant = Color(0xFFC6C5D0),
    outline = Color(0xFF90909A),
    outlineVariant = Color(0xFF45464F),
    surfaceDim = Color(0xFF121318),
    surfaceBright = Color(0xFF38393F),
    surfaceContainerLowest = Color(0xFF0D0E13),
    surfaceContainerLow = Color(0xFF1A1B21),
    surfaceContainer = Color(0xFF1E1F25),
    surfaceContainerHigh = Color(0xFF282930),
    surfaceContainerHighest = Color(0xFF33343A),
    inverseSurface = Color(0xFFE3E1E9),
    inverseOnSurface = Color(0xFF2F3036),
    inversePrimary = Color(0xFF3A56C4),
)

// Kept for the island overlays, which need fixed brand accents independent of
// the system wallpaper picker.
val IslandBlue80 = Color(0xFFAFC6FF)
val IslandCyan80 = Color(0xFF7DE3D3)
val IslandRose80 = Color(0xFFF3B6CF)

val IslandBlue40 = Color(0xFF2F5BD0)
val IslandCyan40 = Color(0xFF00695C)
val IslandRose40 = Color(0xFF8E3A5C)
