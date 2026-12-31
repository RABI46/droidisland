package com.droidisland.app.island

import android.graphics.Bitmap
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.droidisland.app.model.DesignLanguage
import com.droidisland.app.model.IslandPriority
import kotlinx.coroutines.launch

private val blurredBitmapCache = java.util.WeakHashMap<Bitmap, Bitmap>()

fun createBlurredBitmap(
    src: Bitmap,
    blurRadius: Int = 14,
    scaleFraction: Float = 0.20f,
): Bitmap? {
    if (src.isRecycled) return null
    synchronized(blurredBitmapCache) {
        blurredBitmapCache[src]?.let { if (!it.isRecycled) return it }
    }
    return try {
        val w = (src.width * scaleFraction).toInt().coerceAtLeast(16)
        val h = (src.height * scaleFraction).toInt().coerceAtLeast(16)
        val scaled = Bitmap.createScaledBitmap(src, w, h, true)
        val mutable = scaled.copy(Bitmap.Config.ARGB_8888, true)
        if (scaled != src && scaled != mutable && !scaled.isRecycled) {
            scaled.recycle()
        }
        fastBoxBlur(mutable, blurRadius.coerceIn(3, 25))
        synchronized(blurredBitmapCache) {
            blurredBitmapCache[src] = mutable
        }
        mutable
    } catch (_: Throwable) {
        null
    }
}

private fun fastBoxBlur(
    bitmap: Bitmap,
    radius: Int,
) {
    val width = bitmap.width
    val height = bitmap.height
    val pixels = IntArray(width * height)
    bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

    val wm = width - 1
    val hm = height - 1
    val wh = width * height
    val div = radius + radius + 1

    val r = IntArray(wh)
    val g = IntArray(wh)
    val b = IntArray(wh)
    val vmin = IntArray(maxOf(width, height))

    var yw = 0
    var yi = 0

    for (y in 0 until height) {
        var rsum = 0
        var gsum = 0
        var bsum = 0
        for (i in -radius..radius) {
            val p = pixels[yi + minOf(wm, maxOf(i, 0))]
            rsum += (p shr 16) and 0xff
            gsum += (p shr 8) and 0xff
            bsum += p and 0xff
        }
        for (x in 0 until width) {
            r[yi] = rsum / div
            g[yi] = gsum / div
            b[yi] = bsum / div

            if (y == 0) {
                vmin[x] = minOf(x + radius + 1, wm)
            }
            val p1 = pixels[yw + vmin[x]]
            val p2 = pixels[yw + maxOf(x - radius, 0)]

            rsum += ((p1 shr 16) and 0xff) - ((p2 shr 16) and 0xff)
            gsum += ((p1 shr 8) and 0xff) - ((p2 shr 8) and 0xff)
            bsum += (p1 and 0xff) - (p2 and 0xff)
            yi++
        }
        yw += width
    }

    for (x in 0 until width) {
        var rsum = 0
        var gsum = 0
        var bsum = 0
        for (i in -radius..radius) {
            yi = maxOf(0, minOf(hm, i)) * width + x
            rsum += r[yi]
            gsum += g[yi]
            bsum += b[yi]
        }
        yi = x
        for (y in 0 until height) {
            pixels[yi] = (0xff shl 24) or ((rsum / div) shl 16) or ((gsum / div) shl 8) or (bsum / div)
            if (x == 0) {
                vmin[y] = minOf(y + radius + 1, hm) * width
            }
            val p1 = x + vmin[y]
            val p2 = x + maxOf(y - radius, 0) * width

            rsum += r[p1] - r[p2]
            gsum += g[p1] - g[p2]
            bsum += b[p1] - b[p2]

            yi += width
        }
    }

    bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
}

private val accentColorCache = java.util.WeakHashMap<Bitmap, Color>()

fun extractMediaAccentColor(bitmap: Bitmap?): Color {
    if (bitmap == null) return Color.Transparent
    synchronized(accentColorCache) {
        accentColorCache[bitmap]?.let { return it }
    }
    return try {
        // Sample with a small 16x16 scaled bitmap for ultra-fast, smooth calculation without JNI pixel bottlenecks
        val scaled =
            if (bitmap.width > 16 || bitmap.height > 16) {
                Bitmap.createScaledBitmap(bitmap, 16, 16, false)
            } else {
                bitmap
            }
        val pixels = IntArray(scaled.width * scaled.height)
        scaled.getPixels(pixels, 0, scaled.width, 0, 0, scaled.width, scaled.height)
        if (scaled != bitmap && !scaled.isRecycled) {
            scaled.recycle()
        }

        var redSum = 0L
        var greenSum = 0L
        var blueSum = 0L
        var count = 0L

        for (pixel in pixels) {
            val a = (pixel shr 24) and 0xff
            if (a > 60) {
                redSum += (pixel shr 16) and 0xff
                greenSum += (pixel shr 8) and 0xff
                blueSum += pixel and 0xff
                count++
            }
        }

        val color =
            if (count > 0L) {
                val avgR = (redSum / count).toInt().coerceIn(0, 255)
                val avgG = (greenSum / count).toInt().coerceIn(0, 255)
                val avgB = (blueSum / count).toInt().coerceIn(0, 255)
                Color(avgR, avgG, avgB)
            } else {
                Color.Transparent
            }

        synchronized(accentColorCache) {
            accentColorCache[bitmap] = color
        }
        color
    } catch (_: Exception) {
        Color.Transparent
    }
}

internal val LocalIslandHapticsEnabled = androidx.compose.runtime.compositionLocalOf { true }
internal val LocalIslandGlassEnabled = androidx.compose.runtime.compositionLocalOf { false }
internal val LocalIslandDiscreet = androidx.compose.runtime.compositionLocalOf { false }

private fun glassButtonHighlightBorder(): BorderStroke =
    BorderStroke(
        width = 0.85.dp,
        brush =
            Brush.verticalGradient(
                colorStops =
                    arrayOf(
                        0.0f to Color.White.copy(alpha = 0.42f),
                        0.22f to Color.White.copy(alpha = 0.04f),
                        0.50f to Color.Transparent,
                        0.78f to Color.White.copy(alpha = 0.04f),
                        1.0f to Color.White.copy(alpha = 0.34f),
                    ),
            ),
    )

internal fun Modifier.glassButtonHighlight(
    enabled: Boolean,
    shape: Shape = CircleShape,
): Modifier =
    if (!enabled) {
        this
    } else {
        this.border(
            width = 0.85.dp,
            brush =
                Brush.verticalGradient(
                    colorStops =
                        arrayOf(
                            0.0f to Color.White.copy(alpha = 0.42f),
                            0.22f to Color.White.copy(alpha = 0.04f),
                            0.50f to Color.Transparent,
                            0.78f to Color.White.copy(alpha = 0.04f),
                            1.0f to Color.White.copy(alpha = 0.34f),
                        ),
                ),
            shape = shape,
        )
    }

@Composable
internal fun ExpandedCardAmbientGlow(
    priority: IslandPriority,
    mediaAccentColor: Color,
    alphaProgress: Float,
    designLanguage: DesignLanguage,
    flashlightBrightnessFraction: Float = 1f,
    modifier: Modifier = Modifier,
) {
    if (alphaProgress <= 0.01f) return
    if (designLanguage == DesignLanguage.MATERIAL3 && priority != IslandPriority.MEDIA && priority != IslandPriority.FLASHLIGHT) return

    val animatedFlashFraction by animateFloatAsState(
        targetValue = flashlightBrightnessFraction.coerceIn(0.2f, 1f),
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f),
        label = "ambientFlashFraction",
    )
    val effectiveAlpha =
        if (priority == IslandPriority.FLASHLIGHT) {
            alphaProgress * (0.28f + 0.72f * animatedFlashFraction)
        } else {
            alphaProgress
        }

    val tint =
        when (priority) {
            IslandPriority.MEDIA -> if (mediaAccentColor != Color.Transparent) mediaAccentColor else Color.Transparent
            IslandPriority.FLASHLIGHT -> lerp(Color(0xFFB8CCE8), Color(0xFFFFF1C9), animatedFlashFraction)
            IslandPriority.SCREEN_RECORDING -> Color(0xFFFF453A)
            IslandPriority.CHARGING -> Color(0xFF7CE8A0)
            IslandPriority.CALL -> Color(0xFF30D158)
            IslandPriority.TIMER, IslandPriority.ALARM -> Color(0xFFFF9F0A)
            IslandPriority.FPS -> Color(0xFF30D158)
            IslandPriority.RAM -> Color(0xFFBF5AF2)
            IslandPriority.WEATHER -> Color(0xFFFFB340)
            IslandPriority.NETWORK_SPEED -> Color(0xFF64D2FF)
            IslandPriority.PROGRESS -> Color(0xFFDCE8FF)
            else -> Color.Transparent
        }
    if (tint == Color.Transparent) return

    if (priority == IslandPriority.MEDIA) {
        Box(
            modifier =
                modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors =
                                listOf(
                                    tint.copy(alpha = 0.35f * effectiveAlpha),
                                    tint.copy(alpha = 0.12f * effectiveAlpha),
                                    Color.Transparent,
                                ),
                        ),
                    ),
        )
        return
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        drawRect(
            brush =
                Brush.verticalGradient(
                    colorStops =
                        arrayOf(
                            0.0f to Color.Transparent,
                            0.30f to Color.Transparent,
                            0.62f to tint.copy(alpha = 0.07f * effectiveAlpha),
                            0.86f to tint.copy(alpha = 0.19f * effectiveAlpha),
                            1.0f to tint.copy(alpha = 0.30f * effectiveAlpha),
                        ),
                ),
        )
        val bloomRadius = (w * 0.72f).coerceAtLeast(100.dp.toPx())
        val bloomCenter = Offset(w / 2f, h * 1.10f)
        drawCircle(
            brush =
                Brush.radialGradient(
                    colors =
                        listOf(
                            tint.copy(alpha = 0.24f * effectiveAlpha),
                            tint.copy(alpha = 0.09f * effectiveAlpha),
                            Color.Transparent,
                        ),
                    center = bloomCenter,
                    radius = bloomRadius,
                ),
            radius = bloomRadius,
            center = bloomCenter,
        )
    }
}

@Composable
internal fun BlurredAlbumArtCardBackground(
    bitmap: Bitmap,
    alphaProgress: Float,
    cornerRadius: Dp,
    equalizerMotionEnabled: Boolean,
    isPlaying: Boolean,
) {
    val bassPulse: Float
    val midSway: Float
    val trebleGlow: Float
    if (equalizerMotionEnabled && isPlaying) {
        val transition = rememberInfiniteTransition(label = "album_blur_eq")
        val p1 by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec =
                infiniteRepeatable(
                    animation = tween(durationMillis = 920, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
            label = "eqBass",
        )
        val p2 by transition.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec =
                infiniteRepeatable(
                    animation = tween(durationMillis = 1450, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
            label = "eqMid",
        )
        val p3 by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec =
                infiniteRepeatable(
                    animation = tween(durationMillis = 680, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
            label = "eqTreble",
        )
        bassPulse = p1
        midSway = p2
        trebleGlow = p3
    } else {
        bassPulse = 0f
        midSway = 0f
        trebleGlow = 0f
    }

    val eqScaleX = 1.35f + (0.06f * bassPulse)
    val eqScaleY = 1.35f + (0.14f * bassPulse)
    val eqAlpha = (0.75f + (0.12f * trebleGlow)).coerceAtMost(0.92f)
    val midBlackAlpha = 0.42f - (0.16f * ((bassPulse + trebleGlow) * 0.5f))

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(cornerRadius)),
    ) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier =
                Modifier
                    .fillMaxSize()
                    .blur(radius = 32.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                    .graphicsLayer {
                        scaleX = eqScaleX
                        scaleY = eqScaleY
                        translationX = midSway * 10.dp.toPx()
                        translationY = -bassPulse * 10.dp.toPx()
                        alpha = alphaProgress * eqAlpha
                    },
        )
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.38f)),
        )
        // Black gradient coming from the top so blurred album art shines through the bottom half
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors =
                                listOf(
                                    Color.Black,
                                    Color.Black.copy(alpha = 0.85f),
                                    Color.Black.copy(alpha = midBlackAlpha),
                                    Color.Transparent,
                                    Color.Transparent,
                                ),
                        ),
                    ),
        )
    }
}

@Composable
internal fun FullCoverAlbumArtCardBackground(
    bitmap: Bitmap,
    alphaProgress: Float,
    cornerRadius: Dp,
) {
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(cornerRadius)),
    ) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier =
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = (0.85f * alphaProgress).coerceIn(0f, 1f)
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
                                    0.0f to Color.Black.copy(alpha = 0.90f * alphaProgress),
                                    0.40f to Color.Black.copy(alpha = 0.64f * alphaProgress),
                                    0.78f to Color.Black.copy(alpha = 0.46f * alphaProgress),
                                    1.0f to Color.Black.copy(alpha = 0.58f * alphaProgress),
                                ),
                        ),
                    ),
        )
    }
}

internal class LiquidCardTouchState(
    val modifier: Modifier,
    val scale: Float,
    val glowAlpha: Float,
    val touchPosition: Offset,
)

@Composable
internal fun rememberLiquidCardTouchState(enabled: Boolean): LiquidCardTouchState {
    var isPressed by remember { mutableStateOf(false) }
    var touchPosition by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(enabled) {
        if (!enabled) isPressed = false
    }
    val scale by animateFloatAsState(
        targetValue = if (enabled && isPressed) 0.968f else 1f,
        animationSpec =
            if (isPressed) {
                spring(dampingRatio = 0.72f, stiffness = 620f)
            } else {
                spring(dampingRatio = 0.58f, stiffness = 420f)
            },
        label = "liquidCardScale",
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (enabled && isPressed) 1f else 0f,
        animationSpec =
            tween(
                durationMillis = if (isPressed) 140 else 320,
                easing = FastOutSlowInEasing,
            ),
        label = "liquidCardGlowAlpha",
    )
    val pointerMod =
        if (enabled) {
            Modifier.pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    isPressed = true
                    touchPosition = down.position
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val active = event.changes.firstOrNull { it.pressed }
                        if (active != null) {
                            touchPosition = active.position
                        } else {
                            break
                        }
                    }
                    isPressed = false
                }
            }
        } else {
            Modifier
        }
    return LiquidCardTouchState(pointerMod, scale, glowAlpha, touchPosition)
}

@Composable
internal fun LiquidTouchGlowOverlay(
    touchState: LiquidCardTouchState,
    modifier: Modifier = Modifier,
) {
    if (touchState.glowAlpha > 0.01f) {
        Canvas(modifier = modifier.fillMaxSize()) {
            val glowRadius = (size.height * 0.88f).coerceAtLeast(64.dp.toPx())
            val center = touchState.touchPosition
            val a = touchState.glowAlpha
            drawCircle(
                brush =
                    Brush.radialGradient(
                        colorStops =
                            arrayOf(
                                0.0f to Color.White.copy(alpha = 0.22f * a),
                                0.38f to Color.White.copy(alpha = 0.11f * a),
                                0.72f to Color.White.copy(alpha = 0.03f * a),
                                1.0f to Color.Transparent,
                            ),
                        center = center,
                        radius = glowRadius,
                    ),
                radius = glowRadius,
                center = center,
            )
        }
    }
}

@Composable
internal fun rememberBounceButtonState(pressedScale: Float = 0.92f): Pair<MutableInteractionSource, Modifier> {
    val interactionSource = remember { MutableInteractionSource() }
    val view = LocalView.current
    val hapticsEnabled = LocalIslandHapticsEnabled.current
    val scale = remember { Animatable(1f) }

    LaunchedEffect(interactionSource, hapticsEnabled) {
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is androidx.compose.foundation.interaction.PressInteraction.Press -> {
                    if (hapticsEnabled) {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    }
                    launch {
                        scale.animateTo(
                            targetValue = pressedScale,
                            animationSpec = tween(durationMillis = 65, easing = FastOutSlowInEasing),
                        )
                    }
                }

                is androidx.compose.foundation.interaction.PressInteraction.Release -> {
                    launch {
                        scale.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(dampingRatio = 0.48f, stiffness = 520f),
                        )
                    }
                }

                is androidx.compose.foundation.interaction.PressInteraction.Cancel -> {
                    launch {
                        scale.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(dampingRatio = 0.65f, stiffness = 480f),
                        )
                    }
                }
            }
        }
    }

    return interactionSource to
        Modifier.graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        }
}

@Composable
internal fun BouncyFilledTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.filledTonalShape,
    colors: androidx.compose.material3.ButtonColors = ButtonDefaults.filledTonalButtonColors(),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    val (interactionSource, bounceModifier) = rememberBounceButtonState()
    val glassButtons = LocalIslandGlassEnabled.current
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.then(bounceModifier),
        enabled = enabled,
        shape = shape,
        colors = colors,
        border = if (glassButtons) glassButtonHighlightBorder() else null,
        contentPadding = contentPadding,
        interactionSource = interactionSource,
        content = content,
    )
}

@Composable
internal fun BouncyIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val (interactionSource, bounceModifier) = rememberBounceButtonState()
    IconButton(
        onClick = onClick,
        modifier = modifier.then(bounceModifier),
        enabled = enabled,
        interactionSource = interactionSource,
        content = content,
    )
}
