package com.droidisland.app.island

import android.graphics.Rect
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.droidisland.app.R
import com.droidisland.app.island.quicktools.QuickTool
import com.droidisland.app.island.quicktools.quickToolActivityLabel
import com.droidisland.app.island.quicktools.rememberQuickToolActivityStatus
import com.droidisland.app.model.IslandPriority
import com.droidisland.app.model.IslandSettings
import com.droidisland.app.model.NotificationInfo

internal data class MultiActivityEntry(
    val id: String,
    val priority: IslandPriority,
    val notification: NotificationInfo? = null,
)

@Composable
internal fun MultiCompactPanel(
    entries: List<MultiActivityEntry>,
    anchor: Dp,
    top: Dp,
    height: Dp,
    physicalSpan: Dp,
    settings: IslandSettings,
    cutoutSide: MultiActivitySlots.CameraSide,
    pinnedCount: Int,
    onBounds: (List<Rect>) -> Unit,
    onOpen: (MultiActivityEntry) -> Unit,
    onLongOpen: (MultiActivityEntry) -> Unit,
    content: @Composable (MultiActivityEntry) -> Unit,
) {
    if (entries.isEmpty()) return
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val geometry =
            MultiActivitySlots.geometry(
                settings.widthDp.toFloat(),
                minOf(maxWidth, physicalSpan).value,
                height.value,
                anchor.value,
                cutoutSide,
                entries.size,
            )
        val cap = geometry.visibleSlotCount
        if (cap == 0) {
            LaunchedEffect(Unit) { onBounds(emptyList()) }
            return@BoxWithConstraints
        }
        val slot = geometry.slotDp.dp
        val gap = geometry.gapDp.dp
        val width = geometry.widthDp.dp
        val center = geometry.centerDp.dp
        val bubbleWidth = MultiActivitySlots.visualCellWidth(geometry.slotDp).dp
        val bubbleShape =
            RoundedCornerShape(
                settings.cornerRadiusDp.dp.coerceAtMost(minOf(height, bubbleWidth) / 2),
            )
        var pageOffset by remember(entries.map { it.id }, pinnedCount, cap) { mutableIntStateOf(0) }
        val visible =
            MultiActivitySlots
                .visibleIndices(entries.size, cap, pinnedCount, pageOffset)
                .map { entries[it] }
        val hidden = MultiActivitySlots.hiddenCount(entries.size, visible.size)
        val leftEntries = mutableListOf<MultiActivityEntry>()
        val rightEntries = mutableListOf<MultiActivityEntry>()
        visible.forEachIndexed { index, entry ->
            val canLeft = leftEntries.size < geometry.leftSlots
            val canRight = rightEntries.size < geometry.rightSlots
            if (canLeft && (!canRight || index % 2 == 0)) {
                leftEntries.add(entry)
            } else if (canRight) {
                rightEntries.add(entry)
            }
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
                contentAlignment = Alignment.Center,
            ) {
                if (entry != null) {
                    val label =
                        when (entry.priority) {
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
                        Modifier
                            .width(bubbleWidth)
                            .height(height)
                            .onGloballyPositioned { coordinates ->
                                if (coordinates.isAttached) {
                                    val b = coordinates.boundsInWindow()
                                    val r = Rect(b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt())
                                    if (rects[entry.id] != r) {
                                        rects[entry.id] = r
                                        onBounds(visibleIds.mapNotNull { rects[it] })
                                    }
                                }
                            }.clip(bubbleShape)
                            .islandSurface(settings, bubbleShape)
                            .semantics { contentDescription = label }
                            .combinedClickable(onClick = { onOpen(entry) }, onLongClick = { onLongOpen(entry) }),
                        contentAlignment = Alignment.Center,
                    ) {
                        content(entry)
                    }
                }
            }
        }
        // Each activity is a separate surface; the camera and gutters remain transparent.
        Row(
            Modifier
                .offset(x = center, y = top)
                .width(width)
                .height(height)
                .then(if (hidden > 0) Modifier.semantics { contentDescription = overflowLabel } else Modifier)
                .then(
                    if (hidden > 0) {
                        Modifier.pointerInput(entries.size, pinnedCount, cap) {
                            var drag = 0f
                            detectHorizontalDragGestures(
                                onDragStart = { drag = 0f },
                                onHorizontalDrag = { change, amount ->
                                    drag += amount
                                    change.consume()
                                },
                                onDragEnd = {
                                    if (kotlin.math.abs(drag) > 18.dp.toPx()) {
                                        pageOffset = MultiActivitySlots.pageOffset(
                                            entries.size, cap, pinnedCount, pageOffset,
                                            if (drag < 0f) 1 else -1,
                                        )
                                    }
                                },
                            )
                        }
                    } else {
                        Modifier
                    },
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leftEntries.asReversed().forEach { Cell(it) }
            Spacer(Modifier.width(gap))
            rightEntries.forEach { Cell(it) }
        }
    }
}

/** The expanded multi-activity list owns its scroll/header/row presentation, not activity selection. */
@Composable
internal fun MultiExpandedPanel(
    entries: List<MultiActivityEntry>,
    selectedId: String?,
    onSelectionHandled: () -> Unit,
    settings: IslandSettings,
    modifier: Modifier,
    heightForPriority: (IslandPriority) -> Dp,
    activityForEntry: (MultiActivityEntry) -> ExpandedActivity,
    showQuickTools: Boolean,
    onCollapse: () -> Unit,
    onOpenQuickTools: () -> Unit,
) {
    val scrollState = rememberLazyListState()
    LaunchedEffect(selectedId, entries.map { it.id }) {
        selectedId?.let { id ->
            val index = entries.indexOfFirst { it.id == id }
            if (index >= 0) scrollState.scrollToItem(index + 1)
            onSelectionHandled()
        }
    }
    val activeTools = rememberOverlayQuickToolLabels()
    LazyColumn(
        state = scrollState,
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp),
    ) {
        item(key = "header") {
            Text(
                stringResource(R.string.multi_activity_count, entries.size),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .islandSurface(settings, RoundedCornerShape(16.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
            )
        }
        items(entries, key = { it.id }) { entry ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(heightForPriority(entry.priority))
                    .clip(RoundedCornerShape(28.dp))
                    .islandSurface(settings, RoundedCornerShape(28.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                ExpandedCardContent(
                    activity = activityForEntry(entry),
                    scale = settings.expandedScale,
                    designLanguage = settings.designLanguage,
                    onCollapse = onCollapse,
                )
            }
        }
        if (showQuickTools) {
            item(key = "quick-tools") {
                OverlayQuickToolsButton(activeTools, onOpen = onOpenQuickTools)
            }
        }
    }
}

/** Observe only non-sensitive quick tool activity labels, never their underlying content. */
@Composable
internal fun rememberOverlayQuickToolLabels(): List<Pair<QuickTool, String>> {
    val quickToolStatus = rememberQuickToolActivityStatus()
    return QuickTool.entries.mapNotNull { tool ->
        quickToolActivityLabel(tool, quickToolStatus)?.let { tool to it }
    }
}

@Composable
internal fun OverlayQuickToolsButton(
    activeTools: List<Pair<QuickTool, String>>,
    onOpen: () -> Unit,
) {
    BouncyFilledTonalButton(onClick = onOpen) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.quick_tools_title))
            activeTools.forEach { (tool, label) ->
                Text(
                    stringResource(R.string.quick_tools_activity_line, stringResource(tool.title), label),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}
