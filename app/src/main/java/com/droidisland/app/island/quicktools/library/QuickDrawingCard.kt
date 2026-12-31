package com.droidisland.app.island.quicktools.library

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.droidisland.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import android.graphics.Canvas as AndroidCanvas

private fun drawMark(
    canvas: AndroidCanvas,
    mark: DrawingMark,
    width: Float,
    height: Float,
) {
    val first = mark.points.firstOrNull() ?: return
    val last = mark.points.last()
    val scale = minOf(width, height)
    val paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (mark.tool == DrawingTool.ERASER) android.graphics.Color.WHITE else mark.color
            alpha =
                when (mark.tool) {
                    DrawingTool.HIGHLIGHTER -> 70
                    DrawingTool.PENCIL -> 175
                    else -> 255
                }
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            style = Paint.Style.STROKE
            strokeWidth = scale * mark.widthScale.coerceIn(.5f, 2f) *
                when (mark.tool) {
                    DrawingTool.PENCIL -> .005f
                    DrawingTool.HIGHLIGHTER -> .06f
                    DrawingTool.ERASER -> .05f
                    else -> .013f
                }
        }

    val x1 = first.x * width
    val y1 = first.y * height
    val x2 = last.x * width
    val y2 = last.y * height
    val box = RectF(minOf(x1, x2), minOf(y1, y2), maxOf(x1, x2), maxOf(y1, y2))
    if (mark.points.size == 1 || (mark.tool.shape && x1 == x2 && y1 == y2)) {
        paint.style = Paint.Style.FILL
        canvas.drawCircle(x1, y1, paint.strokeWidth / 2f, paint)
        return
    }
    when (mark.tool) {
        DrawingTool.LINE -> {
            canvas.drawLine(x1, y1, x2, y2, paint)
        }

        DrawingTool.RECTANGLE -> {
            canvas.drawRect(box, paint)
        }

        DrawingTool.ELLIPSE -> {
            canvas.drawOval(box, paint)
        }

        else -> {
            val path =
                Path().apply {
                    moveTo(x1, y1)
                    mark.points.drop(1).forEach { lineTo(it.x * width, it.y * height) }
                }
            canvas.drawPath(path, paint)
        }
    }
}

private fun renderDrawing(marks: List<DrawingMark>): ByteArray {
    val bitmap = Bitmap.createBitmap(1200, 900, Bitmap.Config.ARGB_8888)
    try {
        bitmap.eraseColor(android.graphics.Color.WHITE)
        val canvas = AndroidCanvas(bitmap)
        marks.forEach { drawMark(canvas, it, bitmap.width.toFloat(), bitmap.height.toFloat()) }
        return ByteArrayOutputStream().use { output ->
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
            output.toByteArray()
        }
    } finally {
        bitmap.recycle()
    }
}

private val drawingColors =
    listOf(
        0xff172236.toInt() to R.string.local_drawing_color_ink,
        0xff007e91.toInt() to R.string.local_drawing_color_teal,
        0xff2866c8.toInt() to R.string.local_drawing_color_blue,
        0xffc63543.toInt() to R.string.local_drawing_color_red,
        0xffdbac1e.toInt() to R.string.local_drawing_color_yellow,
    )

private fun DrawingTool.label(): Int =
    when (this) {
        DrawingTool.PEN -> R.string.local_drawing_pen
        DrawingTool.PENCIL -> R.string.local_drawing_pencil
        DrawingTool.HIGHLIGHTER -> R.string.local_drawing_highlight
        DrawingTool.ERASER -> R.string.local_drawing_eraser
        DrawingTool.LINE -> R.string.local_drawing_line
        DrawingTool.RECTANGLE -> R.string.local_drawing_rectangle
        DrawingTool.ELLIPSE -> R.string.local_drawing_ellipse
    }

@Composable
internal fun QuickDrawingCard() {
    val context = LocalContext.current
    val localizedResources = androidx.compose.ui.platform.LocalResources.current
    val scope = rememberCoroutineScope()
    val marks = remember { mutableStateListOf<DrawingMark>() }
    var active by remember { mutableStateOf<DrawingMark?>(null) }
    var toolName by rememberSaveable { mutableStateOf(DrawingTool.PEN.name) }
    val tool = DrawingTool.entries.firstOrNull { it.name == toolName } ?: DrawingTool.PEN
    var color by rememberSaveable { mutableIntStateOf(drawingColors[0].first) }
    var widthScale by rememberSaveable { mutableFloatStateOf(1f) }
    var label by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<Int?>(null) }
    val canvasDescription = stringResource(R.string.local_drawing_canvas)

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.local_drawing_help), style = MaterialTheme.typography.bodyMedium)
        DrawingTool.entries.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { candidate ->
                    FilterChip(
                        selected = tool == candidate,
                        enabled = !busy,
                        onClick = { toolName = candidate.name },
                        label = { Text(stringResource(candidate.label())) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            drawingColors.forEach { (argb, labelId) ->
                val colorLabel = stringResource(labelId)
                Surface(
                    modifier =
                        Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(enabled = !busy, role = Role.RadioButton) { color = argb }
                            .semantics {
                                contentDescription = colorLabel
                                selected = color == argb
                            },
                    shape = CircleShape,
                    color = Color(argb),
                    border = if (argb == color) BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface) else null,
                ) { }
            }
        }
        Text(stringResource(R.string.local_drawing_width), style = MaterialTheme.typography.labelLarge)
        Slider(value = widthScale, onValueChange = { widthScale = it }, valueRange = .5f..2f, enabled = !busy)
        Canvas(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                    .semantics { contentDescription = canvasDescription }
                    .pointerInput(tool, color, widthScale, busy) {
                        if (busy) return@pointerInput
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (marks.size >= DrawingPolicy.MAX_STROKES) {
                                down.consume()
                                return@awaitEachGesture
                            }
                            var points =
                                listOf(DrawingPolicy.point(down.position.x, down.position.y, size.width.toFloat(), size.height.toFloat()))
                            active = DrawingMark(tool, color, widthScale, points)
                            down.consume()
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    val position =
                                        DrawingPolicy.point(
                                            change.position.x,
                                            change.position.y,
                                            size.width.toFloat(),
                                            size.height.toFloat(),
                                        )
                                    if (position != points.last()) points = DrawingPolicy.append(tool, points, position)
                                    active = DrawingMark(tool, color, widthScale, points)
                                    change.consume()
                                    if (!change.pressed) {
                                        marks.add(DrawingMark(tool, color, widthScale, points))
                                        feedback = null
                                        break
                                    }
                                }
                            } finally {
                                active = null
                            }
                        }
                    },
        ) {
            drawIntoCanvas { composeCanvas ->
                val native = composeCanvas.nativeCanvas
                val checkpoint = native.save()
                native.clipRect(0f, 0f, size.width, size.height)
                val white = Paint().apply { color = android.graphics.Color.WHITE }
                native.drawRect(0f, 0f, size.width, size.height, white)
                marks.forEach { drawMark(native, it, size.width, size.height) }
                active?.let { drawMark(native, it, size.width, size.height) }
                native.restoreToCount(checkpoint)
            }
        }
        if (marks.size >= DrawingPolicy.MAX_STROKES) Text(stringResource(R.string.local_drawing_limit))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = {
                if (marks.isNotEmpty()) marks.removeAt(marks.lastIndex)
            }, enabled = !busy && marks.isNotEmpty(), modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.local_drawing_undo))
            }
            OutlinedButton(onClick = { confirmClear = true }, enabled = !busy && marks.isNotEmpty(), modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.local_drawing_clear))
            }
        }
        OutlinedTextField(
            label,
            { if (it.length <= 100) label = it },
            label = { Text(stringResource(R.string.local_library_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy,
        )
        Button(
            enabled = marks.isNotEmpty() && !busy,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                if (busy) return@Button
                val snapshot = marks.toList()
                val name = label.ifBlank { localizedResources.getString(R.string.local_library_drawing) }
                busy = true
                feedback = null
                scope.launch {
                    val result =
                        withContext(Dispatchers.IO) {
                            runCatching {
                                val png = renderDrawing(snapshot)
                                LocalToolLibrary.save(context, LocalToolKind.DRAWING, name, png, "png").getOrThrow()
                            }
                        }
                    busy = false
                    feedback = if (result.isSuccess) R.string.local_drawing_saved else R.string.local_library_file_error
                }
            },
        ) { Text(stringResource(R.string.local_drawing_save)) }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        feedback?.let { Text(stringResource(it), style = MaterialTheme.typography.bodySmall) }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.local_drawing_confirm_clear)) },
            confirmButton = {
                TextButton(onClick = {
                    marks.clear()
                    active = null
                    feedback = null
                    confirmClear = false
                }) {
                    Text(stringResource(R.string.local_library_confirm))
                }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.local_library_cancel)) } },
        )
    }
}
