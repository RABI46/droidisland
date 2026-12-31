package com.droidisland.app.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LinearScale
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.droidisland.app.R
import com.droidisland.app.island.media.ExpandedMediaView
import com.droidisland.app.island.IslandStateManager
import com.droidisland.app.island.media.MediaBottomWaveOverlay
import com.droidisland.app.island.createBlurredBitmap
import com.droidisland.app.island.extractMediaAccentColor
import com.droidisland.app.model.IslandSettings
import com.droidisland.app.model.MediaControlAlignment
import com.droidisland.app.model.MediaInfo
import com.droidisland.app.model.MediaLayer
import com.droidisland.app.model.canonicalMediaLayers
import com.droidisland.app.theme.CleanSwitch
import com.droidisland.app.ui.components.CookieIconBox
import com.droidisland.app.ui.components.GroupPosition
import com.droidisland.app.ui.components.SectionHeader
import com.droidisland.app.ui.components.SettingsCardItem
import com.droidisland.app.ui.components.SliderSettingItem
import com.droidisland.app.ui.components.getHorizontalSegmentShape
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaPlayerCustomizationPage(
    settings: IslandSettings,
    onUpdateSettings: ((IslandSettings) -> IslandSettings) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val activeMedia by IslandStateManager.activeMedia.collectAsState()
    val sampleArt =
        remember {
            val b = android.graphics.Bitmap.createBitmap(240, 240, android.graphics.Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(b)
            val paint = android.graphics.Paint()
            paint.shader =
                android.graphics.LinearGradient(
                    0f,
                    0f,
                    240f,
                    240f,
                    intArrayOf(
                        android.graphics.Color.parseColor("#E91E63"),
                        android.graphics.Color.parseColor("#9C27B0"),
                        android.graphics.Color.parseColor("#3F51B5"),
                    ),
                    null,
                    android.graphics.Shader.TileMode.CLAMP,
                )
            canvas.drawRect(0f, 0f, 240f, 240f, paint)
            b
        }
    val dummyMedia =
        remember(sampleArt) {
            MediaInfo(
                packageName = "com.spotify.music",
                title = "Starboy",
                artist = "The Weeknd, Daft Punk",
                isPlaying = true,
                durationMs = 230000L,
                positionMs = 85000L,
                albumArt = sampleArt,
            )
        }
    val currentMedia = activeMedia ?: dummyMedia
    val mediaArt = currentMedia.albumArt ?: currentMedia.appIcon ?: sampleArt
    val mediaAccentColor = remember(mediaArt) { extractMediaAccentColor(mediaArt) }
    val blurredMediaArt =
        remember(mediaArt, settings.blurredAlbumArtBackground) {
            if (settings.blurredAlbumArtBackground && mediaArt != null) createBlurredBitmap(mediaArt) else null
        }

    SettingsListScaffold(
        titleRes = R.string.activity_media,
        onBack = onBack,
        modifier = modifier,
    ) {
        // SECTION 1: PREVIEW
        item {
            SectionHeader(title = stringResource(R.string.section_preview))
        }

        item {
            val previewShape = RoundedCornerShape(28.dp)
            val cardBg =
                when {
                    settings.isMaterial3 -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    settings.isGlass -> Color.Black.copy(alpha = (settings.glassOpacity / 100f).coerceIn(0.15f, 0.95f))
                    else -> Color(0xFF121214)
                }

            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(188.dp)
                        .clip(previewShape)
                        .background(cardBg),
            ) {
                if (settings.fullCoverAlbumArtBackground && mediaArt != null) {
                    Image(
                        bitmap = mediaArt.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    alpha = 0.85f
                                },
                    )
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colorStops =
                                            arrayOf(
                                                0.0f to Color.Black.copy(alpha = 0.90f),
                                                0.40f to Color.Black.copy(alpha = 0.64f),
                                                0.78f to Color.Black.copy(alpha = 0.46f),
                                                1.0f to Color.Black.copy(alpha = 0.58f),
                                            ),
                                    ),
                                ),
                    )
                } else if (settings.blurredAlbumArtBackground && mediaArt != null) {
                    Image(
                        bitmap = (blurredMediaArt ?: mediaArt).asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = 1.35f
                                    scaleY = 1.35f
                                    alpha = 0.78f
                                },
                    )
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.38f)),
                    )
                }

                if (settings.mediaWaveAnimation) {
                    MediaBottomWaveOverlay(
                        accentColor = if (mediaAccentColor != Color.Transparent) mediaAccentColor else Color(0xFF64D2FF),
                        isPlaying = currentMedia.isPlaying,
                        alphaMultiplier = 1f,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                ) {
                    ExpandedMediaView(
                        media = currentMedia,
                        onCollapse = {},
                        scale = 1.0f,
                        spinningAlbumArt = settings.spinningAlbumArt,
                        wavyProgressBar = settings.wavyProgressBar,
                        showMediaLyrics = settings.showMediaLyrics,
                        designLanguage = settings.designLanguage,
                        mediaControlAlignment = settings.mediaControlAlignment,
                        mediaLayersOrder = settings.mediaLayersOrder,
                        mediaControlsScale = settings.mediaControlsScale,
                        mediaLyricsScale = settings.mediaLyricsScale,
                    )
                }
            }
        }

        // SECTION 2: CONTROLS ALIGNMENT
        item {
            SectionHeader(title = stringResource(R.string.section_controls_alignment))
        }

        item {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                val alignments =
                    listOf(
                        MediaControlAlignment.LEFT to stringResource(R.string.option_left),
                        MediaControlAlignment.CENTER to stringResource(R.string.option_center),
                        MediaControlAlignment.RIGHT to stringResource(R.string.option_right),
                    )
                alignments.forEachIndexed { index, (key, label) ->
                    val isSelected = settings.mediaControlAlignment == key
                    val shape = getHorizontalSegmentShape(index, alignments.size, isSelected)
                    val backgroundColor by animateColorAsState(
                        targetValue =
                            if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            },
                        label = "align_bg",
                    )
                    val contentColor by animateColorAsState(
                        targetValue =
                            if (isSelected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        label = "align_text",
                    )

                    Surface(
                        modifier =
                            Modifier
                                .weight(1f)
                                .clip(shape)
                                .clickable {
                                    onUpdateSettings { it.copy(mediaControlAlignment = key) }
                                },
                        shape = shape,
                        color = backgroundColor,
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = contentColor,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        // SECTION 3: LAYER ORDER
        item {
            SectionHeader(title = stringResource(R.string.section_layer_order))
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                val currentOrder = canonicalMediaLayers(settings.mediaLayersOrder)
                currentOrder.forEachIndexed { index, layerKey ->
                    val position =
                        when {
                            currentOrder.size == 1 -> GroupPosition.SINGLE
                            index == 0 -> GroupPosition.TOP
                            index == currentOrder.size - 1 -> GroupPosition.BOTTOM
                            else -> GroupPosition.MIDDLE
                        }

                    val (title, icon) =
                        when (layerKey) {
                            MediaLayer.COVER_AND_TITLE -> stringResource(R.string.layer_cover_title) to Icons.Default.Album
                            MediaLayer.SLIDER -> stringResource(R.string.layer_slider) to Icons.Default.LinearScale
                            MediaLayer.CONTROLS -> stringResource(R.string.layer_controls) to Icons.Default.PlayCircleOutline
                        }

                    SettingsCardItem(position = position) {
                        ListItem(
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            headlineContent = { Text(title, fontWeight = FontWeight.SemiBold) },
                            leadingContent = {
                                CookieIconBox(icon = icon)
                            },
                            trailingContent = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            if (index > 0) {
                                                val newOrder = currentOrder.toMutableList()
                                                val temp = newOrder[index]
                                                newOrder[index] = newOrder[index - 1]
                                                newOrder[index - 1] = temp
                                                onUpdateSettings { it.copy(mediaLayersOrder = newOrder) }
                                            }
                                        },
                                        enabled = index > 0,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.KeyboardArrowUp,
                                            contentDescription = stringResource(R.string.cd_move_up),
                                            tint =
                                                if (index >
                                                    0
                                                ) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                                                },
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            if (index < currentOrder.size - 1) {
                                                val newOrder = currentOrder.toMutableList()
                                                val temp = newOrder[index]
                                                newOrder[index] = newOrder[index + 1]
                                                newOrder[index + 1] = temp
                                                onUpdateSettings { it.copy(mediaLayersOrder = newOrder) }
                                            }
                                        },
                                        enabled = index < currentOrder.size - 1,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.KeyboardArrowDown,
                                            contentDescription = stringResource(R.string.cd_move_down),
                                            tint =
                                                if (index <
                                                    currentOrder.size - 1
                                                ) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                                                },
                                        )
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }

        // SECTION 4: OPTIONS & ANIMATIONS
        item {
            SectionHeader(title = stringResource(R.string.section_options_animations))
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                SettingsCardItem(position = GroupPosition.TOP, isActive = settings.mediaWaveAnimation) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(stringResource(R.string.option_ambient_wave), fontWeight = FontWeight.SemiBold) },
                        leadingContent = {
                            Icon(
                                Icons.Default.GraphicEq,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        trailingContent = {
                            CleanSwitch(
                                checked = settings.mediaWaveAnimation,
                                onCheckedChange = { enabled ->
                                    onUpdateSettings { it.copy(mediaWaveAnimation = enabled) }
                                },
                            )
                        },
                    )
                }

                SettingsCardItem(position = GroupPosition.MIDDLE, isActive = settings.wavyProgressBar) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(stringResource(R.string.option_wavy_scrubber), fontWeight = FontWeight.SemiBold) },
                        leadingContent = {
                            Icon(
                                Icons.Default.LinearScale,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        trailingContent = {
                            CleanSwitch(
                                checked = settings.wavyProgressBar,
                                onCheckedChange = { enabled ->
                                    onUpdateSettings { it.copy(wavyProgressBar = enabled) }
                                },
                            )
                        },
                    )
                }

                SettingsCardItem(position = GroupPosition.MIDDLE, isActive = settings.spinningAlbumArt) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = {
                            Text(
                                stringResource(R.string.option_spinning_vinyl),
                                fontWeight = FontWeight.SemiBold,
                            )
                        },
                        leadingContent = {
                            Icon(Icons.Default.Album, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        },
                        trailingContent = {
                            CleanSwitch(
                                checked = settings.spinningAlbumArt,
                                onCheckedChange = { enabled ->
                                    onUpdateSettings { it.copy(spinningAlbumArt = enabled) }
                                },
                            )
                        },
                    )
                }

                SettingsCardItem(position = GroupPosition.MIDDLE, isActive = settings.showMediaLyrics) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = {
                            Text(
                                stringResource(R.string.option_karaoke_lyrics),
                                fontWeight = FontWeight.SemiBold,
                            )
                        },
                        supportingContent = { Text(stringResource(R.string.privacy_online_lyrics_detail)) },
                        leadingContent = {
                            Icon(
                                Icons.Default.Subtitles,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        trailingContent = {
                            CleanSwitch(
                                checked = settings.showMediaLyrics,
                                onCheckedChange = { enabled ->
                                    onUpdateSettings { it.copy(showMediaLyrics = enabled) }
                                },
                            )
                        },
                    )
                }

                SettingsCardItem(position = GroupPosition.MIDDLE, isActive = settings.blurredAlbumArtBackground) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = {
                            Text(
                                stringResource(R.string.option_blurred_background),
                                fontWeight = FontWeight.SemiBold,
                            )
                        },
                        leadingContent = {
                            Icon(
                                Icons.Default.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        trailingContent = {
                            CleanSwitch(
                                checked = settings.blurredAlbumArtBackground,
                                onCheckedChange = { blurred ->
                                    onUpdateSettings {
                                        it.copy(
                                            blurredAlbumArtBackground = blurred,
                                            fullCoverAlbumArtBackground = if (blurred) false else it.fullCoverAlbumArtBackground,
                                        )
                                    }
                                },
                            )
                        },
                    )
                }

                SettingsCardItem(position = GroupPosition.MIDDLE, isActive = settings.fullCoverAlbumArtBackground) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(stringResource(R.string.option_full_cover), fontWeight = FontWeight.SemiBold) },
                        leadingContent = {
                            Icon(Icons.Default.Image, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        },
                        trailingContent = {
                            CleanSwitch(
                                checked = settings.fullCoverAlbumArtBackground,
                                onCheckedChange = { fullCover ->
                                    onUpdateSettings {
                                        it.copy(
                                            fullCoverAlbumArtBackground = fullCover,
                                            blurredAlbumArtBackground = if (fullCover) false else it.blurredAlbumArtBackground,
                                        )
                                    }
                                },
                            )
                        },
                    )
                }

                SettingsCardItem(position = GroupPosition.BOTTOM, isActive = settings.mediaBlurEqualizer) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = {
                            Text(
                                stringResource(R.string.option_album_equalizer),
                                fontWeight = FontWeight.SemiBold,
                            )
                        },
                        leadingContent = {
                            Icon(
                                Icons.Default.GraphicEq,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        trailingContent = {
                            CleanSwitch(
                                checked = settings.mediaBlurEqualizer,
                                onCheckedChange = { enabled ->
                                    onUpdateSettings { it.copy(mediaBlurEqualizer = enabled) }
                                },
                            )
                        },
                    )
                }
            }
        }

        // SECTION 5: SIZING
        item {
            SectionHeader(title = stringResource(R.string.section_sizing))
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                SettingsCardItem(position = GroupPosition.TOP) {
                    SliderSettingItem(
                        label = stringResource(R.string.sizing_controls),
                        value = settings.mediaControlsScale,
                        unit = "x",
                        valueRange = 0.7f..1.4f,
                        steps = 6,
                        onValueChange = {
                            onUpdateSettings { s -> s.copy(mediaControlsScale = (it * 10).roundToInt() / 10f) }
                        },
                    )
                }

                SettingsCardItem(position = GroupPosition.BOTTOM) {
                    SliderSettingItem(
                        label = stringResource(R.string.sizing_lyrics),
                        value = settings.mediaLyricsScale,
                        unit = "x",
                        valueRange = 0.7f..1.4f,
                        steps = 6,
                        onValueChange = {
                            onUpdateSettings { s -> s.copy(mediaLyricsScale = (it * 10).roundToInt() / 10f) }
                        },
                    )
                }
            }
        }
    }
}
