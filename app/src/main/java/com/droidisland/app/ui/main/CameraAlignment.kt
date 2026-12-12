package com.droidisland.app.ui.main

import android.os.Build
import android.view.ViewTreeObserver
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.droidisland.app.R
import com.droidisland.app.model.IslandSettings
import kotlin.math.abs
import kotlin.math.roundToInt

internal data class CameraPlacement(val mode: CutoutModeOption, val offsetX: Int, val top: Int) {
    fun centerX(width: Float): Float = anchor(width, mode) + offsetX

    companion object {
        private fun anchor(width: Float, mode: CutoutModeOption) = when (mode) {
            CutoutModeOption.LEFT -> 28f
            CutoutModeOption.RIGHT -> width - 28f
            else -> width / 2f
        }

        fun fromCenter(x: Float, y: Float, width: Float, height: Int): CameraPlacement {
            val mode = listOf(CutoutModeOption.CENTER, CutoutModeOption.LEFT, CutoutModeOption.RIGHT)
                .minBy { abs(x - anchor(width, it)) }
            return CameraPlacement(mode, (x - anchor(width, mode)).roundToInt().coerceIn(-50, 50),
                (y - height / 2f).roundToInt().coerceIn(0, 60))
        }
    }
}

@Composable
internal fun CameraAlignment(settings: IslandSettings, onApply: (CameraPlacement) -> Unit) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.camera_align))
    }
    if (!open) return
    Dialog(onDismissRequest = { open = false }, properties = DialogProperties(
        usePlatformDefaultWidth = false, decorFitsSystemWindows = false
    )) {
        val view = LocalView.current
        val window = (view.parent as? DialogWindowProvider)?.window
        val density = LocalDensity.current.density
        var center by remember { mutableStateOf<Pair<Float, Float>?>(null) }
        DisposableEffect(view, window, density) {
            window?.let {
                it.attributes = it.attributes.apply {
                    layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= 30)
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    else WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
            val observe = ViewTreeObserver.OnGlobalLayoutListener {
                val rect = view.rootWindowInsets?.displayCutout?.boundingRectTop
                center = rect?.takeUnless { it.isEmpty }?.let { it.exactCenterX() / density to it.exactCenterY() / density }
            }
            view.viewTreeObserver.addOnGlobalLayoutListener(observe)
            observe.onGlobalLayout()
            view.requestApplyInsets()
            onDispose { if (view.viewTreeObserver.isAlive) view.viewTreeObserver.removeOnGlobalLayoutListener(observe) }
        }
        Surface(modifier = Modifier.fillMaxSize()) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val width = maxWidth.value
                val initialMode = when {
                    settings.isLeftCutout -> CutoutModeOption.LEFT
                    settings.isRightCutout -> CutoutModeOption.RIGHT
                    else -> CutoutModeOption.CENTER
                }
                val initial = CameraPlacement(initialMode, settings.horizontalOffsetDp, settings.topOffsetDp)
                var x by remember(width, center) { mutableFloatStateOf(center?.first ?: initial.centerX(width)) }
                var y by remember(width, center) { mutableFloatStateOf(center?.second ?: initial.top + settings.heightDp / 2f) }
                val placement = CameraPlacement.fromCenter(x, y, width, settings.heightDp)
                Box(Modifier.fillMaxWidth().height(170.dp).pointerInput(width, density) {
                    detectDragGestures { change, distance ->
                        change.consume()
                        x = (x + distance.x / density).coerceIn(0f, width)
                        y = (y + distance.y / density).coerceIn(settings.heightDp / 2f, 60f + settings.heightDp / 2f)
                    }
                }) {
                    val left = when (placement.mode) {
                        CutoutModeOption.LEFT -> placement.centerX(width) - settings.heightDp / 2f
                        CutoutModeOption.RIGHT -> placement.centerX(width) + settings.heightDp / 2f - settings.widthDp
                        else -> placement.centerX(width) - settings.widthDp / 2f
                    }
                    Box(Modifier.absoluteOffset(left.dp, placement.top.dp).size(settings.widthDp.dp, settings.heightDp.dp)
                        .background(Color.Black, CircleShape))
                    Box(Modifier.absoluteOffset((placement.centerX(width) - 6).dp, (placement.top + settings.heightDp / 2f - 6).dp)
                        .size(12.dp).border(1.dp, Color.White, CircleShape))
                }
                Column(Modifier.align(Alignment.Center).safeDrawingPadding().padding(24.dp)) {
                    Text(stringResource(R.string.camera_align), style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(if (center == null) R.string.camera_manual else R.string.camera_detected),
                        modifier = Modifier.padding(vertical = 12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { open = false }) { Text(stringResource(android.R.string.cancel)) }
                        Button(onClick = { onApply(placement); open = false }) { Text(stringResource(R.string.camera_apply)) }
                    }
                }
            }
        }
    }
}
