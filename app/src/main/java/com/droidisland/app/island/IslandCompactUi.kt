package com.droidisland.app.island

import com.droidisland.app.island.charging.IslandChargeTelemetry
import com.droidisland.app.island.live.LiveActivityCard
import com.droidisland.app.island.media.EqualizerVisualizer
import com.droidisland.app.island.media.ExpandedMediaView
import com.droidisland.app.island.clock.ClockTarget
import com.droidisland.app.island.clock.IslandClockTools
import com.droidisland.app.island.clock.LocalClockFace
import com.droidisland.app.island.clock.LocalCountdown
import com.droidisland.app.island.clock.interactiveElapsed
import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.droidisland.app.R
import com.droidisland.app.model.ActiveCallState
import com.droidisland.app.model.ActiveTimerState
import com.droidisland.app.model.DesignLanguage
import com.droidisland.app.model.FpsInfo
import com.droidisland.app.model.IslandPriority
import com.droidisland.app.model.MediaControlAlignment
import com.droidisland.app.model.MediaInfo
import com.droidisland.app.model.MediaLayer
import com.droidisland.app.model.NetworkSpeedInfo
import com.droidisland.app.model.NotificationInfo
import com.droidisland.app.model.RamInfo
import com.droidisland.app.model.ScreenRecordingState
import com.droidisland.app.model.WeatherInfo
import kotlinx.coroutines.isActive
import java.util.Locale
import kotlin.math.roundToInt

fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTeardropOutline(
    topEarRadius: Dp,
    bottomCornerRadius: Dp,
    strokeWidth: Dp,
    color: Color,
) {
    val w = size.width
    val h = size.height
    val strokePx = strokeWidth.toPx()
    val halfStroke = strokePx / 2f
    val earPx = topEarRadius.toPx().coerceIn(0f, (w * 0.24f).coerceAtLeast(0f))
    val innerW = (w - 2f * earPx).coerceAtLeast(0f)
    val bottomR =
        bottomCornerRadius
            .toPx()
            .coerceIn(0f, minOf(innerW / 2f, (h - earPx - halfStroke).coerceAtLeast(0f)))

    val path =
        Path().apply {
            moveTo(0f, halfStroke)
            quadraticTo(earPx, halfStroke, earPx, earPx)
            lineTo(earPx, h - bottomR - halfStroke)
            quadraticTo(earPx, h - halfStroke, earPx + bottomR, h - halfStroke)
            lineTo(w - earPx - bottomR, h - halfStroke)
            quadraticTo(w - earPx, h - halfStroke, w - earPx, h - bottomR - halfStroke)
            lineTo(w - earPx, earPx)
            quadraticTo(w - earPx, halfStroke, w, halfStroke)
        }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokePx, cap = StrokeCap.Round),
    )
}

@Composable
fun CompactSpinningVinylCover(
    bitmap: Bitmap?,
    isPlaying: Boolean,
    size: Dp,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
) {
    val vinylRotation = remember { Animatable(0f) }
    LaunchedEffect(isPlaying) {
        if (isPlaying) {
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

    Box(
        modifier =
            modifier
                .requiredSize(size)
                .aspectRatio(1f)
                .graphicsLayer {
                    rotationZ = vinylRotation.value
                }.clip(shape)
                .background(Color(0xFF1C1C1E)),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = stringResource(R.string.cd_vinyl_cover),
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .aspectRatio(1f),
            )
        } else {
            Icon(
                imageVector = Icons.Default.MusicNote,
                contentDescription = null,
                tint = Color(0xFFA1A1AA),
                modifier = Modifier.size(size * 0.52f),
            )
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = this.size.minDimension / 2f
            drawCircle(
                color = Color.White.copy(alpha = 0.24f),
                radius = r - 0.6.dp.toPx(),
                style = Stroke(width = 0.9.dp.toPx()),
            )
            drawCircle(
                color = Color.Black.copy(alpha = 0.30f),
                radius = r * 0.66f,
                style = Stroke(width = 0.75.dp.toPx()),
            )
            drawCircle(
                color = Color(0xFF141416).copy(alpha = 0.92f),
                radius = r * 0.24f,
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.72f),
                radius = r * 0.09f,
            )
        }
    }
}

@Composable
fun ParenthesisBracket(
    isLeft: Boolean,
    width: Dp,
    height: Dp,
    strokeWidth: Dp,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(width, height)) {
        val w = size.width
        val h = size.height
        val strokePx = strokeWidth.toPx()
        val path = Path()

        if (isLeft) {
            // Left parenthesis `(`: curves outward to the left
            path.moveTo(w - strokePx / 2f, strokePx / 2f)
            path.cubicTo(
                x1 = strokePx / 2f,
                y1 = h * 0.22f,
                x2 = strokePx / 2f,
                y2 = h * 0.78f,
                x3 = w - strokePx / 2f,
                y3 = h - strokePx / 2f,
            )
        } else {
            // Right parenthesis `)`: curves outward to the right
            path.moveTo(strokePx / 2f, strokePx / 2f)
            path.cubicTo(
                x1 = w - strokePx / 2f,
                y1 = h * 0.22f,
                x2 = w - strokePx / 2f,
                y2 = h * 0.78f,
                x3 = strokePx / 2f,
                y3 = h - strokePx / 2f,
            )
        }

        drawPath(
            path = path,
            color = color,
            style =
                Stroke(
                    width = strokePx,
                    cap = StrokeCap.Round,
                ),
        )
    }
}

@Composable
internal fun AuxiliaryBubbleContent(
    activity: CompactActivity,
    designLanguage: DesignLanguage = DesignLanguage.DROIDBUBBLE,
) {
    val isM3 = designLanguage == DesignLanguage.MATERIAL3
    val m3Primary = MaterialTheme.colorScheme.primary
    val m3SurfVariant = MaterialTheme.colorScheme.surfaceVariant

    when (activity) {
        is CompactActivity.Call -> {
            Icon(
                imageVector = Icons.Default.Call,
                contentDescription = stringResource(R.string.cd_active_call),
                tint = if (isM3) m3Primary else Color(0xFF30D158),
                modifier = Modifier.size(16.dp),
            )
        }

        is CompactActivity.Recording -> {
            PulsingRecordingDot(dotColor = if (isM3) MaterialTheme.colorScheme.error else Color(0xFFFF3B30))
        }

        is CompactActivity.ExternalTimer, CompactActivity.LocalCountdown, CompactActivity.Stopwatch -> {
            Icon(
                imageVector = Icons.Rounded.Timer,
                contentDescription = stringResource(R.string.cd_timer),
                tint = if (isM3) m3Primary else Color(0xFFFF9F0A),
                modifier = Modifier.size(16.dp),
            )
        }

        is CompactActivity.Notification -> {
            if (activity.iconBitmap != null) {
                Image(
                    bitmap = activity.iconBitmap.asImageBitmap(),
                    contentDescription = stringResource(R.string.cd_notification_icon),
                    modifier =
                        Modifier
                            .size(18.dp)
                            .clip(if (isM3) M3CookieShape else CircleShape),
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Notifications,
                    contentDescription = null,
                    tint = if (isM3) m3Primary else Color.White,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        is CompactActivity.Progress -> {
            val pct = activity.fraction
            val isIndet = activity.isIndeterminate
            val iconBmp = activity.iconBitmap
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                if (iconBmp != null) {
                    if (isIndet) {
                        Image(
                            bitmap = iconBmp.asImageBitmap(),
                            contentDescription = stringResource(R.string.cd_live_activity),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        CircularProgressIndicator(
                            progress = { pct },
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 1.8.dp,
                            color = if (isM3) m3Primary else Color(0xFFE5E5EA),
                            trackColor = if (isM3) m3SurfVariant else Color(0xFF2C2C2E),
                        )
                        Image(
                            bitmap = iconBmp.asImageBitmap(),
                            contentDescription = stringResource(R.string.cd_live_activity),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                } else if (isIndet) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = if (isM3) m3Primary else Color(0xFFE5E5EA),
                        trackColor = if (isM3) m3SurfVariant else Color(0xFF2C2C2E),
                    )
                } else {
                    CircularProgressIndicator(
                        progress = { pct },
                        modifier = Modifier.size(17.dp),
                        strokeWidth = 2.dp,
                        color = if (isM3) m3Primary else Color(0xFFE5E5EA),
                        trackColor = if (isM3) m3SurfVariant else Color(0xFF2C2C2E),
                    )
                    Text(
                        text = "${(pct * 100).roundToInt()}",
                        color = if (isM3) m3Primary else Color.White,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        is CompactActivity.Media -> {
            val displayArt = activity.displayArt
            val vinylShape = if (isM3) M3CookieShape else CircleShape
            if (activity.spinningAlbumArt) {
                CompactSpinningVinylCover(
                    bitmap = displayArt,
                    isPlaying = activity.isPlaying,
                    size = 20.dp,
                    shape = vinylShape,
                )
            } else if (displayArt != null) {
                Image(
                    bitmap = displayArt.asImageBitmap(),
                    contentDescription = stringResource(R.string.cd_media_art),
                    modifier =
                        Modifier
                            .size(18.dp)
                            .clip(vinylShape),
                )
            } else {
                EqualizerVisualizer(
                    isPlaying = activity.isPlaying,
                    barColor = if (isM3) m3Primary else Color(0xFFE5E5EA),
                )
            }
        }

        CompactActivity.Flashlight -> {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(24.dp)
                            .background(
                                Brush.radialGradient(
                                    colors =
                                        listOf(
                                            (if (isM3) m3Primary else Color.White).copy(alpha = 0.45f),
                                            (if (isM3) m3Primary else Color.White).copy(alpha = 0.15f),
                                            Color.Transparent,
                                        ),
                                ),
                                shape = CircleShape,
                            ),
                )
                Icon(
                    imageVector = Icons.Default.FlashlightOn,
                    contentDescription = stringResource(R.string.control_flashlight),
                    tint = if (isM3) m3Primary else Color.White,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        is CompactActivity.Fps -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "${activity.fps}",
                    color = if (isM3) m3Primary else Color(0xFF30D158),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                )
            }
        }

        is CompactActivity.Ram -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "${activity.usedPercent}%",
                    color = if (isM3) m3Primary else Color(0xFFBF5AF2),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                )
            }
        }

        is CompactActivity.Weather -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = activity.temperatureC?.let { "$it°" } ?: "—",
                    color = if (isM3) m3Primary else Color(0xFFFF9F0A),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        is CompactActivity.NetworkSpeed -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.ArrowDownward,
                    contentDescription = null,
                    tint = if (isM3) m3Primary else Color(0xFF64D2FF),
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        is CompactActivity.Alarm -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Alarm,
                    contentDescription = stringResource(R.string.cd_upcoming_alarm),
                    tint = if (isM3) m3Primary else Color(0xFFFF9F0A),
                    modifier = Modifier.size(15.dp),
                )
            }
        }

        is CompactActivity.Charging -> {
            val mintChargingGreen = Color(0xFF7CE8A0)
            Text(
                text =
                    IslandChargeTelemetry.state
                        .collectAsState()
                        .value
                        ?.percent
                        ?.let { "$it%" } ?: "—",
                color = if (isM3) m3Primary else mintChargingGreen,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
            )
        }

        CompactActivity.Idle -> {
            Unit
        }
    }
}

@Composable
internal fun CompactContent(
    activity: CompactActivity,
    isCompactDual: Boolean = false,
    isLeftCutout: Boolean = false,
    isRightCutout: Boolean = false,
    isTeardropCutout: Boolean = false,
    teardropEarInset: Dp = 0.dp,
    designLanguage: DesignLanguage = DesignLanguage.DROIDBUBBLE,
) {
    val priority = activity.priority
    val isM3 = designLanguage == DesignLanguage.MATERIAL3
    val m3Primary = MaterialTheme.colorScheme.primary
    val m3OnSurface = MaterialTheme.colorScheme.onSurface
    val m3SurfVariant = MaterialTheme.colorScheme.surfaceVariant

    val leadingElement = @Composable {
        when (activity) {
            is CompactActivity.Charging -> {
                val wattage = activity.wattage
                val chargingLabel =
                    if (wattage != null && wattage >= 0.5) {
                        "${wattage.roundToInt().coerceAtLeast(1)}W"
                    } else {
                        stringResource(R.string.cd_charging)
                    }
                Box(modifier = Modifier.padding(start = if (isCompactDual) 4.dp else 5.dp)) {
                    Text(
                        text = chargingLabel,
                        color = if (isM3) m3OnSurface else Color.White,
                        fontSize = if (isCompactDual) 12.sp else 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            is CompactActivity.Call -> {
                Icon(
                    imageVector = Icons.Default.Call,
                    contentDescription = stringResource(R.string.cd_active_call),
                    tint = if (isM3) m3Primary else Color(0xFF30D158),
                    modifier = Modifier.size(17.dp),
                )
            }

            is CompactActivity.Recording -> {
                Box(
                    modifier =
                        Modifier
                            .padding(start = if (isLeftCutout || isRightCutout) 0.dp else 4.dp)
                            .size(18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    PulsingRecordingDot(dotColor = if (isM3) MaterialTheme.colorScheme.error else Color(0xFFFF3B30))
                }
            }

            is CompactActivity.ExternalTimer, CompactActivity.LocalCountdown, CompactActivity.Stopwatch -> {
                Icon(
                    imageVector = Icons.Rounded.Timer,
                    contentDescription = stringResource(R.string.cd_timer),
                    tint = if (isM3) m3Primary else Color(0xFFFF9F0A),
                    modifier = Modifier.size(17.dp),
                )
            }

            CompactActivity.Flashlight -> {
                Box(
                    modifier = if (isLeftCutout || isRightCutout || isCompactDual) Modifier else Modifier.offset(x = (-4).dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier =
                            Modifier
                                .size(26.dp)
                                .background(
                                    Brush.radialGradient(
                                        colors =
                                            listOf(
                                                (if (isM3) m3Primary else Color.White).copy(alpha = 0.50f),
                                                (if (isM3) m3Primary else Color.White).copy(alpha = 0.16f),
                                                Color.Transparent,
                                            ),
                                    ),
                                    shape = CircleShape,
                                ),
                    )
                    Icon(
                        imageVector = Icons.Default.FlashlightOn,
                        contentDescription = stringResource(R.string.control_flashlight),
                        tint = if (isM3) m3Primary else Color.White,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }

            is CompactActivity.Notification -> {
                if (activity.iconBitmap != null) {
                    Image(
                        bitmap = activity.iconBitmap.asImageBitmap(),
                        contentDescription = stringResource(R.string.cd_notification_icon),
                        modifier =
                            Modifier
                                .size(20.dp)
                                .clip(if (isM3) M3CookieShape else CircleShape),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Notifications,
                        contentDescription = null,
                        tint = if (isM3) m3Primary else Color(0xFFE5E5EA),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            is CompactActivity.Progress -> {
                if (activity.iconBitmap != null) {
                    Image(
                        bitmap = activity.iconBitmap.asImageBitmap(),
                        contentDescription = stringResource(R.string.cd_download_icon),
                        modifier =
                            Modifier
                                .size(18.dp)
                                .clip(if (isM3) M3CookieShape else CircleShape),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = null,
                        tint = if (isM3) m3Primary else Color(0xFFE5E5EA),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            is CompactActivity.Media -> {
                val displayArt = activity.displayArt
                val vinylShape = if (isM3) M3CookieShape else CircleShape
                val staticMediaShape = if (isM3) M3CookieShape else RoundedCornerShape(5.dp)
                if (activity.spinningAlbumArt) {
                    CompactSpinningVinylCover(
                        bitmap = displayArt,
                        isPlaying = activity.isPlaying,
                        size = 22.dp,
                        modifier = if (isLeftCutout || isRightCutout || isCompactDual) Modifier else Modifier.offset(x = (-3).dp),
                        shape = vinylShape,
                    )
                } else if (displayArt != null) {
                    Image(
                        bitmap = displayArt.asImageBitmap(),
                        contentDescription = stringResource(R.string.cd_media_art),
                        modifier =
                            Modifier
                                .size(20.dp)
                                .clip(staticMediaShape),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.MusicNote,
                        contentDescription = null,
                        tint = if (isM3) m3Primary else Color(0xFFA1A1AA),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            is CompactActivity.Fps -> {
                Icon(
                    imageVector = Icons.Default.Speed,
                    contentDescription = stringResource(R.string.cd_fps),
                    tint =
                        if (isM3) {
                            m3Primary
                        } else if (activity.isSmooth) {
                            Color(0xFF30D158)
                        } else {
                            Color(0xFFFFD60A)
                        },
                    modifier = Modifier.size(15.dp),
                )
            }

            is CompactActivity.Ram -> {
                Icon(
                    imageVector = Icons.Default.Memory,
                    contentDescription = stringResource(R.string.cd_ram),
                    tint = if (isM3) m3Primary else Color(0xFFBF5AF2),
                    modifier = Modifier.size(15.dp),
                )
            }

            is CompactActivity.Weather -> {
                val weatherIcon =
                    when {
                        activity.condition.contains(
                            "Sun",
                            ignoreCase = true,
                        ) || activity.condition.contains("Clear", ignoreCase = true) -> Icons.Default.WbSunny

                        activity.condition.contains("Rain", ignoreCase = true) -> Icons.Default.WaterDrop

                        else -> Icons.Default.Cloud
                    }
                Icon(
                    imageVector = weatherIcon,
                    contentDescription = stringResource(R.string.cd_weather),
                    tint = if (isM3) m3Primary else Color(0xFFFF9F0A),
                    modifier = Modifier.size(15.dp),
                )
            }

            is CompactActivity.NetworkSpeed -> {
                Icon(
                    imageVector = if (activity.isWifi) Icons.Default.Wifi else Icons.Default.ArrowDownward,
                    contentDescription = stringResource(R.string.cd_speed),
                    tint = if (isM3) m3Primary else Color(0xFF64D2FF),
                    modifier = Modifier.size(14.dp),
                )
            }

            is CompactActivity.Alarm -> {
                Icon(
                    imageVector = Icons.Default.Alarm,
                    contentDescription = stringResource(R.string.cd_upcoming_alarm),
                    tint = if (isM3) m3Primary else Color(0xFFFF9F0A),
                    modifier = Modifier.size(15.dp),
                )
            }

            CompactActivity.Idle -> {
                Unit
            }
        }
    }

    val trailingElement = @Composable {
        when (activity) {
            is CompactActivity.Call -> {
                val minutes = activity.durationSeconds / 60
                val seconds = activity.durationSeconds % 60
                Text(
                    text = String.format(Locale.US, "%02d:%02d", minutes, seconds),
                    color = if (isM3) m3Primary else Color(0xFF30D158),
                    fontSize = if (isCompactDual) 10.5.sp else 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            is CompactActivity.Recording -> {
                val minutes = activity.durationSeconds / 60
                val seconds = activity.durationSeconds % 60
                Text(
                    text = String.format(Locale.US, "%02d:%02d", minutes, seconds),
                    color = if (isM3) m3OnSurface else Color(0xFFE5E5EA),
                    fontSize = if (isCompactDual) 10.5.sp else 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            is CompactActivity.ExternalTimer, CompactActivity.LocalCountdown, CompactActivity.Stopwatch -> {
                val orangeTint = if (isM3) m3Primary else Color(0xFFFF9F0A)
                val timerText =
                    if (activity is CompactActivity.ExternalTimer) {
                        if (activity.timer.isFinished) "00:00" else formatClock(activity.timer.computeRemainingMs())
                    } else {
                        val timer by IslandClockTools.countdown.collectAsState()
                        val chrono by IslandClockTools.stopwatch.collectAsState()
                        val isChrono = activity == CompactActivity.Stopwatch
                        val now =
                            interactiveElapsed(
                                update = if (isChrono) chrono.startedAt != null else timer.deadline != null,
                                until = timer.deadline.takeUnless { isChrono },
                            )
                        formatClock(if (isChrono) chrono.elapsedMs(now) else timer.remainingAt(now) + 999)
                    }
                Text(
                    text = timerText,
                    color = orangeTint,
                    fontSize = if (isCompactDual) 10.5.sp else 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            CompactActivity.Flashlight -> {
                Unit
            }

            is CompactActivity.Notification -> {
                val threads by IslandStateManager.conversations.collectAsState()
                Text(
                    text =
                        if (threads.size > 1) {
                            stringResource(R.string.conversation_count, threads.size)
                        } else {
                            activity.title ?: stringResource(R.string.cd_notification_icon)
                        },
                    color = if (isM3) m3OnSurface else Color(0xFFE5E5EA),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            is CompactActivity.Progress -> {
                val pct = activity.fraction
                val isIndet = activity.isIndeterminate
                if (isIndet) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = if (isM3) m3Primary else Color(0xFFE5E5EA),
                        trackColor = if (isM3) m3SurfVariant else Color(0xFF2C2C2E),
                    )
                } else {
                    Text(
                        text = "${(pct * 100).roundToInt()}%",
                        color = if (isM3) m3Primary else Color(0xFFE5E5EA),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            is CompactActivity.Media -> {
                val displayArt = activity.displayArt
                val compactAccent = remember(displayArt) { extractMediaAccentColor(displayArt) }
                val defaultEqTint = if (isM3) m3Primary else Color(0xFFE5E5EA)
                val compactEqTint =
                    if (compactAccent != Color.Transparent) {
                        lerp(defaultEqTint, compactAccent, 0.50f)
                    } else {
                        defaultEqTint
                    }
                EqualizerVisualizer(
                    isPlaying = activity.isPlaying,
                    barColor = compactEqTint,
                    albumArt = displayArt,
                )
            }

            is CompactActivity.Fps -> {
                Text(
                    text = "${activity.fps}",
                    color =
                        if (isM3) {
                            m3Primary
                        } else if (activity.isSmooth) {
                            Color(0xFF30D158)
                        } else {
                            Color(0xFFFFD60A)
                        },
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            is CompactActivity.Ram -> {
                Text(
                    text = "${activity.usedPercent}%",
                    color = if (isM3) m3Primary else Color(0xFFBF5AF2),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            is CompactActivity.Weather -> {
                Text(
                    text = activity.temperatureC?.let { "$it°" } ?: "—",
                    color = if (isM3) m3Primary else Color.White,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            is CompactActivity.NetworkSpeed -> {
                Text(
                    text = "↓ ${activity.downloadSpeedFormatted}",
                    color = if (isM3) m3Primary else Color(0xFF64D2FF),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            is CompactActivity.Alarm -> {
                Text(
                    text = activity.label,
                    color = if (isM3) m3Primary else Color(0xFFFF9F0A),
                    fontSize = if (isCompactDual) 10.5.sp else 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            is CompactActivity.Charging -> {
                val mintChargingGreen = Color(0xFF7CE8A0)
                val chargingColor = if (isM3) m3Primary else mintChargingGreen
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End,
                ) {
                    Text(
                        text =
                            IslandChargeTelemetry.state
                                .collectAsState()
                                .value
                                ?.percent
                                ?.let { "$it%" } ?: "—",
                        color = chargingColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                    )
                    if (!isCompactDual) {
                        Spacer(modifier = Modifier.width(3.dp))
                        Box(
                            modifier = Modifier.size(20.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        .size(20.dp)
                                        .background(
                                            Brush.radialGradient(
                                                listOf(
                                                    chargingColor.copy(alpha = 0.52f),
                                                    chargingColor.copy(alpha = 0.20f),
                                                    Color.Transparent,
                                                ),
                                            ),
                                            shape = CircleShape,
                                        ),
                            )
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = stringResource(R.string.cd_charging),
                                tint = if (isM3) m3Primary else Color(0xFFB8FFD0),
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }
            }

            CompactActivity.Idle -> {
                Unit
            }
        }
    }

    if (isLeftCutout || isRightCutout) {
        // Side camera cut-out mode:
        // Leave 38dp clear over the camera cut-out, and group both minimised elements together on the opposite side with slight spacing!
        Row(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(
                        start =
                            if (isLeftCutout) {
                                38.dp
                            } else if (isCompactDual) {
                                11.dp
                            } else {
                                10.dp
                            },
                        end =
                            if (isRightCutout) {
                                38.dp
                            } else if (isCompactDual) {
                                11.dp
                            } else {
                                10.dp
                            },
                    ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp, if (isLeftCutout) Alignment.End else Alignment.Start),
        ) {
            leadingElement()
            trailingElement()
        }
    } else {
        val leftWeight =
            when (priority) {
                IslandPriority.NETWORK_SPEED -> 0.75f
                IslandPriority.FPS -> 0.85f
                IslandPriority.CALL, IslandPriority.SCREEN_RECORDING, IslandPriority.TIMER -> 0.85f
                IslandPriority.WEATHER -> 0.90f
                IslandPriority.ALARM -> 0.85f
                else -> 1f
            }
        val rightWeight =
            when (priority) {
                IslandPriority.NETWORK_SPEED -> 1.25f
                IslandPriority.FPS -> 1.15f
                IslandPriority.CALL, IslandPriority.SCREEN_RECORDING, IslandPriority.TIMER -> 1.15f
                IslandPriority.WEATHER -> 1.10f
                IslandPriority.ALARM -> 1.15f
                else -> 1f
            }
        val startPadding =
            (
                when {
                    priority == IslandPriority.CHARGING -> if (isCompactDual) 9.dp else 11.dp
                    isCompactDual -> 5.5.dp
                    else -> 8.dp
                }
            ) + teardropEarInset
        val endPadding = (if (isCompactDual) 10.dp else 8.dp) + teardropEarInset
        val centerSpacerWidth =
            when {
                isCompactDual -> 20.dp
                priority == IslandPriority.MEDIA -> 20.dp
                else -> 24.dp
            }
        Row(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(
                        start = startPadding,
                        end = endPadding,
                        top = if (isTeardropCutout) 2.dp else 0.dp,
                    ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // Leading content: Pinned strictly to the left of the camera punch hole
            Box(
                modifier = Modifier.weight(leftWeight),
                contentAlignment = Alignment.CenterStart,
            ) {
                leadingElement()
            }

            // Camera punch-hole deadzone
            Spacer(modifier = Modifier.width(centerSpacerWidth))

            // Trailing content: Pinned strictly to the right of the camera punch hole
            Box(
                modifier = Modifier.weight(rightWeight),
                contentAlignment = Alignment.CenterEnd,
            ) {
                trailingElement()
            }
        }
    }
}

internal sealed interface ExpandedActivity {
    data class Call(
        val call: ActiveCallState,
    ) : ExpandedActivity

    data class Recording(
        val recording: ScreenRecordingState,
    ) : ExpandedActivity

    data class Timer(
        val timer: ActiveTimerState,
    ) : ExpandedActivity

    data class Clock(
        val target: ClockTarget,
        val showDuo: Boolean,
    ) : ExpandedActivity

    data class Notification(
        val notification: NotificationInfo?,
        val maxLines: Int,
    ) : ExpandedActivity

    data class Charging(
        val charging: IslandStateManager.ChargingInfo?,
    ) : ExpandedActivity

    data class Progress(
        val notification: NotificationInfo?,
    ) : ExpandedActivity

    data class Media(
        val media: MediaInfo?,
        val spinningAlbumArt: Boolean,
        val wavyProgressBar: Boolean,
        val showLyrics: Boolean,
        val alignment: MediaControlAlignment,
        val layersOrder: List<MediaLayer>,
        val controlsScale: Float,
        val lyricsScale: Float,
    ) : ExpandedActivity

    data class Flashlight(
        val level: Int,
    ) : ExpandedActivity

    data class Fps(
        val info: FpsInfo,
    ) : ExpandedActivity

    data class Ram(
        val info: RamInfo,
    ) : ExpandedActivity

    data class Weather(
        val info: WeatherInfo,
    ) : ExpandedActivity

    data class NetworkSpeed(
        val info: NetworkSpeedInfo,
    ) : ExpandedActivity

    data class Alarm(
        val info: IslandStateManager.AlarmInfo?,
    ) : ExpandedActivity

    data object Idle : ExpandedActivity
}

@Composable
internal fun ExpandedCardContent(
    activity: ExpandedActivity,
    scale: Float,
    designLanguage: DesignLanguage,
    onCollapse: () -> Unit,
) {
    when (activity) {
        is ExpandedActivity.Call -> {
            ExpandedCallView(activity.call, onCollapse, scale, designLanguage = designLanguage)
        }

        is ExpandedActivity.Recording -> {
            ExpandedRecordingView(activity.recording, onCollapse, scale, designLanguage = designLanguage)
        }

        is ExpandedActivity.Timer -> {
            ExpandedTimerView(activity.timer, onCollapse, scale, designLanguage = designLanguage)
        }

        is ExpandedActivity.Clock -> {
            LocalClockFace(
                activity.target,
                onCollapse,
                glassEnabled = LocalIslandGlassEnabled.current,
                showDuo = activity.showDuo,
            )
        }

        is ExpandedActivity.Notification -> {
            if (LocalIslandDiscreet.current) {
                DiscreetNotificationCard(onCollapse)
            } else {
                ConversationPicker(activity.notification, onCollapse, scale, activity.maxLines, designLanguage)
            }
        }

        is ExpandedActivity.Charging -> {
            ExpandedChargingView(activity.charging, onCollapse, scale, designLanguage = designLanguage)
        }

        is ExpandedActivity.Progress -> {
            if (LocalIslandDiscreet.current) {
                DiscreetNotificationCard(onCollapse)
            } else if (activity.notification != null) {
                LiveActivityCard(activity.notification, onCollapse, scale, designLanguage)
            } else {
                ExpandedProgressView(activity.notification, onCollapse, scale, designLanguage = designLanguage)
            }
        }

        is ExpandedActivity.Media -> {
            ExpandedMediaView(
                media = activity.media,
                onCollapse = onCollapse,
                scale = scale,
                spinningAlbumArt = activity.spinningAlbumArt,
                wavyProgressBar = activity.wavyProgressBar,
                showMediaLyrics = activity.showLyrics,
                designLanguage = designLanguage,
                mediaControlAlignment = activity.alignment,
                mediaLayersOrder = activity.layersOrder,
                mediaControlsScale = activity.controlsScale,
                mediaLyricsScale = activity.lyricsScale,
            )
        }

        is ExpandedActivity.Flashlight -> {
            ExpandedFlashlightView(
                level = activity.level,
                onSetLevel = { newLevel ->
                    IslandStateManager.setFlashlightBrightness(newLevel)
                },
                onTurnOff = {
                    IslandStateManager.turnOffFlashlight()
                },
                onCollapse = onCollapse,
                scale = scale,
                designLanguage = designLanguage,
            )
        }

        is ExpandedActivity.Fps -> {
            ExpandedFpsView(fpsInfo = activity.info, onCollapse = onCollapse, scale = scale, designLanguage = designLanguage)
        }

        is ExpandedActivity.Ram -> {
            ExpandedRamView(ramInfo = activity.info, onCollapse = onCollapse, scale = scale, designLanguage = designLanguage)
        }

        is ExpandedActivity.Weather -> {
            ExpandedWeatherView(weatherInfo = activity.info, onCollapse = onCollapse, scale = scale, designLanguage = designLanguage)
        }

        is ExpandedActivity.NetworkSpeed -> {
            ExpandedNetworkSpeedView(
                networkSpeedInfo = activity.info,
                onCollapse = onCollapse,
                scale = scale,
                designLanguage = designLanguage,
            )
        }

        is ExpandedActivity.Alarm -> {
            ExpandedAlarmView(alarmInfo = activity.info, onCollapse = onCollapse, scale = scale, designLanguage = designLanguage)
        }

        ExpandedActivity.Idle -> {
            LaunchedEffect(Unit) {
                onCollapse()
            }
            ExpandedIdleView(onCollapse)
        }
    }
}
