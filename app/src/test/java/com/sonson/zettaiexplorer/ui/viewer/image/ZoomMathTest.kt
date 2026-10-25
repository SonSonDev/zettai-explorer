package com.sonson.zettaiexplorer.ui.viewer.image

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Test

class ZoomMathTest {
    private val size = IntSize(1000, 2000)
    private val centre = Offset(500f, 1000f)

    @Test
    fun zoomAboutTheCentreKeepsTheImageCentred() {
        val zoom = Zoom().transformed(centre, 2f, Offset.Zero, size, 5f)
        assertEquals(Zoom(2f, Offset.Zero), zoom)
    }

    @Test
    fun theTouchedPointStaysUnderTheFingers() {
        // A point 200 px right of the centre, zoomed 2x: the image shifts 200 px left so that point does not move.
        val zoom = Zoom().transformed(Offset(700f, 1000f), 2f, Offset.Zero, size, 5f)
        assertEquals(Zoom(2f, Offset(-200f, 0f)), zoom)
    }

    @Test
    fun panFollowsTheFingerAtAnyScale() {
        val zoom = Zoom(4f, Offset.Zero).transformed(centre, 1f, Offset(30f, -20f), size, 5f)
        assertEquals(Offset(30f, -20f), zoom.offset)
    }

    @Test
    fun scaleStaysBetweenOneAndTheMaximum() {
        assertEquals(5f, Zoom(4f).transformed(centre, 3f, Offset.Zero, size, 5f).scale)
        assertEquals(Zoom(), Zoom(1.5f, Offset(100f, 0f)).transformed(centre, 0.1f, Offset.Zero, size, 5f))
    }

    @Test
    fun theImageNeverLeavesTheView() {
        // At 2x the centre moves at most size * (scale - 1) / 2: 500 by 1000 here.
        val zoom = Zoom(2f).transformed(centre, 1f, Offset(9000f, -9000f), size, 5f)
        assertEquals(Offset(500f, -1000f), zoom.offset)
    }

    @Test
    fun halfWayOfADoubleTapKeepsTheTappedPointInPlace() {
        val tap = Offset(700f, 1000f)
        val target = Zoom().transformed(tap, 2.5f, Offset.Zero, size, 5f)
        val half = Zoom().lerp(target, 0.5f)
        assertEquals(1.75f, half.scale)
        // Where the tapped point of the image is drawn: its distance from the centre times the scale, plus the offset.
        val drawnX = centre.x + (tap.x - centre.x) * half.scale + half.offset.x
        assertEquals(tap.x, drawnX, 0.001f)
    }

    @Test
    fun lerpEndsOnBothZooms() {
        val from = Zoom(3f, Offset(10f, 20f))
        val to = Zoom()
        assertEquals(from, from.lerp(to, 0f))
        assertEquals(to, from.lerp(to, 1f))
    }

    @Test
    fun doubleTapNearAnEdgeIsClamped() {
        // Tapping the top-left corner at 2.5x would shift the image past its edge: it stops at the limit.
        val zoom = Zoom().transformed(Offset.Zero, 2.5f, Offset.Zero, size, 5f)
        assertEquals(Zoom(2.5f, Offset(750f, 1500f)), zoom)
    }
}
