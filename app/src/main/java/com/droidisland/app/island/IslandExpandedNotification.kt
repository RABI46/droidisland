package com.droidisland.app.island

import com.droidisland.app.island.charging.AdvancedChargeCard
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.droidisland.app.R
import com.droidisland.app.model.DesignLanguage
import com.droidisland.app.model.NotificationInfo
import com.droidisland.app.model.ScreenRecordingState
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun ExpandedChargingView(
    charging: IslandStateManager.ChargingInfo?,
    onCollapse: () -> Unit,
    scale: Float = 1.0f,
    designLanguage: DesignLanguage = DesignLanguage.DROIDBUBBLE,
) {
    val context = LocalContext.current
    AdvancedChargeCard(onOpenBattery = {
        openWidgetShortcut(context, onCollapse) { openIslandBattery(context) }
    }, scale = scale)
}

@Composable
internal fun DiscreetNotificationCard(onCollapse: () -> Unit) {
    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(R.string.quick_tools_private_notification),
            modifier = Modifier.weight(1f),
            color = Color(0xFFF4F4F5),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        BouncyIconButton(onClick = onCollapse) {
            Icon(Icons.Rounded.Close, stringResource(R.string.cd_dismiss), tint = Color(0xFFF4F4F5))
        }
    }
}

@Composable
fun ExpandedNotificationView(
    notification: NotificationInfo?,
    onCollapse: () -> Unit,
    scale: Float = 1.0f,
    maxLines: Int = 2,
    designLanguage: DesignLanguage = DesignLanguage.DROIDBUBBLE,
) {
    val context = LocalContext.current
    var isReplying by remember(notification?.key, notification?.listenerActionToken) { mutableStateOf(false) }
    var replyText by remember(notification?.key, notification?.listenerActionToken) { mutableStateOf("") }

    val replyAction =
        remember(notification) {
            notification?.actions?.firstOrNull { it.isReply }
        }

    fun openNotification(preferContent: Boolean = true) {
        val opened =
            completeAcceptedAction(
                attempt = {
                    openNotificationContent(
                        context, notification, NotificationCardKind.NOTIFICATION,
                        if (preferContent) NotificationOpenOrder.CONTENT_FIRST else NotificationOpenOrder.APP_FIRST,
                    )
                },
                complete = {
                    IslandStateManager.setKeyboardFocused(false)
                    onCollapse()
                },
            )
        if (!opened) {
            android.widget.Toast
                .makeText(context, R.string.notification_open_unavailable, android.widget.Toast.LENGTH_SHORT)
                .show()
        }
    }

    fun sendReply(text: String) {
        if (text.isBlank() || notification == null) return
        val action = replyAction ?: return
        if (!IslandStateManager.dispatchNotificationButton(
                notification, action, NotificationCardKind.NOTIFICATION, replyText = text.trim(),
            )
        ) {
            android.widget.Toast
                .makeText(context, R.string.reply_unavailable, android.widget.Toast.LENGTH_SHORT)
                .show()
            return
        }
        IslandStateManager.setKeyboardFocused(false)
        onCollapse()
    }

    val iconSize = (40.dp * scale).coerceIn(32.dp, 48.dp)
    val iconGap = (12.dp * scale).coerceIn(8.dp, 16.dp)
    val titleSize = (17 * scale).coerceIn(14f, 19f).sp
    val appNameSize = (13 * scale).coerceIn(11.5f, 15f).sp
    val bodySize = (15 * scale).coerceIn(13f, 17f).sp
    val bodyLineHeight = (20 * scale).coerceIn(17f, 22f).sp
    val bodyMaxLines = maxLines
    val buttonHeight = (38.dp * scale).coerceIn(32.dp, 44.dp)
    val buttonFontSize = (13.5f * scale).coerceIn(12f, 15f).sp

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Top section: Header + Body text
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // App icon (tap to open app)
                Box(
                    modifier =
                        Modifier
                            .size(iconSize)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF2C2C2E))
                            .clickable {
                                openNotification(preferContent = false)
                            },
                    contentAlignment = Alignment.Center,
                ) {
                    if (notification?.iconBitmap != null) {
                        Image(
                            bitmap = notification.iconBitmap.asImageBitmap(),
                            contentDescription = stringResource(R.string.cd_app_icon),
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = null,
                            tint = Color(0xFFE5E5EA),
                            modifier = Modifier.size((24.dp * scale).coerceIn(18.dp, 28.dp)),
                        )
                    }
                }

                Spacer(modifier = Modifier.width(iconGap))

                val notifTitleColor = if (designLanguage == DesignLanguage.MATERIAL3) MaterialTheme.colorScheme.onSurface else Color.White
                val notifSubColor =
                    if (designLanguage ==
                        DesignLanguage.MATERIAL3
                    ) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        Color(0xFFA1A1AA)
                    }
                val notifDismissTint =
                    if (designLanguage ==
                        DesignLanguage.MATERIAL3
                    ) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        Color(0xFF8E8E93)
                    }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = notification?.title ?: "Notification",
                        color = notifTitleColor,
                        fontSize = titleSize,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE),
                    )
                    Text(
                        text = notification?.appName ?: "",
                        color = notifSubColor,
                        fontSize = appNameSize,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                BouncyIconButton(
                    onClick = {
                        IslandStateManager.setKeyboardFocused(false)
                        notification?.key?.let(IslandStateManager::removeNotification)
                        onCollapse()
                    },
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_dismiss),
                        tint = notifDismissTint,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            if (!notification?.text.isNullOrBlank()) {
                Spacer(modifier = Modifier.height((6.dp * scale).coerceIn(3.dp, 8.dp)))

                Text(
                    text = notification?.text ?: "",
                    color = Color(0xFFF4F4F5),
                    fontSize = bodySize,
                    lineHeight = bodyLineHeight,
                    fontWeight = FontWeight.Normal,
                    maxLines = bodyMaxLines,
                    overflow = TextOverflow.Ellipsis,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable { openNotification() },
                )
            }
        }

        // Action Section: Either Inline Reply Row or Action Buttons
        if (isReplying) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Smart reply choices chips
                val smartChoices =
                    remember(replyAction) {
                        val choices = replyAction?.remoteInputChoices ?: emptyList()
                        if (choices.isNotEmpty()) choices else listOf("OK", "Sure", "Thanks!")
                    }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    smartChoices.take(3).forEach { choice ->
                        val (chipInteraction, chipBounce) = rememberBounceButtonState()
                        Box(
                            modifier =
                                Modifier
                                    .then(chipBounce)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF2C2C2E))
                                    .clickable(
                                        interactionSource = chipInteraction,
                                        indication = null,
                                    ) { sendReply(choice) }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = choice,
                                color = Color(0xFFE5E5EA),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }

                // Inline Reply Text Input Row
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .clip(RoundedCornerShape(21.dp))
                            .background(Color(0xFF212121))
                            .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicTextField(
                        value = replyText,
                        onValueChange = { replyText = it },
                        modifier =
                            Modifier
                                .weight(1f)
                                .onFocusChanged { focusState ->
                                    if (focusState.isFocused) {
                                        IslandStateManager.setKeyboardFocused(true)
                                    }
                                },
                        textStyle =
                            TextStyle(
                                color = Color.White,
                                fontSize = 14.sp,
                            ),
                        singleLine = true,
                        cursorBrush = SolidColor(Color(0xFFE5E5EA)),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { sendReply(replyText) }),
                        decorationBox = { innerTextField ->
                            if (replyText.isEmpty()) {
                                Text(
                                    text = replyAction?.remoteInputLabel ?: "Type a reply...",
                                    color = Color(0xFF71717A),
                                    fontSize = 14.sp,
                                )
                            }
                            innerTextField()
                        },
                    )

                    BouncyIconButton(
                        onClick = { sendReply(replyText) },
                        enabled = replyText.isNotBlank(),
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = stringResource(R.string.cd_send_reply),
                            tint = if (replyText.isNotBlank()) Color.White else Color(0xFF52525B),
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    BouncyIconButton(
                        onClick = {
                            isReplying = false
                            IslandStateManager.setKeyboardFocused(false)
                        },
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_cancel),
                            tint = Color(0xFF71717A),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        } else {
            // Action Buttons: Taller, dynamically dividing available width equally, spaced by 4dp,
            // with inner corners facing adjacent buttons being squarish
            val openActionLabel =
                stringResource(
                    if (notification?.key == INSTALLATION_PREVIEW_KEY) R.string.action_close else R.string.action_open,
                )
            val actionItems =
                remember(notification, replyAction) {
                    val list = mutableListOf<NotificationActionItem>()
                    val otherActions = notification?.actions.orEmpty().filterNot { it.isReply }
                    (listOfNotNull(replyAction) + otherActions).take(2).forEach { action ->
                        val isThisReply = action.isReply
                        list.add(
                            NotificationActionItem(
                                title = action.title,
                                isPrimary = false,
                                onClick = {
                                    if (isThisReply) {
                                        isReplying = true
                                        IslandStateManager.setKeyboardFocused(true)
                                    } else {
                                        if (IslandStateManager.dispatchNotificationButton(notification, action, NotificationCardKind.NOTIFICATION)) {
                                            onCollapse()
                                        } else {
                                            android.widget.Toast
                                                .makeText(context, R.string.notification_open_unavailable, android.widget.Toast.LENGTH_SHORT)
                                                .show()
                                        }
                                    }
                                },
                            ),
                        )
                    }
                    list.add(
                        NotificationActionItem(
                            title = openActionLabel,
                            isPrimary = true,
                            onClick = { openNotification() },
                        ),
                    )
                    list
                }

            val totalButtons = actionItems.size
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                actionItems.forEachIndexed { index, item ->
                    val shape =
                        when {
                            totalButtons <= 1 -> {
                                RoundedCornerShape(14.dp)
                            }

                            index == 0 -> {
                                RoundedCornerShape(
                                    topStart = 14.dp,
                                    bottomStart = 14.dp,
                                    topEnd = 4.dp,
                                    bottomEnd = 4.dp,
                                )
                            }

                            index == totalButtons - 1 -> {
                                RoundedCornerShape(
                                    topStart = 4.dp,
                                    bottomStart = 4.dp,
                                    topEnd = 14.dp,
                                    bottomEnd = 14.dp,
                                )
                            }

                            else -> {
                                RoundedCornerShape(4.dp)
                            }
                        }

                    BouncyFilledTonalButton(
                        onClick = item.onClick,
                        modifier =
                            Modifier
                                .weight(1f)
                                .height(buttonHeight),
                        shape = shape,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        colors =
                            ButtonDefaults.filledTonalButtonColors(
                                containerColor =
                                    when (designLanguage) {
                                        DesignLanguage.MATERIAL3 -> {
                                            if (item.isPrimary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest
                                        }

                                        DesignLanguage.GLASS -> {
                                            if (item.isPrimary) {
                                                Color.White.copy(
                                                    alpha = 0.24f,
                                                )
                                            } else {
                                                Color.White.copy(alpha = 0.10f)
                                            }
                                        }

                                        DesignLanguage.DROIDBUBBLE -> {
                                            if (item.isPrimary) Color(0xFFE5E5EA) else Color(0xFF2C2C2E)
                                        }
                                    },
                                contentColor =
                                    when (designLanguage) {
                                        DesignLanguage.MATERIAL3 -> if (item.isPrimary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                        DesignLanguage.GLASS -> if (item.isPrimary) Color.White else Color(0xFFF4F4F5)
                                        DesignLanguage.DROIDBUBBLE -> if (item.isPrimary) Color.Black else Color(0xFFF4F4F5)
                                    },
                            ),
                    ) {
                        Text(
                            text = item.title,
                            fontSize = buttonFontSize,
                            fontWeight = if (item.isPrimary) FontWeight.Bold else FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

private data class NotificationActionItem(
    val title: String,
    val isPrimary: Boolean,
    val onClick: () -> Unit,
)

@Composable
fun ExpandedProgressView(
    notification: NotificationInfo?,
    onCollapse: () -> Unit,
    scale: Float = 1.0f,
    designLanguage: DesignLanguage = DesignLanguage.DROIDBUBBLE,
) {
    val context = LocalContext.current
    val progressFraction = notification?.progressFraction ?: 0f
    val isIndet = notification?.isIndeterminate == true
    val percentageText = if (isIndet) "" else "${(progressFraction * 100).roundToInt()}%"

    fun openProgressApp() {
        completeAcceptedAction(
            attempt = {
                openNotificationContent(context, notification, NotificationCardKind.PROGRESS, NotificationOpenOrder.APP_FIRST)
            },
            complete = onCollapse,
        )
    }

    val iconSize = (38.dp * scale).coerceIn(30.dp, 46.dp)
    val iconGap = (10.dp * scale).coerceIn(8.dp, 14.dp)
    val titleSize = (15.5f * scale).coerceIn(13.5f, 18f).sp
    val subtitleSize = (12.5f * scale).coerceIn(11f, 14.5f).sp
    val circleButtonSize = (46.dp * scale).coerceIn(38.dp, 54.dp)
    val actionIconSize = (21.dp * scale).coerceIn(17.dp, 25.dp)

    val rawProgressText = notification?.text ?: ""
    val displayProgressText =
        remember(rawProgressText, notification?.appName) {
            var s = rawProgressText.trim()
            while (s.startsWith("•") || s.startsWith("·") || s.startsWith("-")) {
                s = s.substring(1).trim()
            }
            while (s.endsWith("•") || s.endsWith("·") || s.endsWith("-")) {
                s = s.substring(0, s.length - 1).trim()
            }
            s.ifBlank { notification?.appName?.ifBlank { "In progress..." } ?: "In progress..." }
        }

    val primaryAction =
        remember(notification) {
            notification?.actions?.firstOrNull()
        }

    val isDestructiveAction =
        remember(primaryAction) {
            val t = primaryAction?.title ?: ""
            t.contains("cancel", ignoreCase = true) ||
                t.contains("stop", ignoreCase = true) ||
                t.contains("abort", ignoreCase = true) ||
                t.contains("delete", ignoreCase = true) ||
                t.contains("discard", ignoreCase = true) ||
                t.contains("dismiss", ignoreCase = true)
        }

    val primaryActionIcon =
        remember(primaryAction) {
            val t = primaryAction?.title ?: ""
            when {
                t.contains("pause", ignoreCase = true) -> Icons.Rounded.Pause

                t.contains("resume", ignoreCase = true) ||
                    t.contains("play", ignoreCase = true) ||
                    t.contains("start", ignoreCase = true) ||
                    t.contains("continue", ignoreCase = true) -> Icons.Rounded.PlayArrow

                t.contains("retry", ignoreCase = true) ||
                    t.contains("restart", ignoreCase = true) -> Icons.Rounded.Refresh

                t.contains("stop", ignoreCase = true) -> Icons.Rounded.Stop

                t.contains("cancel", ignoreCase = true) ||
                    t.contains("abort", ignoreCase = true) ||
                    t.contains("close", ignoreCase = true) ||
                    t.contains("dismiss", ignoreCase = true) -> Icons.Rounded.Close

                else -> Icons.Rounded.Check
            }
        }

    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // Left section: App Icon + Title/Subtitle + Thin Progress Bar
        Row(
            modifier =
                Modifier
                    .weight(1f)
                    .padding(end = 10.dp)
                    .clickable { openProgressApp() },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val hasIconBitmap = notification?.iconBitmap != null
            Box(
                modifier =
                    Modifier
                        .size(iconSize)
                        .clip(RoundedCornerShape(10.dp))
                        .then(
                            if (!hasIconBitmap) {
                                Modifier.background(Color(0xFF212121))
                            } else {
                                Modifier
                            },
                        ),
                contentAlignment = Alignment.Center,
            ) {
                if (notification?.iconBitmap != null) {
                    Image(
                        bitmap = notification.iconBitmap.asImageBitmap(),
                        contentDescription = stringResource(R.string.cd_app_icon),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = null,
                        tint = Color(0xFFE5E5EA),
                        modifier = Modifier.size((22.dp * scale).coerceIn(17.dp, 26.dp)),
                    )
                }
            }

            Spacer(modifier = Modifier.width(iconGap))

            val progTitleColor = if (designLanguage == DesignLanguage.MATERIAL3) MaterialTheme.colorScheme.onSurface else Color.White
            val progSubColor =
                if (designLanguage ==
                    DesignLanguage.MATERIAL3
                ) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    Color(0xFFA1A1AA)
                }
            val progPctColor = if (designLanguage == DesignLanguage.MATERIAL3) MaterialTheme.colorScheme.primary else Color(0xFF64D2FF)
            val progBarColor = if (designLanguage == DesignLanguage.MATERIAL3) MaterialTheme.colorScheme.primary else Color(0xFFE5E5EA)
            val progTrackColor =
                if (designLanguage ==
                    DesignLanguage.MATERIAL3
                ) {
                    MaterialTheme.colorScheme.surfaceVariant
                } else {
                    Color(0xFF2C2C2E)
                }

            val cleanTrackColor =
                if (designLanguage == DesignLanguage.MATERIAL3) {
                    MaterialTheme.colorScheme.surfaceVariant
                } else {
                    Color.White.copy(alpha = 0.14f)
                }
            val animatedProgress by animateFloatAsState(
                targetValue = progressFraction,
                animationSpec = spring(dampingRatio = 0.85f, stiffness = 320f),
                label = "expandedProgressFill",
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = notification?.title?.ifBlank { "Downloading" } ?: "Downloading",
                    color = progTitleColor,
                    fontSize = titleSize,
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
                    if (!isIndet && percentageText.isNotEmpty()) {
                        Text(
                            text = percentageText,
                            color = progPctColor,
                            fontSize = subtitleSize,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                        Text(
                            text = " • ",
                            color = Color(0xFF71717A),
                            fontSize = subtitleSize,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Text(
                        text = displayProgressText,
                        color = progSubColor,
                        fontSize = subtitleSize,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                if (isIndet) {
                    LinearProgressIndicator(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(3.5.dp)
                                .clip(RoundedCornerShape(2.dp)),
                        color = progBarColor,
                        trackColor = cleanTrackColor,
                        strokeCap = StrokeCap.Round,
                        gapSize = 0.dp,
                    )
                } else {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(3.5.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(cleanTrackColor),
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(animatedProgress.coerceIn(0f, 1f))
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(progBarColor),
                        )
                    }
                }
            }
        }

        // Right section: Circular Icon Buttons matching Screen Recording and Call cards
        val progActionShape = if (designLanguage == DesignLanguage.MATERIAL3) M3CookieShape else CircleShape
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (primaryAction != null) {
                BouncyFilledTonalButton(
                    onClick = {
                        val accepted = IslandStateManager.dispatchNotificationButton(notification, primaryAction, NotificationCardKind.PROGRESS)
                        if (isDestructiveAction && accepted) {
                            onCollapse()
                        } else if (!accepted) {
                            android.widget.Toast
                                .makeText(context, R.string.notification_open_unavailable, android.widget.Toast.LENGTH_SHORT)
                                .show()
                        }
                    },
                    modifier = Modifier.size(circleButtonSize),
                    shape = progActionShape,
                    contentPadding = PaddingValues(0.dp),
                    colors =
                        ButtonDefaults.filledTonalButtonColors(
                            containerColor =
                                if (designLanguage == DesignLanguage.MATERIAL3) {
                                    if (isDestructiveAction) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHighest
                                } else {
                                    if (isDestructiveAction) Color(0xFFFF453A).copy(alpha = 0.22f) else Color(0xFF2C2C2E)
                                },
                            contentColor =
                                if (designLanguage == DesignLanguage.MATERIAL3) {
                                    if (isDestructiveAction) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface
                                } else {
                                    if (isDestructiveAction) Color(0xFFFF453A) else Color(0xFFF4F4F5)
                                },
                        ),
                ) {
                    val actIconTint =
                        if (designLanguage == DesignLanguage.MATERIAL3) {
                            if (isDestructiveAction) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface
                        } else {
                            if (isDestructiveAction) Color(0xFFFF453A) else Color(0xFFF4F4F5)
                        }
                    Icon(
                        imageVector = primaryActionIcon,
                        contentDescription = primaryAction.title,
                        tint = actIconTint,
                        modifier = Modifier.size(actionIconSize),
                    )
                }
            } else {
                BouncyFilledTonalButton(
                    onClick = {
                        IslandStateManager.dismissProgress()
                        onCollapse()
                    },
                    modifier = Modifier.size(circleButtonSize),
                    shape = progActionShape,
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
                            contentColor =
                                if (designLanguage ==
                                    DesignLanguage.MATERIAL3
                                ) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    Color(0xFFF4F4F5)
                                },
                        ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_dismiss),
                        tint = if (designLanguage == DesignLanguage.MATERIAL3) MaterialTheme.colorScheme.onSurface else Color(0xFFF4F4F5),
                        modifier = Modifier.size(actionIconSize),
                    )
                }
            }
        }
    }
}

@Composable
fun ExpandedRecordingView(
    recording: ScreenRecordingState,
    onCollapse: () -> Unit,
    scale: Float = 1.0f,
    designLanguage: DesignLanguage = DesignLanguage.DROIDBUBBLE,
) {
    val context = LocalContext.current
    val minutes = recording.durationSeconds / 60
    val seconds = recording.durationSeconds % 60
    val timerText = String.format(Locale.US, "%02d:%02d", minutes, seconds)
    val timerSize = (22 * scale).coerceIn(18f, 26f).sp
    val circleButtonSize = (46.dp * scale).coerceIn(38.dp, 54.dp)
    val iconSize = (22.dp * scale).coerceIn(18.dp, 26.dp)

    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start,
        ) {
            Box(
                modifier = Modifier.size(18.dp),
                contentAlignment = Alignment.Center,
            ) {
                PulsingRecordingDot(modifier = Modifier.size(11.dp))
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = timerText,
                color = if (designLanguage == DesignLanguage.MATERIAL3) MaterialTheme.colorScheme.onSurface else Color.White,
                fontSize = timerSize,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp,
                maxLines = 1,
            )
        }

        val recSecondaryShape = if (designLanguage == DesignLanguage.MATERIAL3) M3CookieShape else CircleShape
        val recPrimaryShape = if (designLanguage == DesignLanguage.MATERIAL3) M3CloverShape else CircleShape
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BouncyFilledTonalButton(
                onClick = {
                    val accepted = IslandStateManager.togglePauseRecording(recording)
                    android.widget.Toast
                        .makeText(
                            context,
                            if (accepted) R.string.recording_action_requested else R.string.recording_action_unavailable,
                            android.widget.Toast.LENGTH_SHORT,
                        ).show()
                },
                modifier = Modifier.size(circleButtonSize),
                shape = recSecondaryShape,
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
                        contentColor =
                            if (designLanguage ==
                                DesignLanguage.MATERIAL3
                            ) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                Color(0xFFF4F4F5)
                            },
                    ),
            ) {
                Icon(
                    imageVector = if (recording.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    contentDescription = if (recording.isPaused) "Resume" else "Pause",
                    modifier = Modifier.size(iconSize),
                )
            }

            BouncyFilledTonalButton(
                onClick = {
                    val accepted =
                        completeAcceptedAction(
                            attempt = { IslandStateManager.stopRecording(recording) },
                            complete = onCollapse,
                        )
                    android.widget.Toast
                        .makeText(
                            context,
                            if (accepted) R.string.recording_action_requested else R.string.recording_action_unavailable,
                            android.widget.Toast.LENGTH_SHORT,
                        ).show()
                },
                modifier = Modifier.size(circleButtonSize),
                shape = recPrimaryShape,
                contentPadding = PaddingValues(0.dp),
                colors =
                    ButtonDefaults.filledTonalButtonColors(
                        containerColor =
                            if (designLanguage ==
                                DesignLanguage.MATERIAL3
                            ) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                Color(0xFFFF453A).copy(alpha = 0.22f)
                            },
                        contentColor =
                            if (designLanguage ==
                                DesignLanguage.MATERIAL3
                            ) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                Color(0xFFFF453A)
                            },
                    ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Stop,
                    contentDescription = stringResource(R.string.cd_stop),
                    tint =
                        if (designLanguage ==
                            DesignLanguage.MATERIAL3
                        ) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            Color(0xFFFF453A)
                        },
                    modifier = Modifier.size(iconSize),
                )
            }
        }
    }
}
