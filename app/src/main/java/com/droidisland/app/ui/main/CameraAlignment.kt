package com.droidisland.app.ui.main

import android.os.Build
import android.view.ViewTreeObserver
import android.view.WindowManager
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import com.droidisland.app.island.islandSurface
import com.droidisland.app.model.CutoutMode
import com.droidisland.app.model.IslandSettings
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

internal data class CameraPlacement(
    val mode: CutoutMode,
    val offsetX: Int,
    val top: Int,
) {
    fun centerX(width: Float): Float = anchor(width, mode) + offsetX

    fun leftX(
        width: Float,
        pillWidth: Int,
        pillHeight: Int,
    ): Float =
        centerX(width) +
            when (mode) {
                CutoutMode.LEFT -> -pillHeight / 2f
                CutoutMode.RIGHT -> pillHeight / 2f - pillWidth
                else -> -pillWidth / 2f
            }

    fun nudge(
        dx: Int,
        dy: Int,
        width: Float,
        screenHeight: Float,
        pillWidth: Int,
        pillHeight: Int,
    ): CameraPlacement? = fit(centerX(width) + dx, top + pillHeight / 2f + dy, width, screenHeight, pillWidth, pillHeight, mode)

    companion object {
        private fun anchor(
            width: Float,
            mode: CutoutMode,
        ) = when (mode) {
            CutoutMode.LEFT -> 28f
            CutoutMode.RIGHT -> width - 28f
            else -> width / 2f
        }

        // A camera point may be outside the range representable by the existing sliders.
        // Keep the entire pill visible, rather than allowing an offset that conceals it.
        fun fit(
            x: Float,
            y: Float,
            width: Float,
            screenHeight: Float,
            pillWidth: Int,
            pillHeight: Int,
            preferredMode: CutoutMode? = null,
        ): CameraPlacement? {
            if (!x.isFinite() || !y.isFinite() || !width.isFinite() || !screenHeight.isFinite() ||
                width < pillWidth || screenHeight < pillHeight || pillWidth <= 0 || pillHeight <= 0
            ) {
                return null
            }
            val top = (y - pillHeight / 2f).roundToInt().coerceIn(0, minOf(60, floor(screenHeight - pillHeight).toInt()))
            val candidates =
                listOf(CutoutMode.CENTER, CutoutMode.LEFT, CutoutMode.RIGHT).mapNotNull { mode ->
                    val base = CameraPlacement(mode, 0, top)
                    val left = base.leftX(width, pillWidth, pillHeight)
                    val min = maxOf(-50, ceil(-left).toInt())
                    val max = minOf(50, floor(width - pillWidth - left).toInt())
                    if (min > max) null else base.copy(offsetX = (x - base.centerX(width)).roundToInt().coerceIn(min, max))
                }
            return candidates.firstOrNull { it.mode == preferredMode }
                ?: candidates.minWithOrNull(
                    compareBy<CameraPlacement> { abs(it.centerX(width) - x) }
                        .thenBy { abs(it.offsetX) },
                )
        }

        fun fromCenter(
            x: Float,
            y: Float,
            width: Float,
            height: Int,
        ): CameraPlacement {
            val mode =
                listOf(CutoutMode.CENTER, CutoutMode.LEFT, CutoutMode.RIGHT)
                    .minBy { abs(x - anchor(width, it)) }
            return CameraPlacement(
                mode,
                (x - anchor(width, mode)).roundToInt().coerceIn(-50, 50),
                (y - height / 2f).roundToInt().coerceIn(0, 60),
            )
        }
    }
}

@Composable
internal fun CameraAlignment(
    settings: IslandSettings,
    onApply: (CameraPlacement) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.camera_align))
    }
    if (!open) return
    Dialog(
        onDismissRequest = { open = false },
        properties =
            DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
    ) {
        val view = LocalView.current
        val window = (view.parent as? DialogWindowProvider)?.window
        val density = LocalDensity.current.density
        var cutout by remember { mutableStateOf<android.graphics.Rect?>(null) }
        DisposableEffect(view, window, density) {
            window?.let {
                it.attributes =
                    it.attributes.apply {
                        layoutInDisplayCutoutMode =
                            if (Build.VERSION.SDK_INT >= 30) {
                                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                            } else {
                                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                            }
                    }
            }
            val observe =
                ViewTreeObserver.OnGlobalLayoutListener {
                    val rect = view.rootWindowInsets?.displayCutout?.boundingRectTop
                    cutout = rect?.takeUnless { it.isEmpty }?.let { android.graphics.Rect(it) }
                }
            view.viewTreeObserver.addOnGlobalLayoutListener(observe)
            observe.onGlobalLayout()
            view.requestApplyInsets()
            onDispose { if (view.viewTreeObserver.isAlive) view.viewTreeObserver.removeOnGlobalLayoutListener(observe) }
        }
        Surface(modifier = Modifier.fillMaxSize()) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val width = maxWidth.value
                val initialMode =
                    when (settings.cutoutMode) {
                        CutoutMode.TEARDROP -> CutoutMode.CENTER
                        else -> settings.cutoutMode
                    }
                val screenHeight = maxHeight.value
                val initial = CameraPlacement(initialMode, settings.horizontalOffsetDp, settings.topOffsetDp)
                // Never reset the user's draft when Android reports new insets.
                var x by remember(width) { mutableFloatStateOf(initial.centerX(width)) }
                var y by remember(width) { mutableFloatStateOf(initial.top + settings.heightDp / 2f) }
                var preferredMode by remember(width) { mutableStateOf<CutoutMode?>(initialMode) }
                val placement = CameraPlacement.fit(x, y, width, screenHeight, settings.widthDp, settings.heightDp, preferredMode)

                fun setDraft(p: CameraPlacement) {
                    x = p.centerX(width)
                    y = p.top + settings.heightDp / 2f
                    preferredMode = p.mode
                }
                val detected =
                    cutout?.takeIf {
                        width <= screenHeight && it.left >= 0 && it.right / density <= width &&
                            it.top >= 0 && it.bottom / density <= minOf(screenHeight, 100f)
                    }
                val detectedPlacement =
                    detected?.let {
                        CameraPlacement.fit(
                            it.exactCenterX() / density,
                            it.exactCenterY() / density,
                            width,
                            screenHeight,
                            settings.widthDp,
                            settings.heightDp,
                        )
                    }
                val detectedFits =
                    detectedPlacement != null && detected != null &&
                        abs(detectedPlacement.centerX(width) - detected.exactCenterX() / density) <= 1f &&
                        abs(detectedPlacement.top + settings.heightDp / 2f - detected.exactCenterY() / density) <= 1f
                val previewHeight = minOf(128f, screenHeight)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(previewHeight.dp)
                        .pointerInput(width, screenHeight, density, settings.widthDp, settings.heightDp) {
                            detectDragGestures { change, distance ->
                                change.consume()
                                val current =
                                    CameraPlacement.fit(
                                        x,
                                        y,
                                        width,
                                        screenHeight,
                                        settings.widthDp,
                                        settings.heightDp,
                                        preferredMode,
                                    )
                                preferredMode = null
                                x = ((current?.centerX(width) ?: x) + distance.x / density).coerceIn(0f, width)
                                y =
                                    ((current?.top?.plus(settings.heightDp / 2f) ?: y) + distance.y / density)
                                        .coerceIn(settings.heightDp / 2f, 60f + settings.heightDp / 2f)
                            }
                        },
                ) {
                    placement?.let { p ->
                        Box(
                            Modifier
                                .absoluteOffset(p.leftX(width, settings.widthDp, settings.heightDp).dp, p.top.dp)
                                .size(settings.widthDp.dp, settings.heightDp.dp)
                                .islandSurface(settings, RoundedCornerShape(settings.cornerRadiusDp.dp)),
                        )
                        Box(
                            Modifier
                                .absoluteOffset((p.centerX(width) - 6).dp, (p.top + settings.heightDp / 2f - 6).dp)
                                .size(12.dp)
                                .border(1.dp, Color.White, CircleShape),
                        )
                    }
                    detected?.let {
                        Box(
                            Modifier
                                .absoluteOffset((it.left / density).dp, (it.top / density).dp)
                                .size((it.width() / density).dp, (it.height() / density).dp)
                                .border(2.dp, MaterialTheme.colorScheme.tertiary, RoundedCornerShape(4.dp)),
                        )
                    }
                }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = previewHeight.dp)
                        .safeDrawingPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(stringResource(R.string.camera_align), style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(if (detected == null) R.string.camera_manual else R.string.camera_detected))
                    if (detectedPlacement != null) {
                        OutlinedButton(onClick = { setDraft(detectedPlacement) }, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.camera_use_detected))
                        }
                        if (!detectedFits) {
                            Text(
                                stringResource(R.string.camera_detected_limited),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    if (placement == null) {
                        Text(
                            stringResource(R.string.camera_screen_too_small),
                            color = MaterialTheme.colorScheme.error,
                        )
                    } else {
                        Text(stringResource(R.string.camera_coordinates, placement.offsetX, placement.top))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    placement
                                        .nudge(
                                            -1,
                                            0,
                                            width,
                                            screenHeight,
                                            settings.widthDp,
                                            settings.heightDp,
                                        )?.let(::setDraft)
                                },
                                modifier = Modifier.weight(1f),
                            ) { Text(stringResource(R.string.camera_nudge_left)) }
                            OutlinedButton(
                                onClick = {
                                    placement
                                        .nudge(
                                            1,
                                            0,
                                            width,
                                            screenHeight,
                                            settings.widthDp,
                                            settings.heightDp,
                                        )?.let(::setDraft)
                                },
                                modifier = Modifier.weight(1f),
                            ) { Text(stringResource(R.string.camera_nudge_right)) }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    placement
                                        .nudge(
                                            0,
                                            -1,
                                            width,
                                            screenHeight,
                                            settings.widthDp,
                                            settings.heightDp,
                                        )?.let(::setDraft)
                                },
                                modifier = Modifier.weight(1f),
                            ) { Text(stringResource(R.string.camera_nudge_up)) }
                            OutlinedButton(
                                onClick = {
                                    placement
                                        .nudge(
                                            0,
                                            1,
                                            width,
                                            screenHeight,
                                            settings.widthDp,
                                            settings.heightDp,
                                        )?.let(::setDraft)
                                },
                                modifier = Modifier.weight(1f),
                            ) { Text(stringResource(R.string.camera_nudge_down)) }
                        }
                    }
                    TextButton(onClick = {
                        CameraPlacement
                            .fit(
                                width / 2f,
                                12 + settings.heightDp / 2f,
                                width,
                                screenHeight,
                                settings.widthDp,
                                settings.heightDp,
                                CutoutMode.CENTER,
                            )?.let(::setDraft)
                    }) { Text(stringResource(R.string.camera_reset)) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { open = false }) { Text(stringResource(android.R.string.cancel)) }
                        Button(enabled = placement != null, onClick = {
                            placement?.let {
                                onApply(it)
                                open = false
                            }
                        }) {
                            Text(stringResource(R.string.camera_apply))
                        }
                    }
                }
            }
        }
    }
}
