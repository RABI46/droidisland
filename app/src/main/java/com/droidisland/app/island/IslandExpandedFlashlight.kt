package com.droidisland.app.island

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.droidisland.app.R
import com.droidisland.app.model.DesignLanguage
import kotlin.math.roundToInt

@Composable
fun ExpandedFlashlightView(
    level: Int,
    onSetLevel: (Int) -> Boolean,
    onTurnOff: () -> Boolean,
    onCollapse: () -> Unit,
    scale: Float = 1.0f,
    designLanguage: DesignLanguage = DesignLanguage.DROIDBUBBLE,
) {
    val view = LocalView.current
    val context = LocalContext.current

    // Current brightness level 1..4
    var currentLevel by remember(level) { mutableIntStateOf(level.coerceIn(1, 4)) }
    LaunchedEffect(level) {
        currentLevel = level.coerceIn(1, 4)
    }

    val currentLevelState = rememberUpdatedState(currentLevel)
    val onSetLevelState = rememberUpdatedState(onSetLevel)

    val labelColor =
        when (designLanguage) {
            DesignLanguage.DROIDBUBBLE -> Color(0xFFB8B8C0)
            DesignLanguage.GLASS -> Color.White.copy(alpha = 0.85f)
            DesignLanguage.MATERIAL3 -> MaterialTheme.colorScheme.onSurfaceVariant
        }
    val percentColor =
        when (designLanguage) {
            DesignLanguage.DROIDBUBBLE -> Color(0xFFB8B8C0)
            DesignLanguage.GLASS -> Color.White.copy(alpha = 0.85f)
            DesignLanguage.MATERIAL3 -> MaterialTheme.colorScheme.primary
        }
    val iconColor =
        when (designLanguage) {
            DesignLanguage.DROIDBUBBLE, DesignLanguage.GLASS -> Color.White
            DesignLanguage.MATERIAL3 -> lerp(Color.White, MaterialTheme.colorScheme.primary, 0.22f)
        }
    val switchCutoutColor =
        when (designLanguage) {
            DesignLanguage.DROIDBUBBLE, DesignLanguage.GLASS -> Color(0xFF7A7A82)
            DesignLanguage.MATERIAL3 -> MaterialTheme.colorScheme.surfaceContainerLowest
        }
    val beamColor =
        when (designLanguage) {
            DesignLanguage.DROIDBUBBLE -> Color(0xFFEAF0FA)
            DesignLanguage.GLASS -> Color(0xFFF2F6FF)
            DesignLanguage.MATERIAL3 -> lerp(Color.White, MaterialTheme.colorScheme.primary, 0.30f)
        }
    val arcColor =
        when (designLanguage) {
            DesignLanguage.DROIDBUBBLE, DesignLanguage.GLASS -> Color.White
            DesignLanguage.MATERIAL3 -> lerp(Color.White, MaterialTheme.colorScheme.primary, 0.16f)
        }

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf((currentLevel / 4f).coerceIn(0.20f, 1f)) }

    val targetFraction = if (isDragging) dragFraction else (currentLevel / 4f).coerceIn(0.20f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec =
            if (isDragging) {
                spring(dampingRatio = 1f, stiffness = 1200f)
            } else {
                spring(dampingRatio = 0.82f, stiffness = 420f)
            },
        label = "flashlightBeamFraction",
    )

    val displayPercent =
        if (isDragging) {
            (dragFraction * 100f).roundToInt().coerceIn(5, 100)
        } else {
            (currentLevel * 25)
        }
    val headerFontSize = (11.5f * scale).coerceIn(10.5f, 13f).sp

    Column(modifier = Modifier.fillMaxSize()) {
        // Top header: "Flashlight" on left, percentage on right
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.control_flashlight),
                color = labelColor,
                fontSize = headerFontSize,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
            Text(
                text = "$displayPercent%",
                color = percentColor,
                fontSize = headerFontSize,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }

        // Lower interactive area: Horizontal flashlight icon + volumetric light cone + curved arc handle
        Row(
            modifier =
                Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val (flashBtnInteraction, flashBtnBounce) = rememberBounceButtonState()
            Box(
                modifier =
                    Modifier
                        .width((44.dp * scale).coerceIn(36.dp, 52.dp))
                        .height((31.dp * scale).coerceIn(26.dp, 36.dp))
                        .then(flashBtnBounce)
                        .clickable(
                            interactionSource = flashBtnInteraction,
                            indication = null,
                        ) {
                            if (completeAcceptedAction(onTurnOff, onCollapse).not()) {
                                android.widget.Toast.makeText(context, R.string.system_setting_not_confirmed, android.widget.Toast.LENGTH_SHORT).show()
                            }
                        },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val cy = h / 2f

                    // 1. Handle body
                    val handleRight = w * 0.52f
                    val handleHalfH = h * 0.18f
                    val handleRadius = 4.dp.toPx().coerceAtMost(handleHalfH)
                    val handlePath =
                        Path().apply {
                            addRoundRect(
                                RoundRect(
                                    left = 0f,
                                    top = cy - handleHalfH,
                                    right = handleRight,
                                    bottom = cy + handleHalfH,
                                    topLeftCornerRadius = CornerRadius(handleRadius, handleRadius),
                                    bottomLeftCornerRadius = CornerRadius(handleRadius, handleRadius),
                                    topRightCornerRadius = CornerRadius.Zero,
                                    bottomRightCornerRadius = CornerRadius.Zero,
                                ),
                            )
                        }
                    drawPath(path = handlePath, color = iconColor)

                    // 2. Flared bezel trapezoid
                    val bezelLeft = w * 0.50f
                    val bezelRight = w * 0.80f
                    val bezelFarHalfH = h * 0.38f
                    val bezelPath =
                        Path().apply {
                            moveTo(bezelLeft, cy - handleHalfH)
                            lineTo(bezelRight, cy - bezelFarHalfH)
                            lineTo(bezelRight, cy + bezelFarHalfH)
                            lineTo(bezelLeft, cy + handleHalfH)
                            close()
                        }
                    drawPath(path = bezelPath, color = iconColor)

                    // 3. Tall rounded vertical lens cap capsule
                    val capLeft = w * 0.86f
                    val capRight = w * 0.98f
                    val capW = (capRight - capLeft).coerceAtLeast(2.dp.toPx())
                    val capHalfH = h * 0.40f
                    drawRoundRect(
                        color = iconColor,
                        topLeft = Offset(capLeft, cy - capHalfH),
                        size = Size(capW, capHalfH * 2f),
                        cornerRadius = CornerRadius(capW / 2f, capW / 2f),
                    )

                    // 4. Horizontal pill-shaped power switch cutout centered on the handle
                    val switchW = w * 0.18f
                    val switchH = h * 0.10f
                    val switchLeft = (handleRight - switchW) * 0.48f
                    drawRoundRect(
                        color = switchCutoutColor,
                        topLeft = Offset(switchLeft, cy - switchH / 2f),
                        size = Size(switchW, switchH),
                        cornerRadius = CornerRadius(switchH / 2f, switchH / 2f),
                    )
                }
            }

            Spacer(modifier = Modifier.width(5.dp))

            // Right section: Interactive horizontal optical beam + curved arc handle
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                isDragging = true
                                var lastRequestedLevel: Int? = null
                                var requestFailed = false
                                fun requestLevel(newLevel: Int) {
                                    if (newLevel == lastRequestedLevel || (lastRequestedLevel == null && newLevel == currentLevelState.value)) return
                                    lastRequestedLevel = newLevel
                                    if (onSetLevelState.value(newLevel)) {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    } else {
                                        requestFailed = true
                                    }
                                }
                                val w = size.width.toFloat()
                                if (w > 0f) {
                                    val relX = (down.position.x / w).coerceIn(0f, 1f)
                                    dragFraction = relX.coerceIn(0.20f, 1f)
                                    val newLevel = ((relX * 3.999f).toInt() + 1).coerceIn(1, 4)
                                    requestLevel(newLevel)
                                }
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull() ?: break
                                    if (!change.pressed) break
                                    change.consume()
                                    val currentW = size.width.toFloat()
                                    if (currentW > 0f) {
                                        val relX = (change.position.x / currentW).coerceIn(0f, 1f)
                                        dragFraction = relX.coerceIn(0.20f, 1f)
                                        val newLevel = ((relX * 3.999f).toInt() + 1).coerceIn(1, 4)
                                        requestLevel(newLevel)
                                    }
                                }
                                isDragging = false
                                if (requestFailed) {
                                    android.widget.Toast.makeText(context, R.string.system_setting_not_confirmed, android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                contentAlignment = Alignment.CenterStart,
            ) {
                // Layer 1: Blurred volumetric light cone (no guide cone to the right of arc)
                Canvas(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .blur(radius = 9.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded),
                ) {
                    val w = size.width
                    val h = size.height
                    if (w <= 0f || h <= 0f) return@Canvas
                    val centerY = h / 2f

                    val baseHalfH = 5.5.dp.toPx()
                    val farHalfH = (h * 0.40f * (0.68f + 0.32f * animatedFraction)).coerceAtMost(h * 0.46f)
                    val arcX = (w * animatedFraction).coerceIn(20.dp.toPx(), (w - 10.dp.toPx()).coerceAtLeast(20.dp.toPx()))
                    val arcBulge = 4.5.dp.toPx()
                    val intensity = 0.48f + 0.52f * animatedFraction

                    // 1. Outer atmospheric haze cone
                    val hazeHalfH = (farHalfH + 5.dp.toPx()).coerceAtMost(h * 0.54f)
                    val hazePath =
                        Path().apply {
                            moveTo(0f, centerY - baseHalfH - 2.dp.toPx())
                            lineTo(arcX, centerY - hazeHalfH)
                            quadraticTo(arcX + arcBulge * 1.3f, centerY, arcX, centerY + hazeHalfH)
                            lineTo(0f, centerY + baseHalfH + 2.dp.toPx())
                            close()
                        }
                    drawPath(
                        path = hazePath,
                        brush =
                            Brush.horizontalGradient(
                                colorStops =
                                    arrayOf(
                                        0.0f to beamColor.copy(alpha = 0.22f * intensity),
                                        0.65f to beamColor.copy(alpha = 0.16f * intensity),
                                        1.0f to beamColor.copy(alpha = 0.04f * intensity),
                                    ),
                                startX = 0f,
                                endX = arcX + arcBulge,
                            ),
                    )

                    // 2. Main volumetric light body reaching right up to arcX
                    val mainPath =
                        Path().apply {
                            moveTo(0f, centerY - baseHalfH)
                            lineTo(arcX, centerY - farHalfH)
                            quadraticTo(arcX + arcBulge, centerY, arcX, centerY + farHalfH)
                            lineTo(0f, centerY + baseHalfH)
                            close()
                        }
                    drawPath(
                        path = mainPath,
                        brush =
                            Brush.horizontalGradient(
                                colorStops =
                                    arrayOf(
                                        0.0f to beamColor.copy(alpha = 0.58f * intensity),
                                        0.50f to beamColor.copy(alpha = 0.42f * intensity),
                                        0.90f to beamColor.copy(alpha = 0.26f * intensity),
                                        1.0f to beamColor.copy(alpha = 0.08f * intensity),
                                    ),
                                startX = 0f,
                                endX = arcX + arcBulge,
                            ),
                    )

                    // 3. Bright central optical core
                    val coreBaseHalfH = 2.8.dp.toPx()
                    val coreFarHalfH = farHalfH * 0.45f
                    val corePath =
                        Path().apply {
                            moveTo(0f, centerY - coreBaseHalfH)
                            lineTo(arcX, centerY - coreFarHalfH)
                            quadraticTo(arcX + arcBulge * 0.7f, centerY, arcX, centerY + coreFarHalfH)
                            lineTo(0f, centerY + coreBaseHalfH)
                            close()
                        }
                    drawPath(
                        path = corePath,
                        brush =
                            Brush.horizontalGradient(
                                colorStops =
                                    arrayOf(
                                        0.0f to Color.White.copy(alpha = 0.85f * intensity),
                                        0.55f to beamColor.copy(alpha = 0.52f * intensity),
                                        1.0f to beamColor.copy(alpha = 0.14f * intensity),
                                    ),
                                startX = 0f,
                                endX = arcX + arcBulge,
                            ),
                    )

                    // 4. Soft blurred glow along the curved arc
                    val arcHalfH = farHalfH * 0.84f
                    val glowArcPath =
                        Path().apply {
                            moveTo(arcX, centerY - arcHalfH)
                            quadraticTo(arcX + arcBulge, centerY, arcX, centerY + arcHalfH)
                        }
                    drawPath(
                        path = glowArcPath,
                        color = arcColor.copy(alpha = 0.40f * intensity),
                        style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round),
                    )
                }

                // Layer 2: Crisp curved brightness arc handle
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    if (w <= 0f || h <= 0f) return@Canvas
                    val centerY = h / 2f

                    val farHalfH = (h * 0.40f * (0.68f + 0.32f * animatedFraction)).coerceAtMost(h * 0.46f)
                    val arcX = (w * animatedFraction).coerceIn(20.dp.toPx(), (w - 10.dp.toPx()).coerceAtLeast(20.dp.toPx()))
                    val arcBulge = 4.5.dp.toPx()
                    val arcHalfH = farHalfH * 0.84f

                    val arcPath =
                        Path().apply {
                            moveTo(arcX, centerY - arcHalfH)
                            quadraticTo(arcX + arcBulge, centerY, arcX, centerY + arcHalfH)
                        }

                    // Subtle halo stroke
                    drawPath(
                        path = arcPath,
                        color = arcColor.copy(alpha = 0.25f),
                        style = Stroke(width = 3.8.dp.toPx(), cap = StrokeCap.Round),
                    )
                    // Crisp primary arc
                    drawPath(
                        path = arcPath,
                        color = arcColor,
                        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
            }
        }
    }
}
