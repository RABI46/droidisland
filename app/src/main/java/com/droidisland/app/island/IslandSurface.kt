package com.droidisland.app.island

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.droidisland.app.model.IslandSettings

@Composable
internal fun islandSurfacePalette(settings: IslandSettings): IslandSurfacePalette =
    IslandSurfacePalette.resolve(settings.designLanguage, settings.glassOpacity, MaterialTheme.colorScheme.primary.toArgb())

/** Same selected surface for legacy pills, compact multi-activities and expanded cards. */
@Composable
internal fun Modifier.islandSurface(
    settings: IslandSettings,
    shape: Shape,
    includeOutline: Boolean = true,
): Modifier {
    val palette = islandSurfacePalette(settings)
    val fill =
        if (palette.gradient) {
            background(Brush.verticalGradient(listOf(Color(palette.top), Color(palette.bottom))), shape)
        } else {
            background(Color(palette.top), shape)
        }
    return when {
        settings.isGlass -> {
            fill.border(1.dp, Color(palette.edge), shape)
        }

        includeOutline && settings.showOutline && !settings.isMaterial3 -> {
            fill.border(settings.outlineThicknessDp.dp, Color.White.copy(alpha = 0.18f), shape)
        }

        else -> {
            fill
        }
    }
}
