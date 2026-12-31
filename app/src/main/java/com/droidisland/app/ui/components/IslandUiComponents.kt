package com.droidisland.app.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

private const val PROGRESSIVE_TOP_BLUR_AGSL = """
    uniform shader content;
    uniform float uStartY;
    uniform float uEndY;
    uniform float uMaxRadius;

    half4 main(float2 coord) {
        if (coord.y >= uEndY) {
            return content.eval(coord);
        }
        float t = clamp((uEndY - coord.y) / max(1.0, uEndY - uStartY), 0.0, 1.0);
        float radius = t * t * uMaxRadius;
        if (radius < 0.5) {
            return content.eval(coord);
        }
        half4 sum = content.eval(coord) * 0.20;
        float r1 = radius * 0.45;
        float r2 = radius;
        sum += content.eval(coord + float2(r1, 0.0)) * 0.12;
        sum += content.eval(coord + float2(-r1, 0.0)) * 0.12;
        sum += content.eval(coord + float2(0.0, r1)) * 0.12;
        sum += content.eval(coord + float2(0.0, -r1)) * 0.12;
        sum += content.eval(coord + float2(r2 * 0.707, r2 * 0.707)) * 0.08;
        sum += content.eval(coord + float2(-r2 * 0.707, r2 * 0.707)) * 0.08;
        sum += content.eval(coord + float2(r2 * 0.707, -r2 * 0.707)) * 0.08;
        sum += content.eval(coord + float2(-r2 * 0.707, -r2 * 0.707)) * 0.08;
        return sum;
    }
"""

@Composable
fun ProgressiveTopBlurBox(
    isScrolled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val density = LocalDensity.current
    val blurAlpha by animateFloatAsState(
        targetValue = if (isScrolled) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "topBlurAlpha",
    )
    val blurRegionPx = with(density) { 38.dp.toPx() }
    val maxSigmaPx = with(density) { 12.dp.toPx() } * blurAlpha
    val bgColor = MaterialTheme.colorScheme.background

    val topBlurModifier =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && blurAlpha > 0.02f) {
            Modifier.graphicsLayer {
                clip = true
                val shader =
                    android.graphics.RuntimeShader(PROGRESSIVE_TOP_BLUR_AGSL).apply {
                        setFloatUniform("uStartY", 0f)
                        setFloatUniform("uEndY", blurRegionPx)
                        setFloatUniform("uMaxRadius", maxSigmaPx)
                    }
                renderEffect =
                    android.graphics.RenderEffect
                        .createRuntimeShaderEffect(shader, "content")
                        .asComposeRenderEffect()
            }
        } else {
            Modifier
        }

    Box(modifier = modifier) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .then(topBlurModifier),
            content = content,
        )
        if (blurAlpha > 0.01f) {
            Box(
                modifier =
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(34.dp)
                        .background(
                            Brush.verticalGradient(
                                colors =
                                    listOf(
                                        bgColor.copy(alpha = 0.88f * blurAlpha),
                                        bgColor.copy(alpha = 0.45f * blurAlpha),
                                        Color.Transparent,
                                    ),
                            ),
                        ),
            )
        }
    }
}

@Composable
fun CookieIconBox(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String? = null,
    isChecked: Boolean = false,
    modifier: Modifier = Modifier,
) {
    CookieIconBox(
        painter = rememberVectorPainter(icon),
        contentDescription = contentDescription,
        isChecked = isChecked,
        modifier = modifier,
    )
}

@Composable
fun CookieIconBox(
    painter: Painter,
    contentDescription: String? = null,
    isChecked: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val containerColor = if (isChecked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer
    val iconTint = if (isChecked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer
    Box(
        modifier =
            modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painter,
            contentDescription = contentDescription,
            modifier = Modifier.size(20.dp),
            tint = iconTint,
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    badge: String? = null,
    badgeColor: Color = MaterialTheme.colorScheme.primary,
    actionLabel: String? = null,
    actionIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onActionClick: (() -> Unit)? = null,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(top = 18.dp, bottom = 6.dp, start = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f, fill = false),
        ) {
            if (icon != null) {
                Box(
                    modifier =
                        Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.2.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (onActionClick != null && actionLabel != null) {
            Row(
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onActionClick)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (actionIcon != null) {
                    Icon(
                        imageVector = actionIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        } else if (badge != null) {
            Box(
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(badgeColor.copy(alpha = 0.2f))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text(
                    text = badge,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = badgeColor,
                )
            }
        }
    }
}

enum class GroupPosition {
    TOP,
    MIDDLE,
    BOTTOM,
    SINGLE,
}

fun getGroupedShape(position: GroupPosition): RoundedCornerShape {
    val outerRadius = 22.dp
    val innerRadius = 4.dp
    return when (position) {
        GroupPosition.TOP -> {
            RoundedCornerShape(
                topStart = outerRadius,
                topEnd = outerRadius,
                bottomStart = innerRadius,
                bottomEnd = innerRadius,
            )
        }

        GroupPosition.MIDDLE -> {
            RoundedCornerShape(innerRadius)
        }

        GroupPosition.BOTTOM -> {
            RoundedCornerShape(
                topStart = innerRadius,
                topEnd = innerRadius,
                bottomStart = outerRadius,
                bottomEnd = outerRadius,
            )
        }

        GroupPosition.SINGLE -> {
            RoundedCornerShape(outerRadius)
        }
    }
}

fun getHorizontalSegmentShape(
    index: Int,
    total: Int,
    isSelected: Boolean,
): RoundedCornerShape {
    val outerRadius = 22.dp
    val innerRadius = 4.dp
    return if (isSelected) {
        RoundedCornerShape(outerRadius)
    } else {
        when {
            index == 0 -> {
                RoundedCornerShape(
                    topStart = outerRadius,
                    bottomStart = outerRadius,
                    topEnd = innerRadius,
                    bottomEnd = innerRadius,
                )
            }

            index == total - 1 -> {
                RoundedCornerShape(
                    topStart = innerRadius,
                    bottomStart = innerRadius,
                    topEnd = outerRadius,
                    bottomEnd = outerRadius,
                )
            }

            else -> {
                RoundedCornerShape(innerRadius)
            }
        }
    }
}

@Composable
fun SettingsCardItem(
    position: GroupPosition,
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
    content: @Composable () -> Unit,
) {
    val effectiveShape =
        if (isActive) {
            RoundedCornerShape(14.dp)
        } else {
            getGroupedShape(position)
        }

    val animatedColor by animateColorAsState(
        targetValue =
            if (isActive) {
                MaterialTheme.colorScheme.surfaceContainerHigh
            } else {
                MaterialTheme.colorScheme.surfaceContainerLowest
            },
        label = "itemBgColor",
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = effectiveShape,
        color = animatedColor,
        tonalElevation = 0.dp,
        border = if (isActive) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
    ) {
        content()
    }
}

@Composable
fun SliderSettingItem(
    label: String,
    value: Float,
    unit: String,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    onValueChange: (Float) -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Box(
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "${if (unit == "x" || unit == "dp") {
                        String
                            .format(
                                Locale.US,
                                "%.1f",
                                value,
                            ).replace(".0", "")
                    } else {
                        value.toInt()
                    }} $unit",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            modifier = Modifier.height(24.dp),
        )
    }
}
