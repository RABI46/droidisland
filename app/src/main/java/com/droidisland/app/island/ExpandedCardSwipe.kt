package com.droidisland.app.island

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import com.droidisland.app.model.IslandPriority

/** Shared drag mechanics; card placement and per-card offsets remain owned by IslandView. */
@Composable
internal fun Modifier.expandedCardSwipe(
    priority: IslandPriority,
    primary: Boolean,
    activeCount: Int,
    readOffset: () -> Float,
    writeOffset: (Float) -> Unit,
    onHaptic: () -> Unit,
): Modifier {
    val latestReadOffset by rememberUpdatedState(readOffset)
    val latestWriteOffset by rememberUpdatedState(writeOffset)
    val latestHaptic by rememberUpdatedState(onHaptic)
    val latestActiveCount by rememberUpdatedState(activeCount)
    return pointerInput(priority, primary) {
        detectHorizontalDragGestures(
            onDragEnd = {
                expandedSwipeAction(priority, latestReadOffset())?.let { action ->
                    latestHaptic()
                    val dismissed =
                        when (action) {
                            ExpandedSwipeAction.MEDIA -> {
                                IslandStateManager.dismissMedia()
                                true
                            }

                            ExpandedSwipeAction.NOTIFICATION -> IslandStateManager.dismissCurrentNotification()
                            ExpandedSwipeAction.PROGRESS -> IslandStateManager.dismissProgress()
                        }
                    if (shouldCollapseAfterSwipe(action, primary, latestActiveCount, dismissed)) {
                        IslandStateManager.collapse()
                    }
                }
                latestWriteOffset(0f)
            },
            onDragCancel = { latestWriteOffset(0f) },
            onHorizontalDrag = { _, amount ->
                latestWriteOffset(latestReadOffset() + expandedSwipeDelta(priority, amount))
            },
        )
    }
}
