package com.droidisland.app.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Notebook palette: slate ink, lagoon green and a restrained ochre accent.
val BrandLightColorScheme = lightColorScheme(
    primary = Color(0xFF006653),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC4EEDD),
    onPrimaryContainer = Color(0xFF103F34),
    secondary = Color(0xFF715326),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF8E3B7),
    onSecondaryContainer = Color(0xFF402D12),
    tertiary = Color(0xFF80412B),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDCCA),
    onTertiaryContainer = Color(0xFF542817),
    background = Color(0xFFF2F6F5),
    onBackground = Color(0xFF202C2B),
    surface = Color(0xFFF2F6F5),
    onSurface = Color(0xFF202C2B),
    surfaceVariant = Color(0xFFDDE8E5),
    onSurfaceVariant = Color(0xFF415352),
    outline = Color(0xFF627473),
    outlineVariant = Color(0xFFBECECA),
    surfaceDim = Color(0xFFD6E1DF),
    surfaceBright = Color(0xFFF2F6F5),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEBF2F0),
    surfaceContainer = Color(0xFFE5EEEC),
    surfaceContainerHigh = Color(0xFFDFE9E7),
    surfaceContainerHighest = Color(0xFFD9E5E2),
    inverseSurface = Color(0xFF263534),
    inverseOnSurface = Color(0xFFECF4F2),
    inversePrimary = Color(0xFF92DCC4),
)

val BrandDarkColorScheme = darkColorScheme(
    primary = Color(0xFF92DCC4),
    onPrimary = Color(0xFF10382F),
    primaryContainer = Color(0xFF224C42),
    onPrimaryContainer = Color(0xFFC4EEDD),
    secondary = Color(0xFFE3C38E),
    onSecondary = Color(0xFF3D2B0D),
    secondaryContainer = Color(0xFF55401F),
    onSecondaryContainer = Color(0xFFF8E3B7),
    tertiary = Color(0xFFFFB595),
    onTertiary = Color(0xFF522511),
    tertiaryContainer = Color(0xFF683622),
    onTertiaryContainer = Color(0xFFFFDCCA),
    background = Color(0xFF14201F),
    onBackground = Color(0xFFE1EEEB),
    surface = Color(0xFF14201F),
    onSurface = Color(0xFFE1EEEB),
    surfaceVariant = Color(0xFF354745),
    onSurfaceVariant = Color(0xFFBDCFCB),
    outline = Color(0xFF91A6A1),
    outlineVariant = Color(0xFF405451),
    surfaceDim = Color(0xFF14201F),
    surfaceBright = Color(0xFF354745),
    surfaceContainerLowest = Color(0xFF101A19),
    surfaceContainerLow = Color(0xFF192726),
    surfaceContainer = Color(0xFF202E2D),
    surfaceContainerHigh = Color(0xFF273735),
    surfaceContainerHighest = Color(0xFF30413F),
    inverseSurface = Color(0xFFE1EEEB),
    inverseOnSurface = Color(0xFF263534),
    inversePrimary = Color(0xFF006653),
)

// Kept for the island overlays, which need fixed brand accents independent of
// the system wallpaper picker.
val IslandBlue80 = Color(0xFFAFC6FF)
val IslandCyan80 = Color(0xFF7DE3D3)
val IslandRose80 = Color(0xFFF3B6CF)

val IslandBlue40 = Color(0xFF2F5BD0)
val IslandCyan40 = Color(0xFF00695C)
val IslandRose40 = Color(0xFF8E3A5C)
