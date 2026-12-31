package com.droidisland.app.island.media

import com.droidisland.app.island.BouncyIconButton
import com.droidisland.app.island.IslandStateManager
import com.droidisland.app.island.LocalIslandGlassEnabled
import com.droidisland.app.island.M3CloverShape
import com.droidisland.app.island.M3CookieShape
import com.droidisland.app.island.extractMediaAccentColor
import com.droidisland.app.island.formatDuration
import com.droidisland.app.island.glassButtonHighlight
import com.droidisland.app.island.launchAppOrIntent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.droidisland.app.R
import com.droidisland.app.model.DEFAULT_MEDIA_LAYERS
import com.droidisland.app.model.DesignLanguage
import com.droidisland.app.model.MediaControlAlignment
import com.droidisland.app.model.MediaInfo
import com.droidisland.app.model.MediaLayer
import com.droidisland.app.model.canonicalMediaLayers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpandedMediaView(
    media: MediaInfo?,
    onCollapse: () -> Unit,
    scale: Float = 1.0f,
    spinningAlbumArt: Boolean = false,
    wavyProgressBar: Boolean = true,
    showMediaLyrics: Boolean = false,
    designLanguage: DesignLanguage = DesignLanguage.DROIDBUBBLE,
    mediaControlAlignment: MediaControlAlignment = MediaControlAlignment.CENTER,
    mediaLayersOrder: List<MediaLayer> = DEFAULT_MEDIA_LAYERS,
    mediaControlsScale: Float = 1.0f,
    mediaLyricsScale: Float = 1.0f,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var isSeeking by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }
    var isSeekPending by remember { mutableStateOf(false) }

    val rawDuration = media?.durationMs ?: 0L
    val hasValidDuration = rawDuration > 0L
    val duration = if (hasValidDuration) rawDuration else 0L

    var livePosition by remember(media?.packageName, media?.title) {
        mutableLongStateOf(media?.computeCurrentPosition() ?: 0L)
    }

    LaunchedEffect(media?.isPlaying, media?.positionMs, media?.lastPositionUpdateTimeMs, isSeeking, isSeekPending) {
        if (!isSeeking && !isSeekPending) {
            livePosition = media?.computeCurrentPosition() ?: 0L
            if (media?.isPlaying == true) {
                while (isActive) {
                    kotlinx.coroutines.delay(180)
                    if (!isSeeking && !isSeekPending) {
                        livePosition = media?.computeCurrentPosition() ?: 0L
                    }
                }
            }
        }
    }

    val currentPosition =
        when {
            isSeeking -> if (hasValidDuration) (scrubFraction * duration).toLong().coerceIn(0L, duration) else livePosition
            else -> livePosition
        }

    val sliderProgress =
        when {
            isSeeking -> scrubFraction
            hasValidDuration -> (livePosition.toFloat() / duration).coerceIn(0f, 1f)
            else -> 0f
        }

    val displayArt = media?.albumArt ?: media?.appIcon
    val mediaAccentColor = remember(displayArt) { extractMediaAccentColor(displayArt) }

    val controlsTint =
        if (mediaAccentColor != Color.Transparent) {
            lerp(Color(0xFFE5E5EA), mediaAccentColor, 0.40f)
        } else {
            Color(0xFFE5E5EA)
        }

    val sliderActiveTint =
        if (mediaAccentColor != Color.Transparent) {
            lerp(Color.White, mediaAccentColor, 0.28f)
        } else {
            Color.White
        }

    val playButtonBg = sliderActiveTint.copy(alpha = 0.10f)

    val playButtonIconTint = Color.White

    val eqTint =
        if (mediaAccentColor != Color.Transparent) {
            lerp(Color(0xFFE5E5EA), mediaAccentColor, 0.50f)
        } else {
            Color(0xFFE5E5EA)
        }

    val sliderInactiveTint =
        if (mediaAccentColor != Color.Transparent) {
            lerp(Color(0xFF2C2C2E), mediaAccentColor, 0.22f)
        } else {
            Color(0xFF2C2C2E)
        }

    val durationTextTint =
        if (mediaAccentColor != Color.Transparent) {
            lerp(Color(0xFF8E8E93), mediaAccentColor, 0.35f)
        } else {
            Color(0xFF8E8E93)
        }

    val artSize = (54.dp * scale).coerceIn(40.dp, 64.dp)
    val headerGap = (14.dp * scale).coerceIn(8.dp, 16.dp)
    val titleSize = (17 * scale).coerceIn(14f, 19f).sp
    val artistSize = (13 * scale).coerceIn(11.5f, 15f).sp
    val sliderGapTop = (8.dp * scale).coerceIn(4.dp, 10.dp)
    val sliderGapBottom = (4.dp * scale).coerceIn(2.dp, 8.dp)
    val controlsScale = scale * mediaControlsScale
    val lyricsScale = scale * mediaLyricsScale
    val prevNextSize = (42.dp * controlsScale).coerceIn(26.dp, 62.dp)
    val prevNextIcon = (24.dp * controlsScale).coerceIn(14.dp, 38.dp)
    val playBtnSize = (50.dp * controlsScale).coerceIn(32.dp, 72.dp)
    val playBtnIcon = (30.dp * controlsScale).coerceIn(18.dp, 46.dp)
    val controlsGap = (20.dp * controlsScale).coerceIn(8.dp, 32.dp)

    val isPlaying = media?.isPlaying == true
    val vinylFraction by animateFloatAsState(
        targetValue = if (spinningAlbumArt && isPlaying) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 300f),
        label = "vinylFraction",
    )
    val artCornerRadius = 12.dp + ((artSize / 2f) - 12.dp) * vinylFraction
    val vinylRotation = remember { Animatable(0f) }
    LaunchedEffect(spinningAlbumArt, isPlaying) {
        if (spinningAlbumArt && isPlaying) {
            while (isActive) {
                val startRot = vinylRotation.value % 360f
                vinylRotation.snapTo(startRot)
                vinylRotation.animateTo(
                    targetValue = startRot + 360f,
                    animationSpec = tween(durationMillis = 9000, easing = LinearEasing),
                )
            }
        }
    }

    val resolvedLayers = canonicalMediaLayers(mediaLayersOrder)

    val trackKey = "${media?.packageName.orEmpty()}|${media?.title.orEmpty()}|${media?.artist.orEmpty()}"
    var shownArt by remember { mutableStateOf(displayArt) }
    var lastTrackKey by remember { mutableStateOf(trackKey) }
    val artFlipRotationY = remember { Animatable(0f) }

    LaunchedEffect(trackKey) {
        if (trackKey != lastTrackKey) {
            lastTrackKey = trackKey
            val targetArt = displayArt
            artFlipRotationY.snapTo(0f)
            val swapJob =
                launch {
                    kotlinx.coroutines.delay(175L)
                    shownArt = targetArt
                }
            artFlipRotationY.animateTo(
                targetValue = 738f,
                animationSpec = tween(durationMillis = 390, easing = CubicBezierEasing(0.22f, 0.90f, 0.30f, 1.0f)),
            )
            swapJob.cancel()
            shownArt = targetArt
            artFlipRotationY.animateTo(
                targetValue = 720f,
                animationSpec = spring(dampingRatio = 0.56f, stiffness = 460f),
            )
            artFlipRotationY.snapTo(0f)
        }
    }

    LaunchedEffect(displayArt) {
        if (!artFlipRotationY.isRunning) {
            shownArt = displayArt
        }
    }

    val headerLayer: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier =
                    Modifier
                        .size(artSize)
                        .graphicsLayer {
                            cameraDistance = 12f * density
                            rotationY = artFlipRotationY.value
                            if (spinningAlbumArt || vinylFraction > 0.01f) {
                                rotationZ = vinylRotation.value * vinylFraction
                            }
                        }.clip(RoundedCornerShape(artCornerRadius))
                        .background(Color(0xFF212121))
                        .clickable {
                            launchAppOrIntent(context, media?.packageName, media?.sessionActivity)
                            onCollapse()
                        },
                contentAlignment = Alignment.Center,
            ) {
                if (shownArt != null) {
                    Image(
                        bitmap = shownArt!!.asImageBitmap(),
                        contentDescription = stringResource(R.string.cd_cover_art),
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Radio,
                        contentDescription = null,
                        tint = Color(0xFFA1A1AA),
                        modifier = Modifier.size((28.dp * scale).coerceIn(20.dp, 32.dp)),
                    )
                }

                if (vinylFraction > 0.02f) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val r = size.minDimension / 2f
                        drawCircle(
                            color = Color.White.copy(alpha = 0.22f * vinylFraction),
                            radius = r - 1.dp.toPx(),
                            style = Stroke(width = 1.2.dp.toPx()),
                        )
                        drawCircle(
                            color = Color.Black.copy(alpha = 0.28f * vinylFraction),
                            radius = r * 0.68f,
                            style = Stroke(width = 1.dp.toPx()),
                        )
                        drawCircle(
                            color = Color(0xFF141416).copy(alpha = 0.90f * vinylFraction),
                            radius = 6.dp.toPx() * vinylFraction,
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.65f * vinylFraction),
                            radius = 2.2.dp.toPx() * vinylFraction,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(headerGap))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = media?.title?.ifBlank { "No Media Playing" } ?: "No Media Playing",
                    color = Color.White,
                    fontSize = titleSize,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier =
                        Modifier.basicMarquee(
                            iterations = Int.MAX_VALUE,
                            initialDelayMillis = 1000,
                            velocity = 30.dp,
                        ),
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = media?.artist?.ifBlank { "Unknown Artist" } ?: "Unknown Artist",
                    color = Color(0xFFA1A1AA),
                    fontSize = artistSize,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    modifier =
                        Modifier.basicMarquee(
                            iterations = Int.MAX_VALUE,
                            initialDelayMillis = 1500,
                            velocity = 26.dp,
                        ),
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            EqualizerVisualizer(
                isPlaying = media?.isPlaying == true,
                barColor = eqTint,
                albumArt = displayArt,
            )
        }
    }

    val sliderLayer: @Composable () -> Unit = {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = formatDuration(currentPosition),
                color = durationTextTint,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )

            Spacer(modifier = Modifier.width(10.dp))

            WavyMediaScrubber(
                progress = sliderProgress,
                enabled = hasValidDuration,
                isPlaying = wavyProgressBar && isPlaying && !isSeeking,
                activeColor = sliderActiveTint,
                inactiveColor = sliderInactiveTint,
                onValueChange = { frac ->
                    isSeeking = true
                    scrubFraction = frac
                },
                onValueChangeFinished = {
                    if (hasValidDuration) {
                        val seekTargetMs = (scrubFraction * duration).toLong().coerceIn(0L, duration)
                        livePosition = seekTargetMs
                        isSeekPending = true
                        isSeeking = false
                        IslandStateManager.onSeekTo?.invoke(seekTargetMs)
                        coroutineScope.launch {
                            kotlinx.coroutines.delay(650)
                            isSeekPending = false
                        }
                    } else {
                        isSeeking = false
                    }
                },
                modifier =
                    Modifier
                        .weight(1f)
                        .height(22.dp),
            )

            Spacer(modifier = Modifier.width(10.dp))

            Text(
                text = if (hasValidDuration) formatDuration(duration) else "--:--",
                color = durationTextTint,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }

    val controlsLayer: @Composable () -> Unit = {
        val controlsBoxAlignment =
            when (mediaControlAlignment) {
                MediaControlAlignment.LEFT -> Alignment.CenterStart
                MediaControlAlignment.RIGHT -> Alignment.CenterEnd
                MediaControlAlignment.CENTER -> Alignment.Center
            }
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (mediaControlAlignment == MediaControlAlignment.CENTER) 0.dp else 4.dp),
            contentAlignment = controlsBoxAlignment,
        ) {
            val isMediaPlaying = media?.isPlaying == true
            val cloverRotation = remember { Animatable(if (isMediaPlaying) 45f else 0f) }
            LaunchedEffect(isMediaPlaying) {
                cloverRotation.animateTo(
                    targetValue = if (isMediaPlaying) 45f else 0f,
                    animationSpec =
                        spring(
                            dampingRatio = 0.55f,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                )
            }
            val playBtnShape = if (designLanguage == DesignLanguage.MATERIAL3) M3CloverShape else CircleShape
            val cloverRot = if (designLanguage == DesignLanguage.MATERIAL3) cloverRotation.value else 0f
            val prevNextShape = if (designLanguage == DesignLanguage.MATERIAL3) M3CookieShape else CircleShape
            val prevNextModifier =
                if (designLanguage == DesignLanguage.MATERIAL3) {
                    Modifier
                        .size(prevNextSize)
                        .clip(prevNextShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                } else {
                    Modifier.size(prevNextSize)
                }

            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BouncyIconButton(
                    onClick = { IslandStateManager.onSkipPrevious?.invoke() },
                    modifier = prevNextModifier,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FastRewind,
                        contentDescription = stringResource(R.string.cd_previous),
                        tint = controlsTint,
                        modifier = Modifier.size(prevNextIcon),
                    )
                }

                Spacer(modifier = Modifier.width(controlsGap))

                val playTapBounce = remember { Animatable(1f) }
                BouncyIconButton(
                    onClick = {
                        IslandStateManager.onPlayPause?.invoke()
                        coroutineScope.launch {
                            playTapBounce.snapTo(1f)
                            playTapBounce.animateTo(
                                targetValue = 0.84f,
                                animationSpec = tween(durationMillis = 70, easing = FastOutSlowInEasing),
                            )
                            playTapBounce.animateTo(
                                targetValue = 1f,
                                animationSpec = spring(dampingRatio = 0.42f, stiffness = 520f),
                            )
                        }
                    },
                    modifier =
                        Modifier
                            .size(playBtnSize)
                            .graphicsLayer {
                                rotationZ = cloverRot
                                scaleX = playTapBounce.value
                                scaleY = playTapBounce.value
                            }.clip(playBtnShape)
                            .background(playButtonBg)
                            .glassButtonHighlight(enabled = LocalIslandGlassEnabled.current, shape = playBtnShape),
                ) {
                    Icon(
                        imageVector = if (media?.isPlaying == true) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.cd_play_pause),
                        tint = playButtonIconTint,
                        modifier =
                            Modifier
                                .size(playBtnIcon)
                                .graphicsLayer {
                                    rotationZ = -cloverRot
                                },
                    )
                }

                Spacer(modifier = Modifier.width(controlsGap))

                BouncyIconButton(
                    onClick = { IslandStateManager.onSkipNext?.invoke() },
                    modifier = prevNextModifier,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FastForward,
                        contentDescription = stringResource(R.string.cd_next),
                        tint = controlsTint,
                        modifier = Modifier.size(prevNextIcon),
                    )
                }
            }
        }
    }

    val allLyrics by LyricsManager.currentLyrics.collectAsState()
    val activeLyricLine =
        remember(allLyrics, currentPosition, showMediaLyrics) {
            if (showMediaLyrics && allLyrics.isNotEmpty()) {
                LyricsManager.getCurrentLine(allLyrics, currentPosition)
            } else {
                null
            }
        }

    val lyricsLayer: @Composable () -> Unit = {
        if (activeLyricLine != null) {
            val lyricHighlightTint =
                if (mediaAccentColor != Color.Transparent) {
                    lerp(Color.White, mediaAccentColor, 0.30f)
                } else {
                    Color.White
                }
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(
                    targetState = activeLyricLine.text,
                    transitionSpec = {
                        (
                            slideInVertically(
                                initialOffsetY = { fullHeight -> (fullHeight * 0.95f).toInt() },
                                animationSpec = tween(durationMillis = 360, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)),
                            ) + fadeIn(tween(durationMillis = 300, easing = FastOutSlowInEasing))
                        ) togetherWith
                            (
                                slideOutVertically(
                                    targetOffsetY = { fullHeight -> -(fullHeight * 0.95f).toInt() },
                                    animationSpec = tween(durationMillis = 320, easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)),
                                ) + fadeOut(tween(durationMillis = 260, easing = FastOutSlowInEasing))
                            )
                    },
                    label = "karaokeLineTransition",
                ) { lineText ->
                    val blurRadius by transition.animateDp(
                        transitionSpec = { tween(durationMillis = 320, easing = FastOutSlowInEasing) },
                        label = "karaokeBlur",
                    ) { state ->
                        when (state) {
                            EnterExitState.Visible -> 0.dp
                            EnterExitState.PreEnter -> 6.dp
                            EnterExitState.PostExit -> 6.dp
                        }
                    }
                    Row(
                        modifier =
                            Modifier
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .then(
                                    if (blurRadius > 0.1.dp) {
                                        Modifier.blur(blurRadius, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                                    } else {
                                        Modifier
                                    },
                                ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.MusicNote,
                            contentDescription = null,
                            tint = lyricHighlightTint.copy(alpha = 0.85f),
                            modifier = Modifier.size((14.dp * lyricsScale).coerceIn(9.dp, 24.dp)),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = lineText,
                            color = lyricHighlightTint,
                            fontSize = (13.8f * lyricsScale).coerceIn(9.5f, 24f).sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            modifier =
                                Modifier.basicMarquee(
                                    iterations = Int.MAX_VALUE,
                                    initialDelayMillis = 900,
                                    velocity = 28.dp,
                                ),
                        )
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        resolvedLayers.forEach { layerKey ->
            when (layerKey) {
                MediaLayer.COVER_AND_TITLE -> {
                    headerLayer()
                    if (activeLyricLine != null) {
                        lyricsLayer()
                    }
                }

                MediaLayer.SLIDER -> {
                    sliderLayer()
                }

                MediaLayer.CONTROLS -> {
                    controlsLayer()
                }
            }
        }
    }
}
