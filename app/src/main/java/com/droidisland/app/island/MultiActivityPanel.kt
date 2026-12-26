package com.droidisland.app.island

import android.graphics.Rect
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.droidisland.app.model.IslandPriority
import com.droidisland.app.model.IslandSettings
import com.droidisland.app.model.NotificationInfo
import com.droidisland.app.R

internal data class MultiActivityEntry(val id: String, val priority: IslandPriority, val notification: NotificationInfo? = null)

@Composable
internal fun MultiCompactPanel(
    entries: List<MultiActivityEntry>,
    anchor: Dp,
    top: Dp,
    height: Dp,
    physicalSpan: Dp,
    settings: IslandSettings,
    cutoutSide: Int,
    pinnedCount: Int,
    onBounds: (List<Rect>) -> Unit,
    onOpen: (MultiActivityEntry) -> Unit,
    onLongOpen: (MultiActivityEntry) -> Unit,
    content: @Composable (MultiActivityEntry) -> Unit
) {
    if (entries.isEmpty()) return
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val geometry = MultiActivitySlots.geometry(
            settings.widthDp.toFloat(), minOf(maxWidth, physicalSpan).value,
            height.value, anchor.value, cutoutSide, entries.size
        )
        val cap = geometry.count
        if (cap == 0) {
            LaunchedEffect(Unit) { onBounds(emptyList()) }
            return@BoxWithConstraints
        }
        val slot = geometry.slot.dp
        val gap = geometry.gap.dp
        val width = geometry.width.dp
        val center = geometry.center.dp
        val bubbleWidth = MultiActivitySlots.visualCellWidth(geometry.slot).dp
        val bubbleShape = RoundedCornerShape(
            settings.cornerRadiusDp.dp.coerceAtMost(minOf(height, bubbleWidth) / 2)
        )
        var pageOffset by remember(entries.map { it.id }.toSet(), pinnedCount) { mutableIntStateOf(0) }
        val visible = MultiActivitySlots.visibleIndices(entries.size, cap, pinnedCount, pageOffset)
            .map { entries[it] }
        val hidden = MultiActivitySlots.hiddenCount(entries.size, visible.size)
        val leftEntries = mutableListOf<MultiActivityEntry>()
        val rightEntries = mutableListOf<MultiActivityEntry>()
        visible.forEachIndexed { index, entry ->
            val canLeft = leftEntries.size < geometry.leftSlots
            val canRight = rightEntries.size < geometry.rightSlots
            if (canLeft && (!canRight || index % 2 == 0)) leftEntries.add(entry)
            else if (canRight) rightEntries.add(entry)
        }
        val overflowLabel = if (hidden > 0) stringResource(R.string.multi_activity_accessibility, visible.size, entries.size) else ""
        val visibleIds = visible.map { it.id }
        // Keep individual hit rectangles, not the transparent gaps or camera space.
        val rects = remember(visibleIds.toSet()) { mutableStateMapOf<String, Rect>() }
        LaunchedEffect(visibleIds) {
            onBounds(visibleIds.mapNotNull { rects[it] })
        }
        @Composable fun Cell(entry: MultiActivityEntry?) {
            Box(
                Modifier.width(slot).height(height),
                contentAlignment = Alignment.Center
            ) {
                if (entry != null) {
                    val label = when (entry.priority) {
                        IslandPriority.CALL -> stringResource(R.string.cd_active_call)
                        IslandPriority.TIMER -> stringResource(R.string.cd_timer)
                        IslandPriority.MEDIA -> stringResource(R.string.cd_media_art)
                        IslandPriority.CHARGING -> stringResource(R.string.cd_charging)
                        IslandPriority.WEATHER -> stringResource(R.string.cd_weather)
                        IslandPriority.ALARM -> stringResource(R.string.cd_alarm)
                        IslandPriority.PROGRESS -> stringResource(R.string.cd_live_activity)
                        else -> entry.priority.name
                    }
                    Box(
                        Modifier.width(bubbleWidth).height(height)
                            .onGloballyPositioned { coordinates ->
                                if (coordinates.isAttached) {
                                    val b = coordinates.boundsInWindow()
                                    val r = Rect(b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt())
                                    if (rects[entry.id] != r) {
                                        rects[entry.id] = r
                                        onBounds(visibleIds.mapNotNull { rects[it] })
                                    }
                                }
                            }
                            .clip(bubbleShape).islandSurface(settings, bubbleShape)
                            .semantics { contentDescription = label }
                            .combinedClickable(onClick = { onOpen(entry) }, onLongClick = { onLongOpen(entry) }),
                        contentAlignment = Alignment.Center
                    ) {
                        content(entry)

                    }
                }
            }
        }
        // Each activity is a separate surface; the camera and gutters remain transparent.
        Row(
            Modifier.offset(x = center, y = top).width(width).height(height)
                .then(if (hidden > 0) Modifier.semantics { contentDescription = overflowLabel } else Modifier)
                .then(if (settings.swapActivitiesOnSwipe) Modifier.pointerInput(entries.size, pinnedCount, cap) {
                    var drag = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { drag = 0f },
                        onHorizontalDrag = { change, amount -> drag += amount; change.consume() },
                        onDragEnd = {
                            if (kotlin.math.abs(drag) > 18.dp.toPx()) {
                                val step = (cap - pinnedCount).coerceAtLeast(1)
                                pageOffset = Math.floorMod(pageOffset + if (drag < 0f) step else -step,
                                    (entries.size - pinnedCount).coerceAtLeast(1))
                            }
                        }
                    )
                } else Modifier),
            verticalAlignment = Alignment.CenterVertically
        ) {
            leftEntries.asReversed().forEach { Cell(it) }
            Spacer(Modifier.width(gap))
            rightEntries.forEach { Cell(it) }
        }
    }
}
