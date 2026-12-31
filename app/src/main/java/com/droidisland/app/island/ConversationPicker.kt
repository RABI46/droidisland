package com.droidisland.app.island

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.droidisland.app.R
import com.droidisland.app.model.DesignLanguage
import com.droidisland.app.model.NotificationInfo

@Composable
internal fun ConversationPicker(
    notification: NotificationInfo?,
    onCollapse: () -> Unit,
    scale: Float,
    maxLines: Int,
    designLanguage: DesignLanguage,
) {
    val items by IslandStateManager.conversations.collectAsState()
    var selected by remember { mutableStateOf(notification?.conversationId?.takeIf { items.size <= 1 }) }
    val grouped = items.size > 1
    val current = if (grouped) items.firstOrNull { it.conversationId == selected } else notification
    Column(Modifier.fillMaxSize()) {
        if (grouped) {
            val label = stringResource(R.string.conversation_count, items.size)
            Text(
                label,
                color = Color.White,
                style = MaterialTheme.typography.titleSmall,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable(enabled = current != null) {
                            IslandStateManager.setKeyboardFocused(false)
                            selected = null
                        }.padding(vertical = 6.dp),
            )
        }
        if (grouped && current == null) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                items.forEach { item ->
                    Text(
                        "${item.title} · ${item.appName}",
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable { selected = item.conversationId }
                                .padding(vertical = 10.dp),
                    )
                }
            }
        } else {
            key(current?.key) {
                DisposableEffect(Unit) { onDispose { IslandStateManager.setKeyboardFocused(false) } }
                ExpandedNotificationView(current, onCollapse, scale, maxLines, designLanguage)
            }
        }
    }
}
