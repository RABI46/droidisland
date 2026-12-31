package com.droidisland.app.ui.main

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.droidisland.app.R
import com.droidisland.app.model.IslandFeature
import com.droidisland.app.model.IslandSettings
import com.droidisland.app.model.canonicalFeatureOrder
import com.droidisland.app.theme.CleanSwitch
import com.droidisland.app.ui.components.GroupPosition
import com.droidisland.app.ui.components.SettingsCardItem

@Composable
internal fun IslandActivityPriorityEditor(
    settings: IslandSettings,
    onUpdateSettings: ((IslandSettings) -> IslandSettings) -> Unit,
    onDraggingChanged: (Boolean) -> Unit,
) {
    val view = LocalView.current
    val reorderableKeys =
        remember(settings.featurePriorities) {
            canonicalFeatureOrder(settings.featurePriorities).toMutableStateList()
        }
    var draggingKey by remember { mutableStateOf<IslandFeature?>(null) }
    var dragOffset by remember { mutableStateOf(0f) }
    var itemHeightPx by remember { mutableStateOf(0f) }

    LaunchedEffect(settings.featurePriorities) {
        if (draggingKey == null) {
            val list = canonicalFeatureOrder(settings.featurePriorities)
            if (reorderableKeys.toList() != list) {
                reorderableKeys.clear()
                reorderableKeys.addAll(list)
            }
        }
    }

    val density = LocalDensity.current
    val cardGapPx = with(density) { 4.dp.toPx() }
    val effectiveCardHeight = if (itemHeightPx > 0f) itemHeightPx else with(density) { 64.dp.toPx() }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        reorderableKeys.forEachIndexed { index, featureKey ->
            key(featureKey) {
                val currentKey = featureKey
                val isBeingDragged = draggingKey == currentKey
                val zIdx = if (isBeingDragged) 10f else 1f

                val itemPosition =
                    when {
                        index == 0 -> GroupPosition.TOP
                        index == reorderableKeys.size - 1 -> GroupPosition.BOTTOM
                        else -> GroupPosition.MIDDLE
                    }

                val isFeatureChecked = currentKey.enabled(settings)

                val featureTitle =
                    when (currentKey) {
                        IslandFeature.CALL -> {
                            stringResource(R.string.activity_calls)
                        }

                        IslandFeature.MEDIA -> {
                            stringResource(R.string.activity_media)
                        }

                        IslandFeature.NOTIFICATION -> {
                            stringResource(R.string.activity_notifications)
                        }

                        IslandFeature.PROGRESS -> {
                            stringResource(R.string.activity_progress)
                        }

                        IslandFeature.RECORDING -> {
                            stringResource(R.string.activity_recording)
                        }

                        IslandFeature.FLASHLIGHT -> {
                            stringResource(R.string.activity_flashlight)
                        }

                        IslandFeature.PERSISTENT_CHARGING -> {
                            stringResource(
                                R.string.activity_persistent_charging,
                            )
                        }

                        IslandFeature.ALARM -> {
                            stringResource(R.string.activity_alarms)
                        }

                        IslandFeature.TIMER -> {
                            stringResource(R.string.activity_timers)
                        }

                        IslandFeature.FPS -> {
                            stringResource(R.string.activity_fps)
                        }

                        IslandFeature.RAM -> {
                            stringResource(R.string.activity_ram)
                        }

                        IslandFeature.WEATHER -> {
                            stringResource(R.string.activity_weather)
                        }

                        IslandFeature.NETWORK_SPEED -> {
                            stringResource(R.string.activity_network)
                        }
                    }

                val featureIcon =
                    when (currentKey) {
                        IslandFeature.CALL -> Icons.Default.Call
                        IslandFeature.MEDIA -> Icons.Default.MusicNote
                        IslandFeature.NOTIFICATION -> Icons.Default.Notifications
                        IslandFeature.PROGRESS -> Icons.Default.Animation
                        IslandFeature.RECORDING -> Icons.Default.Videocam
                        IslandFeature.FLASHLIGHT -> Icons.Default.FlashlightOn
                        IslandFeature.PERSISTENT_CHARGING -> Icons.Default.Bolt
                        IslandFeature.ALARM -> Icons.Default.Alarm
                        IslandFeature.TIMER -> Icons.Default.Timer
                        IslandFeature.FPS -> Icons.Default.Speed
                        IslandFeature.RAM -> Icons.Default.Memory
                        IslandFeature.WEATHER -> Icons.Default.WbSunny
                        IslandFeature.NETWORK_SPEED -> Icons.Default.Wifi
                    }

                val cardModifier =
                    Modifier
                        .fillMaxWidth()
                        .zIndex(zIdx)
                        .onGloballyPositioned { coords ->
                            if (!isBeingDragged && coords.size.height > 0) {
                                itemHeightPx = coords.size.height.toFloat() + cardGapPx
                            }
                        }.graphicsLayer {
                            if (isBeingDragged) {
                                translationY = dragOffset
                                scaleX = 1.02f
                                scaleY = 1.02f
                                shadowElevation = 14.dp.toPx()
                            }
                        }

                SettingsCardItem(
                    position = if (isBeingDragged) GroupPosition.SINGLE else itemPosition,
                    modifier = cardModifier,
                    isActive = isFeatureChecked,
                ) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(featureTitle, fontWeight = FontWeight.SemiBold) },
                        leadingContent = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Box(
                                    modifier =
                                        Modifier
                                            .size(36.dp)
                                            .pointerInput(currentKey) {
                                                detectVerticalDragGestures(
                                                    onDragStart = {
                                                        onDraggingChanged(true)
                                                        draggingKey = currentKey
                                                        dragOffset = 0f
                                                        view.performHapticFeedback(
                                                            HapticFeedbackConstants.CLOCK_TICK,
                                                        )
                                                    },
                                                    onDragEnd = {
                                                        if (draggingKey == currentKey) {
                                                            val updatedList = reorderableKeys.toList()
                                                            onUpdateSettings {
                                                                it.copy(
                                                                    featurePriorities = updatedList,
                                                                )
                                                            }
                                                            view.performHapticFeedback(
                                                                HapticFeedbackConstants.CONFIRM,
                                                            )
                                                        }
                                                        draggingKey = null
                                                        onDraggingChanged(false)
                                                        dragOffset = 0f
                                                    },
                                                    onDragCancel = {
                                                        draggingKey = null
                                                        onDraggingChanged(false)
                                                        dragOffset = 0f
                                                    },
                                                    onVerticalDrag = { change, dragAmount ->
                                                        change.consume()
                                                        if (draggingKey !=
                                                            currentKey
                                                        ) {
                                                            return@detectVerticalDragGestures
                                                        }
                                                        dragOffset += dragAmount
                                                        val currentIndex = reorderableKeys.indexOf(currentKey)
                                                        if (currentIndex ==
                                                            -1
                                                        ) {
                                                            return@detectVerticalDragGestures
                                                        }
                                                        val step =
                                                            if (itemHeightPx >
                                                                0f
                                                            ) {
                                                                itemHeightPx
                                                            } else {
                                                                effectiveCardHeight
                                                            }
                                                        val threshold = step * 0.5f
                                                        if (dragOffset > threshold &&
                                                            currentIndex < reorderableKeys.lastIndex
                                                        ) {
                                                            val item = reorderableKeys.removeAt(currentIndex)
                                                            reorderableKeys.add(currentIndex + 1, item)
                                                            dragOffset -= step
                                                            view.performHapticFeedback(
                                                                HapticFeedbackConstants.CLOCK_TICK,
                                                            )
                                                        } else if (dragOffset < -threshold &&
                                                            currentIndex > 0
                                                        ) {
                                                            val item = reorderableKeys.removeAt(currentIndex)
                                                            reorderableKeys.add(currentIndex - 1, item)
                                                            dragOffset += step
                                                            view.performHapticFeedback(
                                                                HapticFeedbackConstants.CLOCK_TICK,
                                                            )
                                                        }
                                                    },
                                                )
                                            },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Menu,
                                        contentDescription = stringResource(R.string.cd_drag_reorder),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Icon(
                                    imageVector = featureIcon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        trailingContent = {
                            CleanSwitch(
                                checked = isFeatureChecked,
                                onCheckedChange = { checked ->
                                    onUpdateSettings { current ->
                                        currentKey.withEnabled(current, checked)
                                    }
                                },
                            )
                        },
                    )
                }
            }
        }
    }
}
