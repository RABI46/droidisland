package com.droidisland.app.island.live

import com.droidisland.app.island.IslandStateManager
import com.droidisland.app.island.NotificationCardKind
import com.droidisland.app.island.NotificationOpenOrder
import com.droidisland.app.island.openNotificationContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.droidisland.app.R
import com.droidisland.app.model.DesignLanguage
import com.droidisland.app.model.LiveActivityDetails
import com.droidisland.app.model.NotificationInfo

/** Call only with a non-discreet notification. Each action targets this specific notification. */
@Composable
internal fun LiveActivityCard(
    notification: NotificationInfo,
    onCollapse: () -> Unit,
    scale: Float = 1f,
    designLanguage: DesignLanguage = DesignLanguage.DROIDBUBBLE,
) {
    val context = LocalContext.current
    val details = notification.liveActivityDetails
    val kind = details?.kind ?: LiveActivityDetails.Kind.TRANSFER
    val label =
        stringResource(
            when (kind) {
                LiveActivityDetails.Kind.NAVIGATION -> R.string.live_activity_navigation
                LiveActivityDetails.Kind.DELIVERY -> R.string.live_activity_delivery
                LiveActivityDetails.Kind.DOWNLOAD -> R.string.live_activity_download
                LiveActivityDetails.Kind.TRANSFER -> R.string.live_activity_transfer
            },
        )
    val measured =
        details?.percentage
            ?: if (details == null && !notification.isIndeterminate && notification.maxProgress > 0 && notification.progress >= 0) {
                (notification.progressFraction * 100).toInt()
            } else {
                null
            }
    val transfer = kind == LiveActivityDetails.Kind.DOWNLOAD || kind == LiveActivityDetails.Kind.TRANSFER
    val primary = if (designLanguage == DesignLanguage.MATERIAL3) MaterialTheme.colorScheme.onSurface else Color.White
    val secondary = if (designLanguage == DesignLanguage.MATERIAL3) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFFA1A1AA)
    val accent = if (designLanguage == DesignLanguage.MATERIAL3) MaterialTheme.colorScheme.primary else Color(0xFF64D2FF)
    val titleSize = (14f * scale).coerceIn(12f, 16f).sp
    val bodySize = (11.5f * scale).coerceIn(10f, 13f).sp
    val size = (36.dp * scale).coerceIn(30.dp, 44.dp)
    val text = details?.details ?: notification.text
    // Arrival/distance are explicitly matched phrases from the source, not estimated by DroidIsland.
    val routeSupplement =
        if (kind == LiveActivityDetails.Kind.NAVIGATION) {
            listOfNotNull(details?.distance, details?.arrival).joinToString(" • ")
        } else {
            ""
        }
    val action = if (transfer) notification.actions.firstOrNull { !it.isReply && it.actionIntent != null } else null

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(size).clip(RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) {
                val bitmap = notification.iconBitmap
                if (bitmap != null) {
                    Image(
                        bitmap.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.size(size),
                        contentScale = ContentScale.Fit,
                    )
                } else {
                    Icon(
                        imageVector =
                            when (kind) {
                                LiveActivityDetails.Kind.NAVIGATION -> Icons.Rounded.Navigation
                                LiveActivityDetails.Kind.DELIVERY -> Icons.Rounded.LocalShipping
                                LiveActivityDetails.Kind.DOWNLOAD -> Icons.Rounded.Download
                                LiveActivityDetails.Kind.TRANSFER -> Icons.Rounded.SwapHoriz
                            },
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(size * 0.68f),
                    )
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (notification.appName.isBlank()) label else "$label · ${notification.appName}",
                    color = accent,
                    fontSize = bodySize,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = notification.title.ifBlank { label },
                    color = primary,
                    fontSize = titleSize,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = {
                    if (openNotificationContent(
                            context, notification, NotificationCardKind.PROGRESS, NotificationOpenOrder.CONTENT_FIRST,
                        )
                    ) {
                        onCollapse()
                    }
                },
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.OpenInNew,
                    stringResource(R.string.live_activity_open_source),
                    tint = primary,
                    modifier = Modifier.size(19.dp),
                )
            }
            IconButton(
                onClick = { IslandStateManager.dismissProgress(notification.key) },
                modifier = Modifier.size(36.dp),
            ) {
                Icon(Icons.Rounded.Close, stringResource(R.string.cd_dismiss), tint = secondary, modifier = Modifier.size(19.dp))
            }
        }
        // Keep the app's original status, directions and ETA text. Never manufacture an ETA.
        if (text.isNotBlank()) {
            Text(text, color = secondary, fontSize = bodySize, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (routeSupplement.isNotBlank()) {
            Text(routeSupplement, color = primary, fontSize = bodySize, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (transfer) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (measured != null) {
                    LinearProgressIndicator(
                        progress = { measured.coerceIn(0, 100) / 100f },
                        modifier = Modifier.weight(1f).height(4.dp),
                        color = accent,
                        trackColor = secondary.copy(alpha = 0.20f),
                    )
                    Text("$measured%", color = accent, fontSize = bodySize, fontWeight = FontWeight.Bold)
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier.weight(1f).height(4.dp),
                        color = accent,
                        trackColor = secondary.copy(alpha = 0.20f),
                    )
                    Text(stringResource(R.string.live_activity_progress_unknown), color = secondary, fontSize = bodySize)
                }
                if (action != null) {
                    TextButton(onClick = {
                        if (!IslandStateManager.dispatchNotificationButton(notification, action, NotificationCardKind.PROGRESS)) {
                            android.widget.Toast.makeText(context, R.string.notification_open_unavailable, android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        Text(action.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = bodySize)
                    }
                }
            }
        }
    }
}
