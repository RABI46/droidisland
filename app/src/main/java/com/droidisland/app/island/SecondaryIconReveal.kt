package com.droidisland.app.island

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Delay the secondary icon per activity, then reveal it with the original gentle bounce. */
@Composable
internal fun rememberSecondaryIconReveal(
    active: Boolean,
    speed: Float,
    revealDelayMs: Long,
    label: String,
): Pair<State<Float>, State<Float>> {
    var visible by remember { mutableStateOf(false) }
    // Activity changes cancel the pending reveal. Speed affects timing when a new reveal starts,
    // but changing it in flight does not restart this effect (same contract as the original icons).
    LaunchedEffect(active) {
        if (active) {
            visible = false
            delay((revealDelayMs / speed).toLong())
            visible = true
        } else {
            visible = false
        }
    }

    val shown = visible && active
    val alpha = animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(durationMillis = (150 / speed).roundToInt(), easing = FastOutSlowInEasing),
        label = "${label}Alpha",
    )
    val scale = animateFloatAsState(
        targetValue = if (shown) 1f else 0.4f,
        animationSpec = spring(dampingRatio = 0.52f, stiffness = 320f * (speed * speed)),
        label = "${label}Scale",
    )
    // Keep State rather than eagerly reading animation values in the root composition.
    return alpha to scale
}
