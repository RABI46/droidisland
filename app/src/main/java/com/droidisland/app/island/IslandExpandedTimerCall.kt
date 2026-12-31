package com.droidisland.app.island

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.droidisland.app.R
import com.droidisland.app.model.ActiveCallState
import com.droidisland.app.model.ActiveTimerState
import com.droidisland.app.model.DesignLanguage
import java.util.Locale

@Composable
fun ExpandedTimerView(
    timer: ActiveTimerState,
    onCollapse: () -> Unit,
    scale: Float = 1.0f,
    designLanguage: DesignLanguage = DesignLanguage.DROIDBUBBLE,
) {
    val context = LocalContext.current
    val timerOrange = if (designLanguage == DesignLanguage.MATERIAL3) MaterialTheme.colorScheme.primary else Color(0xFFFF9F0A)
    val circleButtonSize = (46.dp * scale).coerceIn(38.dp, 54.dp)
    val iconSize = (22.dp * scale).coerceIn(18.dp, 26.dp)
    val timerSize = (22 * scale).coerceIn(18f, 26f).sp
    val subtitleSize = (12.5f * scale).coerceIn(11f, 14f).sp
    val timerBtnShape = if (designLanguage == DesignLanguage.MATERIAL3) M3CookieShape else CircleShape
    fun reportTimerAction(accepted: Boolean) {
        android.widget.Toast
            .makeText(
                context,
                if (accepted) R.string.timer_action_requested else R.string.timer_action_unavailable,
                android.widget.Toast.LENGTH_SHORT,
            ).show()
    }

    val remainingText = if (timer.isFinished) "00:00" else formatClock(timer.computeRemainingMs())
    val subtitleText =
        when {
            timer.isFinished -> "Time's up"
            timer.isPaused -> "Paused"
            else -> timer.label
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
                    .padding(end = 10.dp)
                    .clickable {
                        if (launchAppOrIntent(context, timer.packageName.ifBlank { null }, timer.contentIntent)) {
                            onCollapse()
                        } else {
                            reportTimerAction(false)
                        }
                    },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier =
                    Modifier
                        .size((40.dp * scale).coerceIn(34.dp, 46.dp))
                        .background(
                            Brush.radialGradient(
                                colors =
                                    listOf(
                                        timerOrange.copy(alpha = 0.28f),
                                        timerOrange.copy(alpha = 0.08f),
                                        Color.Transparent,
                                    ),
                            ),
                            shape = CircleShape,
                        ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Timer,
                    contentDescription = stringResource(R.string.cd_timer),
                    tint = timerOrange,
                    modifier = Modifier.size((24.dp * scale).coerceIn(20.dp, 28.dp)),
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(verticalArrangement = Arrangement.Center) {
                Text(
                    text = remainingText,
                    color = timerOrange,
                    fontSize = timerSize,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    maxLines = 1,
                )
                Text(
                    text = subtitleText,
                    color =
                        if (designLanguage ==
                            DesignLanguage.MATERIAL3
                        ) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            Color(0xFFA1A1AA)
                        },
                    fontSize = subtitleSize,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BouncyFilledTonalButton(
                onClick = { reportTimerAction(IslandStateManager.togglePauseTimer(timer)) },
                modifier = Modifier.size(circleButtonSize),
                shape = timerBtnShape,
                contentPadding = PaddingValues(0.dp),
                colors =
                    ButtonDefaults.filledTonalButtonColors(
                        containerColor =
                            if (designLanguage ==
                                DesignLanguage.MATERIAL3
                            ) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                Color(0xFFFF9F0A).copy(alpha = 0.24f)
                            },
                        contentColor =
                            if (designLanguage ==
                                DesignLanguage.MATERIAL3
                            ) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                Color(0xFFFF9F0A)
                            },
                    ),
            ) {
                Icon(
                    imageVector = if (timer.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    contentDescription = if (timer.isPaused) "Resume Timer" else "Pause Timer",
                    tint =
                        if (designLanguage ==
                            DesignLanguage.MATERIAL3
                        ) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            Color(0xFFFF9F0A)
                        },
                    modifier = Modifier.size(iconSize),
                )
            }

            BouncyFilledTonalButton(
                onClick = {
                    val accepted =
                        completeAcceptedAction(
                            attempt = { IslandStateManager.endTimer(timer) },
                            complete = onCollapse,
                        )
                    reportTimerAction(accepted)
                },
                modifier = Modifier.size(circleButtonSize),
                shape = timerBtnShape,
                contentPadding = PaddingValues(0.dp),
                colors =
                    ButtonDefaults.filledTonalButtonColors(
                        containerColor =
                            if (designLanguage ==
                                DesignLanguage.MATERIAL3
                            ) {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            } else {
                                Color(0xFF2C2C2E)
                            },
                        contentColor = if (designLanguage == DesignLanguage.MATERIAL3) MaterialTheme.colorScheme.onSurface else Color.White,
                    ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_end_timer),
                    tint = if (designLanguage == DesignLanguage.MATERIAL3) MaterialTheme.colorScheme.onSurface else Color.White,
                    modifier = Modifier.size(iconSize),
                )
            }
        }
    }
}

@Composable
fun ExpandedCallView(
    activeCall: ActiveCallState,
    onCollapse: () -> Unit,
    scale: Float = 1.0f,
    designLanguage: DesignLanguage = DesignLanguage.DROIDBUBBLE,
) {
    val context = LocalContext.current
    val minutes = activeCall.durationSeconds / 60
    val seconds = activeCall.durationSeconds % 60
    val timerText = String.format(Locale.US, "%02d:%02d", minutes, seconds)
    val callerSize = (16 * scale).coerceIn(14f, 19f).sp
    val timerSize = (13.5f * scale).coerceIn(12f, 16f).sp
    val circleButtonSize = (46.dp * scale).coerceIn(38.dp, 54.dp)
    val iconSize = (22.dp * scale).coerceIn(18.dp, 26.dp)

    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .padding(end = 10.dp)
                    .clickable {
                        launchAppOrIntent(context, activeCall.packageName, activeCall.contentIntent)
                        onCollapse()
                    },
            verticalArrangement = Arrangement.Center,
        ) {
            val callNameColor = if (designLanguage == DesignLanguage.MATERIAL3) MaterialTheme.colorScheme.onSurface else Color.White
            val callAccentColor = if (designLanguage == DesignLanguage.MATERIAL3) MaterialTheme.colorScheme.primary else Color(0xFF30D158)
            Text(
                text = activeCall.callerName.ifBlank { "Active Call" },
                color = callNameColor,
                fontSize = callerSize,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE),
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start,
            ) {
                Icon(
                    imageVector = Icons.Default.Call,
                    contentDescription = null,
                    tint = callAccentColor,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = timerText,
                    color = callAccentColor,
                    fontSize = timerSize,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.5.sp,
                    maxLines = 1,
                )
            }
        }

        val callSecondaryShape = if (designLanguage == DesignLanguage.MATERIAL3) M3CookieShape else CircleShape
        val audioHighlighted = activeCall.isMuted || activeCall.isSpeaker
        val callPrimaryShape = if (designLanguage == DesignLanguage.MATERIAL3) M3CloverShape else CircleShape
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BouncyFilledTonalButton(
                onClick = {
                    if (!IslandStateManager.toggleCallAudio(activeCall)) {
                        android.widget.Toast
                            .makeText(context, R.string.call_audio_action_unavailable, android.widget.Toast.LENGTH_SHORT)
                            .show()
                    }
                },
                modifier = Modifier.size(circleButtonSize),
                shape = callSecondaryShape,
                contentPadding = PaddingValues(0.dp),
                colors =
                    ButtonDefaults.filledTonalButtonColors(
                        containerColor =
                            if (designLanguage == DesignLanguage.MATERIAL3) {
                                if (audioHighlighted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest
                            } else {
                                if (audioHighlighted) Color.White else Color(0xFF2C2C2E)
                            },
                        contentColor =
                            if (designLanguage == DesignLanguage.MATERIAL3) {
                                if (audioHighlighted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            } else {
                                if (audioHighlighted) Color.Black else Color(0xFFF4F4F5)
                            },
                    ),
            ) {
                val secondaryIcon =
                    when {
                        activeCall.audioActionIsSpeaker -> Icons.AutoMirrored.Rounded.VolumeUp
                        activeCall.isMuted -> Icons.Rounded.MicOff
                        else -> Icons.Rounded.Mic
                    }
                Icon(
                    imageVector = secondaryIcon,
                    contentDescription = activeCall.audioActionLabel ?: stringResource(R.string.call_audio_controls),
                    modifier = Modifier.size(iconSize),
                )
            }

            BouncyFilledTonalButton(
                onClick = {
                    if (!IslandStateManager.endCall(activeCall)) {
                        val opened =
                            IslandStateManager.isCurrentCall(activeCall) &&
                                (launchAppOrIntent(context, null, activeCall.contentIntent) ||
                                    launchAppOrIntent(context, activeCall.packageName))
                        android.widget.Toast
                            .makeText(
                                context,
                                R.string.call_hang_up_unavailable,
                                android.widget.Toast.LENGTH_SHORT,
                            ).show()
                        if (opened) onCollapse()
                    }
                },
                modifier = Modifier.size(circleButtonSize),
                shape = callPrimaryShape,
                contentPadding = PaddingValues(0.dp),
                colors =
                    ButtonDefaults.filledTonalButtonColors(
                        containerColor =
                            if (designLanguage ==
                                DesignLanguage.MATERIAL3
                            ) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                Color(0xFFFF453A)
                            },
                        contentColor =
                            if (designLanguage ==
                                DesignLanguage.MATERIAL3
                            ) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                Color.White
                            },
                    ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CallEnd,
                    contentDescription = stringResource(R.string.cd_end_call),
                    tint = if (designLanguage == DesignLanguage.MATERIAL3) MaterialTheme.colorScheme.onErrorContainer else Color.White,
                    modifier = Modifier.size(iconSize),
                )
            }
        }
    }
}

@Composable
fun ExpandedIdleView(onCollapse: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.island_idle_title),
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.island_idle_subtitle),
            color = Color(0xFFA1A1AA),
            fontSize = 12.sp,
        )
        Spacer(modifier = Modifier.height(12.dp))
        BouncyFilledTonalButton(
            onClick = onCollapse,
            shape = RoundedCornerShape(16.dp),
            colors =
                ButtonDefaults.filledTonalButtonColors(
                    containerColor = Color(0xFF2C2C2E),
                    contentColor = Color.White,
                ),
        ) {
            Text(stringResource(R.string.action_collapse), fontSize = 12.sp)
        }
    }
}

@Composable
fun PulsingRecordingDot(
    modifier: Modifier = Modifier,
    dotColor: Color = Color(0xFFFF3B30),
) {
    val infiniteTransition = rememberInfiniteTransition(label = "recording_pulse")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(650, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
        label = "pulse_alpha",
    )

    Box(
        modifier =
            modifier
                .size(11.dp)
                .scale(1f + (alpha * 0.12f))
                .clip(CircleShape)
                .background(dotColor.copy(alpha = alpha)),
    )
}
