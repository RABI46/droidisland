package com.droidisland.app.island.quicktools.library

import org.junit.Assert.*
import org.junit.Test

class DrawingPolicyTest {
    @Test fun normalizedCoordinatesCannotLeaveCanvas() {
        assertEquals(DrawingPoint(0f, 1f), DrawingPolicy.point(-30f, 300f, 200f, 100f))
        assertEquals(DrawingPoint(.5f, .5f), DrawingPolicy.point(100f, 50f, 200f, 100f))
        assertEquals(DrawingPoint(0f, 0f), DrawingPolicy.point(Float.NaN, 1f, 0f, 0f))
    }

    @Test fun shapesKeepOnlyStartAndEnd() {
        val first = DrawingPoint(.1f, .2f)
        val middle = DrawingPoint(.3f, .4f)
        val last = DrawingPoint(.9f, .8f)
        val points =
            DrawingPolicy.append(
                DrawingTool.RECTANGLE,
                DrawingPolicy.append(DrawingTool.RECTANGLE, listOf(first), middle),
                last,
            )
        assertEquals(listOf(first, last), points)
    }

    @Test fun freehandStrokeIsBoundedButFinishesAtLatestPoint() {
        var points = listOf(DrawingPoint(0f, 0f))
        repeat(DrawingPolicy.MAX_POINTS + 20) { i ->
            points = DrawingPolicy.append(DrawingTool.PEN, points, DrawingPoint(i.toFloat() / 1000, .8f))
        }
        assertEquals(DrawingPolicy.MAX_POINTS, points.size)
        assertEquals(DrawingPoint((DrawingPolicy.MAX_POINTS + 19).toFloat() / 1000, .8f), points.last())
    }
}
