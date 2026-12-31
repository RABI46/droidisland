package com.droidisland.app.island.quicktools.library

internal data class DrawingPoint(
    val x: Float,
    val y: Float,
)

internal enum class DrawingTool {
    PEN,
    PENCIL,
    HIGHLIGHTER,
    ERASER,
    LINE,
    RECTANGLE,
    ELLIPSE,
    ;

    val shape: Boolean get() = this == LINE || this == RECTANGLE || this == ELLIPSE
}

internal data class DrawingMark(
    val tool: DrawingTool,
    val color: Int,
    val widthScale: Float,
    val points: List<DrawingPoint>,
)

internal object DrawingPolicy {
    const val MAX_POINTS = 512
    const val MAX_STROKES = 100

    fun point(
        x: Float,
        y: Float,
        width: Float,
        height: Float,
    ): DrawingPoint {
        fun ratio(
            position: Float,
            size: Float,
        ): Float = if (size.isFinite() && size > 0 && position.isFinite()) (position / size).coerceIn(0f, 1f) else 0f
        return DrawingPoint(ratio(x, width), ratio(y, height))
    }

    fun append(
        tool: DrawingTool,
        points: List<DrawingPoint>,
        point: DrawingPoint,
    ): List<DrawingPoint> =
        when {
            tool.shape -> listOf(points.firstOrNull() ?: point, point)
            points.size < MAX_POINTS -> points + point
            else -> points.dropLast(1) + point
        }
}
