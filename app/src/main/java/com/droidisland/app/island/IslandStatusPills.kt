package com.droidisland.app.island

import com.droidisland.app.island.clock.alarmCountdownText
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.AirplanemodeActive
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.droidisland.app.R
import com.droidisland.app.island.IslandStateManager.RingerMode
import com.droidisland.app.model.DesignLanguage
import kotlin.math.PI
import kotlin.math.sin

@Composable
internal fun BluetoothModePill(
    isLeftCutout: Boolean,
    isRightCutout: Boolean = false,
    bluetoothContentAlpha: Float,
    bluetoothCheckmarkAlpha: Float,
    bluetoothCheckmarkScale: Float,
    teardropEarRadius: Dp,
    designLanguage: DesignLanguage = DesignLanguage.DROIDBUBBLE,
) {
    val btTint = if (designLanguage == DesignLanguage.MATERIAL3) MaterialTheme.colorScheme.primary else Color.White
    if (isLeftCutout || isRightCutout) {
        Row(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(
                        start = if (isLeftCutout) 38.dp else 12.dp,
                        end = if (isRightCutout) 38.dp else 12.dp,
                    ).graphicsLayer { alpha = bluetoothContentAlpha },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp, if (isLeftCutout) Alignment.End else Alignment.Start),
        ) {
            Icon(
                imageVector = Icons.Default.Bluetooth,
                contentDescription = stringResource(R.string.control_bluetooth),
                tint = btTint,
                modifier = Modifier.size(18.dp),
            )
            if (bluetoothCheckmarkAlpha > 0.01f) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = stringResource(R.string.cd_connected),
                    tint = btTint,
                    modifier =
                        Modifier
                            .graphicsLayer {
                                alpha = bluetoothCheckmarkAlpha
                                scaleX = bluetoothCheckmarkScale
                                scaleY = bluetoothCheckmarkScale
                            }.size(18.dp),
                )
            }
        }
    } else {
        Row(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp + teardropEarRadius)
                    .graphicsLayer { alpha = bluetoothContentAlpha },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                Icon(
                    imageVector = Icons.Default.Bluetooth,
                    contentDescription = stringResource(R.string.control_bluetooth),
                    tint = btTint,
                    modifier = Modifier.size(19.dp),
                )
            }

            Spacer(modifier = Modifier.width(36.dp))

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterEnd,
            ) {
                if (bluetoothCheckmarkAlpha > 0.01f) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = stringResource(R.string.cd_connected),
                        tint = btTint,
                        modifier =
                            Modifier
                                .graphicsLayer {
                                    alpha = bluetoothCheckmarkAlpha
                                    scaleX = bluetoothCheckmarkScale
                                    scaleY = bluetoothCheckmarkScale
                                }.size(19.dp),
                    )
                }
            }
        }
    }
}

@Composable
internal fun RingerModePill(
    displayRingerMode: IslandStateManager.RingerMode,
    isLeftCutout: Boolean,
    isRightCutout: Boolean = false,
    ringerContentAlpha: Float,
    ringerSecondaryAlpha: Float,
    ringerSecondaryScale: Float,
    bellShakeRotation: Float,
    vibrateShakeOffset: Dp,
    teardropEarRadius: Dp,
    designLanguage: DesignLanguage = DesignLanguage.DROIDBUBBLE,
) {
    val isM3 = designLanguage == DesignLanguage.MATERIAL3
    val icon =
        when (displayRingerMode) {
            IslandStateManager.RingerMode.SILENT -> Icons.Default.NotificationsOff
            IslandStateManager.RingerMode.VIBRATE -> Icons.Default.Vibration
            IslandStateManager.RingerMode.RING -> Icons.Default.Notifications
        }
    val iconTint =
        if (displayRingerMode == IslandStateManager.RingerMode.SILENT) {
            if (isM3) MaterialTheme.colorScheme.error else Color(0xFFFF3B30)
        } else {
            if (isM3) MaterialTheme.colorScheme.primary else Color.White
        }
    val labelText =
        when (displayRingerMode) {
            IslandStateManager.RingerMode.SILENT -> "Silent"
            IslandStateManager.RingerMode.VIBRATE -> "Vibrate"
            IslandStateManager.RingerMode.RING -> "Ring"
        }
    val labelColor =
        if (displayRingerMode == IslandStateManager.RingerMode.SILENT) {
            if (isM3) MaterialTheme.colorScheme.error else Color(0xFFFF3B30)
        } else {
            if (isM3) MaterialTheme.colorScheme.onSurface else Color.White
        }

    if (isLeftCutout || isRightCutout) {
        Row(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(
                        start = if (isLeftCutout) 38.dp else 12.dp,
                        end = if (isRightCutout) 38.dp else 12.dp,
                    ).graphicsLayer { alpha = ringerContentAlpha },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp, if (isLeftCutout) Alignment.End else Alignment.Start),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = displayRingerMode.name,
                tint = iconTint,
                modifier =
                    Modifier
                        .graphicsLayer {
                            if (displayRingerMode == IslandStateManager.RingerMode.RING) {
                                transformOrigin = TransformOrigin(0.5f, 0.0f)
                                rotationZ = bellShakeRotation
                            } else if (displayRingerMode == IslandStateManager.RingerMode.VIBRATE) {
                                transformOrigin = TransformOrigin.Center
                                translationX = vibrateShakeOffset.toPx()
                            } else {
                                transformOrigin = TransformOrigin.Center
                            }
                        }.size(18.dp),
            )
            if (ringerSecondaryAlpha > 0.01f) {
                Text(
                    text = labelText,
                    color = labelColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier =
                        Modifier.graphicsLayer {
                            alpha = ringerSecondaryAlpha
                            scaleX = ringerSecondaryScale
                            scaleY = ringerSecondaryScale
                        },
                )
            }
        }
    } else {
        Row(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp + teardropEarRadius)
                    .graphicsLayer { alpha = ringerContentAlpha },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.weight(0.85f),
                contentAlignment = Alignment.CenterStart,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = displayRingerMode.name,
                    tint = iconTint,
                    modifier =
                        Modifier
                            .graphicsLayer {
                                if (displayRingerMode == IslandStateManager.RingerMode.RING) {
                                    transformOrigin = TransformOrigin(0.5f, 0.0f)
                                    rotationZ = bellShakeRotation
                                } else if (displayRingerMode == IslandStateManager.RingerMode.VIBRATE) {
                                    transformOrigin = TransformOrigin.Center
                                    translationX = vibrateShakeOffset.toPx()
                                } else {
                                    transformOrigin = TransformOrigin.Center
                                }
                            }.size(19.dp),
                )
            }

            Spacer(modifier = Modifier.width(28.dp))

            Box(
                modifier = Modifier.weight(1.15f),
                contentAlignment = Alignment.CenterEnd,
            ) {
                if (ringerSecondaryAlpha > 0.01f) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End,
                        modifier =
                            Modifier.graphicsLayer {
                                alpha = ringerSecondaryAlpha
                                scaleX = ringerSecondaryScale
                                scaleY = ringerSecondaryScale
                            },
                    ) {
                        Text(
                            text = labelText,
                            color = labelColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun AirplaneModePill(
    displayAirplaneMode: Boolean,
    isLeftCutout: Boolean,
    isRightCutout: Boolean = false,
    airplaneContentAlpha: Float,
    airplaneSecondaryAlpha: Float,
    airplaneSecondaryScale: Float,
    flightProgress: Float,
    teardropEarRadius: Dp,
    designLanguage: DesignLanguage = DesignLanguage.DROIDBUBBLE,
) {
    val isM3 = designLanguage == DesignLanguage.MATERIAL3
    val airplaneColor = if (isM3) MaterialTheme.colorScheme.primary else Color(0xFFFF9500)
    val labelColor = if (isM3) MaterialTheme.colorScheme.onSurface else Color.White
    val labelText = if (displayAirplaneMode) "On" else "Off"
    val p = flightProgress
    val transX =
        if (displayAirplaneMode) {
            (-42f * (1f - p)).dp
        } else {
            if (isLeftCutout || isRightCutout) (-32f * p).dp else (34f * p).dp
        }
    val transY =
        if (displayAirplaneMode) {
            ((1f - p) * 6f - kotlin.math.sin(p * Math.PI).toFloat() * 4f).dp
        } else {
            0.dp
        }
    val rotZ =
        if (displayAirplaneMode) {
            72f + (18f * p)
        } else {
            if (isLeftCutout || isRightCutout) -90f else 90f
        }
    val planeScale =
        if (displayAirplaneMode) {
            0.7f + (0.3f * p)
        } else {
            (1f - 0.85f * p).coerceAtLeast(0.1f)
        }
    val planeAlpha =
        if (displayAirplaneMode) {
            p.coerceIn(0f, 1f)
        } else {
            (1f - p).coerceIn(0f, 1f)
        }

    if (isLeftCutout || isRightCutout) {
        Row(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(
                        start = if (isLeftCutout) 38.dp else 12.dp,
                        end = if (isRightCutout) 38.dp else 12.dp,
                    ).graphicsLayer { alpha = airplaneContentAlpha },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp, if (isLeftCutout) Alignment.End else Alignment.Start),
        ) {
            Icon(
                imageVector = Icons.Default.AirplanemodeActive,
                contentDescription = stringResource(R.string.control_aeroplane),
                tint = airplaneColor,
                modifier =
                    Modifier
                        .graphicsLayer {
                            translationX = transX.toPx()
                            translationY = transY.toPx()
                            rotationZ = rotZ
                            scaleX = planeScale
                            scaleY = planeScale
                            alpha = planeAlpha
                        }.size(18.dp),
            )
            if (airplaneSecondaryAlpha > 0.01f) {
                Text(
                    text = labelText,
                    color = labelColor,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier =
                        Modifier.graphicsLayer {
                            alpha = airplaneSecondaryAlpha
                            scaleX = airplaneSecondaryScale
                            scaleY = airplaneSecondaryScale
                        },
                )
            }
        }
    } else {
        Row(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp + teardropEarRadius)
                    .graphicsLayer { alpha = airplaneContentAlpha },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.weight(0.85f),
                contentAlignment = Alignment.CenterStart,
            ) {
                Icon(
                    imageVector = Icons.Default.AirplanemodeActive,
                    contentDescription = stringResource(R.string.control_aeroplane),
                    tint = airplaneColor,
                    modifier =
                        Modifier
                            .graphicsLayer {
                                translationX = transX.toPx()
                                translationY = transY.toPx()
                                rotationZ = rotZ
                                scaleX = planeScale
                                scaleY = planeScale
                                alpha = planeAlpha
                            }.size(19.dp),
                )
            }

            Spacer(modifier = Modifier.width(28.dp))

            Box(
                modifier = Modifier.weight(1.15f),
                contentAlignment = Alignment.CenterEnd,
            ) {
                if (airplaneSecondaryAlpha > 0.01f) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End,
                        modifier =
                            Modifier.graphicsLayer {
                                alpha = airplaneSecondaryAlpha
                                scaleX = airplaneSecondaryScale
                                scaleY = airplaneSecondaryScale
                            },
                    ) {
                        Text(
                            text = labelText,
                            color = labelColor,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun GlassEdgeHighlight(
    glassEnabled: Boolean,
    glassOpacity: Int,
    cornerRadius: Dp,
    modifier: Modifier = Modifier,
) {
    if (glassEnabled) {
        val alphaMultiplier = (glassOpacity / 100f).coerceIn(0.25f, 1f)
        Box(
            modifier =
                modifier
                    .fillMaxWidth()
                    .padding(horizontal = (cornerRadius * 0.45f).coerceAtLeast(6.dp))
                    .height(1.2.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors =
                                listOf(
                                    Color.White.copy(alpha = 0.02f),
                                    Color.White.copy(alpha = 0.55f),
                                    Color.White.copy(alpha = 0.02f),
                                ),
                        ),
                    ),
        )
    }
}

@Composable
fun ExpandedAlarmView(
    alarmInfo: IslandStateManager.AlarmInfo?,
    onCollapse: () -> Unit,
    scale: Float = 1.0f,
    designLanguage: DesignLanguage = DesignLanguage.DROIDBUBBLE,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val openAlarmsLabel = stringResource(R.string.cd_open_alarms)
    val openAlarms = { openWidgetShortcut(context, onCollapse) { openIslandAlarms(context, alarmInfo?.showIntent) } }
    val iconSize = (30.dp * scale).coerceIn(24.dp, 36.dp)
    val iconGap = (12.dp * scale).coerceIn(8.dp, 16.dp)
    val titleSize = (20f * scale).coerceIn(17f, 24f).sp
    val subtitleSize = (13f * scale).coerceIn(11.5f, 15f).sp
    val circleButtonSize = (44.dp * scale).coerceIn(38.dp, 52.dp)
    val actionIconSize = (20.dp * scale).coerceIn(18.dp, 24.dp)

    val isM3 = designLanguage == DesignLanguage.MATERIAL3
    val iconColor = if (isM3) MaterialTheme.colorScheme.primary else Color(0xFFFF9F0A)
    val textColor = if (isM3) MaterialTheme.colorScheme.onSurface else Color.White
    val subColor = if (isM3) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFFA1A1AA)

    val timeText =
        alarmInfo?.formattedTime?.ifBlank { stringResource(R.string.cd_upcoming_alarm) } ?: stringResource(R.string.cd_upcoming_alarm)
    val subText =
        if (alarmInfo?.remainingMinutes != null) {
            alarmCountdownText(alarmInfo.remainingMinutes, compact = false)
        } else {
            stringResource(R.string.island_next_alarm)
        }

    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier =
                Modifier
                    .weight(1f)
                    .clickable(onClickLabel = openAlarmsLabel, onClick = openAlarms)
                    .padding(end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Default.Alarm,
                contentDescription = stringResource(R.string.cd_alarm),
                tint = iconColor,
                modifier = Modifier.size(iconSize),
            )

            Spacer(modifier = Modifier.width(iconGap))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = timeText,
                    color = textColor,
                    fontSize = titleSize,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    maxLines = 1,
                )

                Text(
                    text = subText,
                    color = subColor,
                    fontSize = subtitleSize,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        BouncyFilledTonalButton(
            onClick = openAlarms,
            modifier = Modifier.size(circleButtonSize),
            shape = if (isM3) M3CookieShape else CircleShape,
            contentPadding = PaddingValues(0.dp),
            colors =
                ButtonDefaults.filledTonalButtonColors(
                    containerColor = if (isM3) MaterialTheme.colorScheme.surfaceContainerHighest else Color(0xFF2C2C2E),
                    contentColor = if (isM3) MaterialTheme.colorScheme.onSurface else Color(0xFFF4F4F5),
                ),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                contentDescription = stringResource(R.string.cd_open_alarms),
                modifier = Modifier.size(actionIconSize),
            )
        }
    }
}

@Composable
internal fun TaskConfirmationPill(
    confirmation: IslandStateManager.TaskConfirmation?,
    isLeftCutout: Boolean,
    isRightCutout: Boolean = false,
    contentAlpha: Float,
    teardropEarRadius: Dp,
    designLanguage: DesignLanguage = DesignLanguage.DROIDBUBBLE,
) {
    if (confirmation == null) return
    val isM3 = designLanguage == DesignLanguage.MATERIAL3
    val checkmarkTint = if (isM3) MaterialTheme.colorScheme.primary else Color(0xFF30D158)
    val checkmarkScale = remember { Animatable(0.4f) }
    LaunchedEffect(confirmation.timestamp) {
        checkmarkScale.snapTo(0.4f)
        checkmarkScale.animateTo(
            1f,
            spring(dampingRatio = 0.52f, stiffness = 550f),
        )
    }

    if (isLeftCutout || isRightCutout) {
        Row(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(
                        start = if (isLeftCutout) 38.dp else 12.dp,
                        end = if (isRightCutout) 38.dp else 12.dp,
                    ).graphicsLayer { alpha = contentAlpha },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp, if (isLeftCutout) Alignment.End else Alignment.Start),
        ) {
            Icon(
                imageVector =
                    com.droidisland.app.tasks.TaskIcons
                        .getIcon(confirmation.iconName),
                contentDescription = confirmation.taskName,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = stringResource(R.string.cd_success),
                tint = checkmarkTint,
                modifier =
                    Modifier
                        .size(18.dp)
                        .graphicsLayer {
                            scaleX = checkmarkScale.value
                            scaleY = checkmarkScale.value
                        },
            )
        }
    } else {
        Row(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp + teardropEarRadius)
                    .graphicsLayer { alpha = contentAlpha },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                Icon(
                    imageVector =
                        com.droidisland.app.tasks.TaskIcons
                            .getIcon(confirmation.iconName),
                    contentDescription = confirmation.taskName,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(19.dp),
                )
            }

            Spacer(modifier = Modifier.width(28.dp))

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = stringResource(R.string.cd_success),
                    tint = checkmarkTint,
                    modifier =
                        Modifier
                            .size(19.dp)
                            .graphicsLayer {
                                scaleX = checkmarkScale.value
                                scaleY = checkmarkScale.value
                            },
                )
            }
        }
    }
}

@Composable
internal fun ClipboardPill(
    timestamp: Long?,
    isLeftCutout: Boolean,
    isRightCutout: Boolean = false,
    contentAlpha: Float,
    teardropEarRadius: Dp,
    designLanguage: DesignLanguage = DesignLanguage.DROIDBUBBLE,
) {
    val isM3 = designLanguage == DesignLanguage.MATERIAL3
    val clipboardTint = if (isM3) MaterialTheme.colorScheme.onSurface else Color.White
    val checkmarkTint = if (isM3) MaterialTheme.colorScheme.primary else Color(0xFF30D158)
    val checkmarkScale = remember { Animatable(0.4f) }
    LaunchedEffect(timestamp) {
        if (timestamp != null) {
            checkmarkScale.snapTo(0.4f)
            checkmarkScale.animateTo(
                1f,
                spring(dampingRatio = 0.52f, stiffness = 550f),
            )
        }
    }

    if (isLeftCutout || isRightCutout) {
        Row(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(
                        start = if (isLeftCutout) 38.dp else 12.dp,
                        end = if (isRightCutout) 38.dp else 12.dp,
                    ).graphicsLayer { alpha = contentAlpha },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp, if (isLeftCutout) Alignment.End else Alignment.Start),
        ) {
            Icon(
                imageVector = Icons.Default.ContentPaste,
                contentDescription = stringResource(R.string.cd_clipboard),
                tint = clipboardTint,
                modifier = Modifier.size(18.dp),
            )
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = stringResource(R.string.cd_copied),
                tint = checkmarkTint,
                modifier =
                    Modifier
                        .size(18.dp)
                        .graphicsLayer {
                            scaleX = checkmarkScale.value
                            scaleY = checkmarkScale.value
                        },
            )
        }
    } else {
        Row(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp + teardropEarRadius)
                    .graphicsLayer { alpha = contentAlpha },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                Icon(
                    imageVector = Icons.Default.ContentPaste,
                    contentDescription = stringResource(R.string.cd_clipboard),
                    tint = clipboardTint,
                    modifier = Modifier.size(19.dp),
                )
            }

            Spacer(modifier = Modifier.width(28.dp))

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = stringResource(R.string.cd_copied),
                    tint = checkmarkTint,
                    modifier =
                        Modifier
                            .size(19.dp)
                            .graphicsLayer {
                                scaleX = checkmarkScale.value
                                scaleY = checkmarkScale.value
                            },
                )
            }
        }
    }
}
