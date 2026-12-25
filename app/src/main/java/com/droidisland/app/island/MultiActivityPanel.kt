package com.droidisland.app.island

import android.graphics.Rect
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.droidisland.app.model.IslandPriority
import com.droidisland.app.model.NotificationInfo
import com.droidisland.app.R

internal data class MultiActivityEntry(val id: String, val priority: IslandPriority, val notification: NotificationInfo? = null)

@Composable
internal fun MultiCompactPanel(
    entries: List<MultiActivityEntry>,
    anchor: Dp,
    top: Dp,
    height: Dp,
    cutoutSide: Int,
    pinnedCount: Int,
    onBounds: (List<Rect>) -> Unit,
    onOpen: (MultiActivityEntry) -> Unit,
    onLongOpen: (MultiActivityEntry) -> Unit,
    content: @Composable (MultiActivityEntry) -> Unit
) {
    if (entries.isEmpty()) return
    val gap = height.coerceIn(28.dp, 72.dp)
    val slot = 36.dp
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val usable = when {
            cutoutSide < 0 -> maxWidth / 2 - anchor + gap / 2
            cutoutSide > 0 -> maxWidth / 2 + anchor + gap / 2
            else -> maxWidth
        }.coerceAtLeast(0.dp)
        val cap = MultiActivitySlots.capacity(usable.value, gap.value, slot.value, if (cutoutSide == 0) anchor.value else 0f, cutoutSide)
        var pageOffset by remember(entries.map { it.id }.toSet(), pinnedCount) { mutableIntStateOf(0) }
        val visible = MultiActivitySlots.visibleIndices(entries.size, cap.coerceAtLeast(1), pinnedCount, pageOffset)
            .map { entries[it] }
        val hidden = MultiActivitySlots.hiddenCount(entries.size, visible.size)
        val sideSlots = (visible.size + 1) / 2
        val width = if (cutoutSide == 0) gap + slot * (sideSlots * 2) else gap + slot * visible.size
        val center = when {
            cutoutSide < 0 -> anchor + (width - gap) / 2
            cutoutSide > 0 -> anchor - (width - gap) / 2
            else -> anchor
        }
        var lastBounds by remember { mutableStateOf<Rect?>(null) }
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
                    Box(Modifier.fillMaxSize().semantics { contentDescription = label }
                        .combinedClickable(onClick = { onOpen(entry) }, onLongClick = { onLongOpen(entry) }),
                        contentAlignment = Alignment.Center) {
                        content(entry)
                    }
                    if (entry.id == visible.last().id && hidden > 0) {
                        Text("+$hidden", color = Color.Black, fontSize = 9.sp,
                            modifier = Modifier.align(Alignment.BottomEnd)
                                .background(Color.White, RoundedCornerShape(6.dp))
                                .clickable(onClick = { onOpen(entry) })
                                .padding(horizontal = 3.dp, vertical = 1.dp))
                    }
                }
            }
        }
        // Keep the camera gap at the calibrated anchor. A hidden slot remains blank, not clickable.
        Row(
            Modifier.offset(x = center, y = top).width(width).height(height)
                .pointerInput(entries.size, pinnedCount, cap) {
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
                }
                .onGloballyPositioned { coordinates ->
                    if (coordinates.isAttached) {
                        val b = coordinates.boundsInWindow()
                        val r = Rect(b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt())
                        if (r != lastBounds) {
                            lastBounds = r
                            onBounds(listOf(r))
                        }
                    }
                }
                .clip(RoundedCornerShape(50)).background(Color.Black),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (cutoutSide == 0) {
                for (i in sideSlots - 1 downTo 0) { Cell(visible.getOrNull(i * 2)) }
                Spacer(Modifier.width(gap))
                for (i in 0 until sideSlots) { Cell(visible.getOrNull(i * 2 + 1)) }
            } else if (cutoutSide < 0) {
                Spacer(Modifier.width(gap))
                visible.forEach { Cell(it) }
            } else {
                visible.asReversed().forEach { Cell(it) }
                Spacer(Modifier.width(gap))
            }
        }
    }
}
