package com.droidisland.app.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Porcelaine & Indigo: native app surfaces, independent of the wallpaper.
val BrandLightColorScheme =
    lightColorScheme(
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

val BrandDarkColorScheme =
    darkColorScheme(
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

// Alpha 3.1 "Lagoon & Slate". These native-app palettes are deliberately
// separate from the island overlay's own three design languages. The original
// Porcelaine & Indigo schemes above remain available as a classic choice.
private fun slateLightColorScheme(blueAccent: Boolean) =
    lightColorScheme(
        primary = Color(if (blueAccent) 0xFF2459B7 else 0xFF006A69),
        onPrimary = Color.White,
        primaryContainer = Color(if (blueAccent) 0xFFDCE7FF else 0xFFD4F1ED),
        onPrimaryContainer = Color(if (blueAccent) 0xFF17396D else 0xFF003B3A),
        secondary = Color(0xFF405863),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFDDE8EC),
        onSecondaryContainer = Color(0xFF253D47),
        tertiary = Color(0xFF885026),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFFBE6D3),
        onTertiaryContainer = Color(0xFF4D2810),
        background = Color.White,
        onBackground = Color(0xFF18232C),
        surface = Color.White,
        onSurface = Color(0xFF18232C),
        surfaceVariant = Color(0xFFE4EAEE),
        onSurfaceVariant = Color(0xFF465661),
        outline = Color(0xFF63737F),
        outlineVariant = Color(0xFFD0D9DF),
        surfaceDim = Color(0xFFDDE4E7),
        surfaceBright = Color.White,
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFF7F9FA),
        surfaceContainer = Color(0xFFF0F4F6),
        surfaceContainerHigh = Color(0xFFE8EEF1),
        surfaceContainerHighest = Color(0xFFDEE6E9),
        inverseSurface = Color(0xFF26333B),
        inverseOnSurface = Color(0xFFF1F7F8),
        inversePrimary = Color(if (blueAccent) 0xFFABC8FF else 0xFF67DDD3),
        surfaceTint = Color(if (blueAccent) 0xFF2459B7 else 0xFF006A69),
        error = Color(0xFFA52D32),
        onError = Color.White,
        errorContainer = Color(0xFFFCE4E4),
        onErrorContainer = Color(0xFF601A1C),
    )

private fun slateAmoledColorScheme(blueAccent: Boolean) =
    darkColorScheme(
        primary = Color(if (blueAccent) 0xFFABC8FF else 0xFF67DDD3),
        onPrimary = Color(if (blueAccent) 0xFF10335C else 0xFF003737),
        primaryContainer = Color(if (blueAccent) 0xFF1B365B else 0xFF0C3D3B),
        onPrimaryContainer = Color(if (blueAccent) 0xFFE0EBFF else 0xFFCBEFEB),
        secondary = Color(0xFFB6CCD6),
        onSecondary = Color(0xFF182F39),
        secondaryContainer = Color(0xFF243840),
        onSecondaryContainer = Color(0xFFDDE9ED),
        tertiary = Color(0xFFF0BB91),
        onTertiary = Color(0xFF472407),
        tertiaryContainer = Color(0xFF5C3821),
        onTertiaryContainer = Color(0xFFFFE6D0),
        background = Color.Black,
        onBackground = Color(0xFFEFF5F6),
        surface = Color.Black,
        onSurface = Color(0xFFEFF5F6),
        surfaceVariant = Color(0xFF25343D),
        onSurfaceVariant = Color(0xFFB9C9D0),
        outline = Color(0xFF778992),
        outlineVariant = Color(0xFF36464E),
        surfaceDim = Color.Black,
        surfaceBright = Color(0xFF29343A),
        surfaceContainerLowest = Color.Black,
        surfaceContainerLow = Color(0xFF0D1113),
        surfaceContainer = Color(0xFF141A1D),
        surfaceContainerHigh = Color(0xFF1D262B),
        surfaceContainerHighest = Color(0xFF2A353B),
        inverseSurface = Color(0xFFEFF5F6),
        inverseOnSurface = Color(0xFF26333B),
        inversePrimary = Color(if (blueAccent) 0xFF2459B7 else 0xFF006A69),
        surfaceTint = Color(if (blueAccent) 0xFFABC8FF else 0xFF67DDD3),
        error = Color(0xFFFFB4B5),
        onError = Color(0xFF5B1418),
        errorContainer = Color(0xFF641E24),
        onErrorContainer = Color(0xFFFFDADB),
    )

private val LagoonLightColorScheme = slateLightColorScheme(blueAccent = false)
private val LagoonAmoledColorScheme = slateAmoledColorScheme(blueAccent = false)
private val BlueLightColorScheme = slateLightColorScheme(blueAccent = true)
private val BlueAmoledColorScheme = slateAmoledColorScheme(blueAccent = true)

// Harmony Glass: neutral chrome and contrasting semantic accents.
internal val HarmonyEmerald = Color(0xFF007B4C)
internal val HarmonyRed = Color(0xFFE11D35)
private val HarmonyLightColorScheme =
    lightColorScheme(
        primary = Color(0xFF111111),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFE6E6E6),
        onPrimaryContainer = Color(0xFF111111),
        secondary = HarmonyEmerald,
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFCFF8E6),
        onSecondaryContainer = Color(0xFF005337),
        tertiary = Color(0xFF454545),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFE8E8E8),
        onTertiaryContainer = Color(0xFF222222),
        background = Color.White,
        onBackground = Color(0xFF111111),
        surface = Color.White,
        onSurface = Color(0xFF111111),
        surfaceVariant = Color(0xFFF0F0F0),
        onSurfaceVariant = Color(0xFF505050),
        outline = Color(0xFF696969),
        outlineVariant = Color(0xFFD4D4D4),
        surfaceDim = Color(0xFFE5E5E5),
        surfaceBright = Color.White,
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFF7F7F7),
        surfaceContainer = Color(0xFFF0F0F0),
        surfaceContainerHigh = Color(0xFFEAEAEA),
        surfaceContainerHighest = Color(0xFFE3E3E3),
        inverseSurface = Color(0xFF151515),
        inverseOnSurface = Color.White,
        inversePrimary = Color(0xFFE3E3E3),
        surfaceTint = Color(0xFF111111),
        error = HarmonyRed,
        onError = Color.White,
        errorContainer = Color(0xFFFFE0E3),
        onErrorContainer = Color(0xFF861222),
    )

fun appearanceColorScheme(palette: AppAppearancePolicy.Palette): androidx.compose.material3.ColorScheme =
    when (palette) {
        AppAppearancePolicy.Palette.LAGOON_LIGHT -> LagoonLightColorScheme
        AppAppearancePolicy.Palette.LAGOON_AMOLED -> LagoonAmoledColorScheme
        AppAppearancePolicy.Palette.BLUE_LIGHT -> BlueLightColorScheme
        AppAppearancePolicy.Palette.BLUE_AMOLED -> BlueAmoledColorScheme
        AppAppearancePolicy.Palette.PORCELAIN_LIGHT -> BrandLightColorScheme
        AppAppearancePolicy.Palette.PORCELAIN_DARK -> BrandDarkColorScheme
        AppAppearancePolicy.Palette.HARMONY_LIGHT -> HarmonyLightColorScheme
    }
