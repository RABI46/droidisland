package com.droidisland.app.island

import com.droidisland.app.island.media.MediaBottomWaveOverlay
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.droidisland.app.model.IslandPriority
import com.droidisland.app.model.IslandSettings

/** Shared decoration of primary and secondary legacy cards; their outer motion stays in IslandOverlayRoot. */
@Composable
internal fun LegacyExpandedCardBackground(
    priority: IslandPriority?,
    settings: IslandSettings,
    mediaArt: Bitmap?,
    blurredMediaArt: Bitmap?,
    mediaPlaying: Boolean,
    mediaAccentColor: Color,
    alpha: Float,
    cornerRadius: Dp,
    flashlightBrightnessFraction: Float,
) {
    when {
        priority == IslandPriority.MEDIA && settings.fullCoverAlbumArtBackground && mediaArt != null -> {
            FullCoverAlbumArtCardBackground(mediaArt, alpha, cornerRadius)
        }

        priority == IslandPriority.MEDIA && settings.blurredAlbumArtBackground && mediaArt != null -> {
            BlurredAlbumArtCardBackground(
                bitmap = blurredMediaArt ?: mediaArt,
                alphaProgress = alpha,
                cornerRadius = cornerRadius,
                equalizerMotionEnabled = settings.mediaBlurEqualizer,
                isPlaying = mediaPlaying,
            )
        }

        priority != null -> {
            ExpandedCardAmbientGlow(
                priority = priority,
                mediaAccentColor = mediaAccentColor,
                alphaProgress = alpha,
                designLanguage = settings.designLanguage,
                flashlightBrightnessFraction = flashlightBrightnessFraction,
            )
        }
    }

    if (priority == IslandPriority.MEDIA && settings.mediaWaveAnimation) {
        MediaBottomWaveOverlay(
            accentColor = if (mediaAccentColor != Color.Transparent) mediaAccentColor else Color(0xFF64D2FF),
            isPlaying = mediaPlaying,
            alphaMultiplier = alpha,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
internal fun LegacyExpandedCardContent(
    priority: IslandPriority,
    settings: IslandSettings,
    activity: ExpandedActivity,
    contentAlpha: Float,
    blurFraction: Float,
    onCollapse: () -> Unit,
) {
    val baseVerticalPadding =
        when (priority) {
            IslandPriority.FLASHLIGHT,
            IslandPriority.SCREEN_RECORDING,
            IslandPriority.TIMER,
            IslandPriority.CALL,
            IslandPriority.PROGRESS,
            IslandPriority.FPS,
            IslandPriority.RAM,
            IslandPriority.WEATHER,
            IslandPriority.NETWORK_SPEED,
            IslandPriority.CHARGING,
            -> 12.dp

            IslandPriority.POP_NOTIFICATION -> 16.dp
            else -> 20.dp
        }
    val blurDp = (blurFraction * 15f).dp
    val horizontalPadding = ((if (priority == IslandPriority.FLASHLIGHT) 16.dp else 20.dp) * settings.expandedScale).coerceIn(14.dp, 24.dp)
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(
                    horizontal = horizontalPadding,
                    vertical = (baseVerticalPadding * settings.expandedScale).coerceIn(10.dp, 22.dp),
                ).then(
                    if (blurDp > 0.2.dp) {
                        Modifier.blur(radius = blurDp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                    } else {
                        Modifier
                    },
                ).graphicsLayer {
                    alpha = contentAlpha
                    scaleX = 0.94f + (0.06f * contentAlpha)
                    scaleY = 0.94f + (0.06f * contentAlpha)
                },
    ) {
        ExpandedCardContent(
            activity = activity,
            scale = settings.expandedScale,
            designLanguage = settings.designLanguage,
            onCollapse = onCollapse,
        )
    }
}
