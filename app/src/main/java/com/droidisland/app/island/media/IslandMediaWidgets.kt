package com.droidisland.app.island.media

import com.droidisland.app.island.createBlurredBitmap
import android.graphics.Bitmap
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun EqualizerVisualizer(
    isPlaying: Boolean,
    barColor: Color = Color(0xFFE5E5EA),
    albumArt: Bitmap? = null,
) {
    val blurredArt =
        remember(albumArt) {
            albumArt?.let { createBlurredBitmap(it) ?: it }
        }
    val artImageBitmap =
        remember(blurredArt) {
            blurredArt?.asImageBitmap()
        }

    val h1: Float
    val h2: Float
    val h3: Float
    if (!isPlaying) {
        // Zero CPU usage when paused: render static equalizer bars without triggering infinite frame recompositions
        h1 = 0.3f
        h2 = 0.5f
        h3 = 0.2f
    } else {
        val transition = rememberInfiniteTransition(label = "eq_bars")
        val animH1 by transition.animateFloat(
            initialValue = 0.2f,
            targetValue = 0.9f,
            animationSpec =
                infiniteRepeatable(
                    animation = tween(450, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
            label = "h1",
        )
        val animH2 by transition.animateFloat(
            initialValue = 0.8f,
            targetValue = 0.3f,
            animationSpec =
                infiniteRepeatable(
                    animation = tween(380, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
            label = "h2",
        )
        val animH3 by transition.animateFloat(
            initialValue = 0.3f,
            targetValue = 1f,
            animationSpec =
                infiniteRepeatable(
                    animation = tween(520, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
            label = "h3",
        )
        h1 = animH1
        h2 = animH2
        h3 = animH3
    }

    Canvas(
        modifier =
            Modifier
                .width(13.dp)
                .height(16.dp),
    ) {
        val barWidth = 3.dp.toPx()
        val gap = 2.dp.toPx()
        val corner = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
        val heights = floatArrayOf(h1, h2, h3)

        val barsPath =
            Path().apply {
                for (i in 0 until 3) {
                    val barH = (size.height * heights[i]).coerceAtLeast(3.dp.toPx())
                    val left = i * (barWidth + gap)
                    val top = (size.height - barH) / 2f
                    addRoundRect(
                        RoundRect(
                            left = left,
                            top = top,
                            right = left + barWidth,
                            bottom = top + barH,
                            cornerRadius = corner,
                        ),
                    )
                }
            }

        clipPath(barsPath) {
            if (artImageBitmap != null) {
                drawImage(
                    image = artImageBitmap,
                    dstSize =
                        IntSize(
                            size.width.roundToInt().coerceAtLeast(1),
                            size.height.roundToInt().coerceAtLeast(1),
                        ),
                )
                drawRect(
                    brush =
                        Brush.verticalGradient(
                            colors =
                                listOf(
                                    Color.White.copy(alpha = 0.30f),
                                    Color.White.copy(alpha = 0.08f),
                                ),
                        ),
                )
            } else {
                drawRect(
                    brush =
                        Brush.linearGradient(
                            colors =
                                listOf(
                                    lerp(barColor, Color.White, 0.35f),
                                    barColor,
                                    Color(0xFF64D2FF),
                                    Color(0xFFBF5AF2),
                                ),
                            start = Offset.Zero,
                            end = Offset(size.width, size.height),
                        ),
                )
                drawCircle(
                    brush =
                        Brush.radialGradient(
                            colors =
                                listOf(
                                    Color(0xFFFF375F).copy(alpha = 0.55f),
                                    Color.Transparent,
                                ),
                            center = Offset(size.width * 0.15f, size.height * 0.85f),
                            radius = size.maxDimension * 0.8f,
                        ),
                    radius = size.maxDimension * 0.8f,
                    center = Offset(size.width * 0.15f, size.height * 0.85f),
                )
                drawCircle(
                    brush =
                        Brush.radialGradient(
                            colors =
                                listOf(
                                    Color.White.copy(alpha = 0.45f),
                                    Color.Transparent,
                                ),
                            center = Offset(size.width * 0.85f, size.height * 0.15f),
                            radius = size.maxDimension * 0.7f,
                        ),
                    radius = size.maxDimension * 0.7f,
                    center = Offset(size.width * 0.85f, size.height * 0.15f),
                )
            }
        }
    }
}

@Composable
fun MediaBottomWaveOverlay(
    accentColor: Color,
    isPlaying: Boolean,
    alphaMultiplier: Float = 1f,
    modifier: Modifier = Modifier,
) {
    val waveColor =
        if (accentColor != Color.Transparent) {
            lerp(accentColor, Color.White, 0.14f)
        } else {
            Color(0xFF64D2FF)
        }

    val ampFraction by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.22f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 200f),
        label = "waveAmpFraction",
    )

    val phase =
        if (isPlaying) {
            val transition = rememberInfiniteTransition(label = "media_bottom_wave")
            val p by transition.animateFloat(
                initialValue = 0f,
                targetValue = (2.0 * PI).toFloat(),
                animationSpec =
                    infiniteRepeatable(
                        animation = tween(durationMillis = 3600, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart,
                    ),
                label = "wavePhase",
            )
            p
        } else {
            0.85f
        }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f || alphaMultiplier <= 0.01f) return@Canvas

        val steps = 40
        val stepX = w / steps

        fun buildSineWavePath(
            baseYFraction: Float,
            ampDp: Float,
            freq1: Float,
            phaseMul1: Float,
            freq2: Float,
            phaseMul2: Float,
        ): Path {
            val path = Path()
            val baseY = h * baseYFraction
            val ampPx = ampDp.dp.toPx() * ampFraction
            path.moveTo(0f, h)
            for (i in 0..steps) {
                val x = i * stepX
                val normX = i.toFloat() / steps
                val angle1 = normX * freq1 * (2f * PI.toFloat()) + phase * phaseMul1
                val angle2 = normX * freq2 * (2f * PI.toFloat()) - phase * phaseMul2
                val y = baseY + sin(angle1) * ampPx + sin(angle2) * (ampPx * 0.45f)
                path.lineTo(x, y)
            }
            path.lineTo(w, h)
            path.close()
            return path
        }

        // Back atmospheric wave
        val backWave =
            buildSineWavePath(
                baseYFraction = 0.54f,
                ampDp = 8.5f,
                freq1 = 1.15f,
                phaseMul1 = 1.0f,
                freq2 = 2.1f,
                phaseMul2 = 1.0f,
            )
        drawPath(
            path = backWave,
            brush =
                Brush.verticalGradient(
                    colors =
                        listOf(
                            waveColor.copy(alpha = 0.04f * alphaMultiplier),
                            waveColor.copy(alpha = 0.16f * alphaMultiplier),
                            waveColor.copy(alpha = 0.28f * alphaMultiplier),
                        ),
                    startY = h * 0.42f,
                    endY = h,
                ),
        )

        // Mid harmonic wave
        val midWave =
            buildSineWavePath(
                baseYFraction = 0.65f,
                ampDp = 6.5f,
                freq1 = 1.45f,
                phaseMul1 = -1.0f,
                freq2 = 2.6f,
                phaseMul2 = -1.0f,
            )
        drawPath(
            path = midWave,
            brush =
                Brush.verticalGradient(
                    colors =
                        listOf(
                            waveColor.copy(alpha = 0.08f * alphaMultiplier),
                            waveColor.copy(alpha = 0.24f * alphaMultiplier),
                            waveColor.copy(alpha = 0.38f * alphaMultiplier),
                        ),
                    startY = h * 0.54f,
                    endY = h,
                ),
        )

        // Front crest wave with soft luminous rim
        val frontWave = Path()
        val frontCrest = Path()
        val frontBaseY = h * 0.76f
        val frontAmpPx = 5.0.dp.toPx() * ampFraction
        frontWave.moveTo(0f, h)
        for (i in 0..steps) {
            val x = i * stepX
            val normX = i.toFloat() / steps
            val angle1 = normX * 1.85f * (2f * PI.toFloat()) + phase * 2.0f + 1.1f
            val angle2 = normX * 0.9f * (2f * PI.toFloat()) - phase * 1.0f
            val y = frontBaseY + sin(angle1) * frontAmpPx + sin(angle2) * (frontAmpPx * 0.35f)
            frontWave.lineTo(x, y)
            if (i == 0) frontCrest.moveTo(x, y) else frontCrest.lineTo(x, y)
        }
        frontWave.lineTo(w, h)
        frontWave.close()

        drawPath(
            path = frontWave,
            brush =
                Brush.verticalGradient(
                    colors =
                        listOf(
                            waveColor.copy(alpha = 0.14f * alphaMultiplier),
                            waveColor.copy(alpha = 0.34f * alphaMultiplier),
                            waveColor.copy(alpha = 0.48f * alphaMultiplier),
                        ),
                    startY = h * 0.66f,
                    endY = h,
                ),
        )

        drawPath(
            path = frontCrest,
            color = lerp(waveColor, Color.White, 0.38f).copy(alpha = 0.36f * alphaMultiplier * ampFraction),
            style = Stroke(width = 1.3.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}


@Composable
fun WavyMediaScrubber(
    progress: Float,
    enabled: Boolean,
    isPlaying: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)

    val waveAmpFraction by animateFloatAsState(
        targetValue = if (isPlaying && enabled) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 260f),
        label = "scrubberWaveAmp",
    )

    val phase =
        if (isPlaying && enabled) {
            val transition = rememberInfiniteTransition(label = "wavy_scrubber_phase")
            val p by transition.animateFloat(
                initialValue = 0f,
                targetValue = (2.0 * PI).toFloat(),
                animationSpec =
                    infiniteRepeatable(
                        animation = tween(durationMillis = 1250, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart,
                    ),
                label = "scrubberPhase",
            )
            p
        } else {
            0f
        }

    Canvas(
        modifier =
            modifier
                .then(
                    if (enabled) {
                        Modifier.pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val w = size.width.toFloat()
                                if (w > 0f) {
                                    val frac = (down.position.x / w).coerceIn(0f, 1f)
                                    currentOnValueChange(frac)
                                }
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull() ?: break
                                    if (!change.pressed) break
                                    change.consume()
                                    val currentW = size.width.toFloat()
                                    if (currentW > 0f) {
                                        val frac = (change.position.x / currentW).coerceIn(0f, 1f)
                                        currentOnValueChange(frac)
                                    }
                                }
                                currentOnValueChangeFinished()
                            }
                        }
                    } else {
                        Modifier
                    },
                ),
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val centerY = h / 2f
        val clampedProgress = progress.coerceIn(0f, 1f)
        val thumbX = w * clampedProgress
        val strokeW = 3.2.dp.toPx()
        val wavelengthPx = 20.dp.toPx()
        val maxAmpPx = 2.7.dp.toPx() * waveAmpFraction

        // Inactive flat track from thumbX to w
        if (thumbX < w - 1.dp.toPx()) {
            drawLine(
                color = if (enabled) inactiveColor else inactiveColor.copy(alpha = 0.35f),
                start = Offset(thumbX.coerceAtLeast(0f), centerY),
                end = Offset(w, centerY),
                strokeWidth = strokeW,
                cap = StrokeCap.Round,
            )
        }

        // Active wavy (or flat when paused) track from 0 to thumbX
        if (thumbX > 1.dp.toPx()) {
            if (maxAmpPx < 0.15f) {
                drawLine(
                    color = if (enabled) activeColor else inactiveColor.copy(alpha = 0.5f),
                    start = Offset(0f, centerY),
                    end = Offset(thumbX, centerY),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round,
                )
            } else {
                val wavePath = Path()
                val stepPx = 2.dp.toPx().coerceAtLeast(1.5f)
                var x = 0f
                var first = true
                while (x <= thumbX) {
                    // Taper wave amplitude near the ends so it meets the thumb and start cleanly
                    val distFromStart = (x / 8.dp.toPx()).coerceIn(0f, 1f)
                    val distFromThumb = ((thumbX - x) / 8.dp.toPx()).coerceIn(0f, 1f)
                    val envelope = distFromStart * distFromThumb
                    val angle = (x / wavelengthPx) * (2f * PI.toFloat()) - phase
                    val y = centerY + sin(angle) * maxAmpPx * envelope
                    if (first) {
                        wavePath.moveTo(x, y)
                        first = false
                    } else {
                        wavePath.lineTo(x, y)
                    }
                    x += stepPx
                }
                wavePath.lineTo(thumbX, centerY)
                drawPath(
                    path = wavePath,
                    color = activeColor,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round),
                )
            }
        }

        // Luminous radial glow at the scrub point (replaces solid handle)
        if (enabled) {
            val glowCenter = Offset(thumbX.coerceIn(0f, w), centerY)
            drawCircle(
                brush =
                    Brush.radialGradient(
                        colors =
                            listOf(
                                activeColor.copy(alpha = 0.55f),
                                activeColor.copy(alpha = 0.22f),
                                Color.Transparent,
                            ),
                        center = glowCenter,
                        radius = 11.dp.toPx(),
                    ),
                radius = 11.dp.toPx(),
                center = glowCenter,
            )
            drawCircle(
                brush =
                    Brush.radialGradient(
                        colors =
                            listOf(
                                Color.White.copy(alpha = 0.95f),
                                activeColor.copy(alpha = 0.65f),
                                Color.Transparent,
                            ),
                        center = glowCenter,
                        radius = 5.5.dp.toPx(),
                    ),
                radius = 5.5.dp.toPx(),
                center = glowCenter,
            )
        }
    }
}
