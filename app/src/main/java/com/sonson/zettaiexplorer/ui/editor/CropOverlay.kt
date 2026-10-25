package com.sonson.zettaiexplorer.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.domain.CropHandle
import com.sonson.zettaiexplorer.domain.CropRect
import kotlin.math.abs

private val Scrim = Color.Black.copy(alpha = 0.55f)
private val Frame = Color.White

/** The crop frame in pixels, inside the picture's own rectangle [image]. */
private fun CropRect.inPixels(image: Rect): Rect =
    Rect(image.left + left * image.width, image.top + top * image.height, image.left + right * image.width, image.top + bottom * image.height)

/**
 * Which handle a touch at [at] takes: a corner within [reach] of it, else a side within [reach] of its line, else the inside of the frame
 * (which slides it). Null outside the frame, so a touch beside it does nothing.
 */
internal fun handleAt(at: Offset, frame: Rect, reach: Float): CropHandle? {
    fun near(a: Float, b: Float) = abs(a - b) <= reach
    val nearLeft = near(at.x, frame.left)
    val nearRight = near(at.x, frame.right)
    val nearTop = near(at.y, frame.top)
    val nearBottom = near(at.y, frame.bottom)
    val insideX = at.x in (frame.left - reach)..(frame.right + reach)
    val insideY = at.y in (frame.top - reach)..(frame.bottom + reach)
    return when {
        nearLeft && nearTop -> CropHandle.TopLeft
        nearRight && nearTop -> CropHandle.TopRight
        nearLeft && nearBottom -> CropHandle.BottomLeft
        nearRight && nearBottom -> CropHandle.BottomRight
        nearTop && insideX -> CropHandle.Top
        nearBottom && insideX -> CropHandle.Bottom
        nearLeft && insideY -> CropHandle.Left
        nearRight && insideY -> CropHandle.Right
        frame.contains(at) -> CropHandle.Move
        else -> null
    }
}

/**
 * The crop frame drawn over the picture (which fills [image] in the parent's pixels): the outside dimmed, a thin frame, thirds, and an L at
 * each corner. A drag on a corner, a side or inside the frame reports its movement as fractions of the picture.
 */
@Composable
internal fun CropOverlay(
    crop: CropRect,
    image: Rect,
    onDrag: (CropHandle, Float, Float) -> Unit,
    onEnd: () -> Unit,
    modifier: Modifier = Modifier,
    /** False draws the frame only (a crop already made, shown while another tool is in use). */
    interactive: Boolean = true,
) {
    val density = LocalDensity.current
    val reach = with(density) { 28.dp.toPx() }
    val cropNow by rememberUpdatedState(crop)
    val imageNow by rememberUpdatedState(image)
    var handle by remember { mutableStateOf<CropHandle?>(null) }

    Canvas(
        modifier
            .fillMaxSize()
            // The frame is a visual aid; its handles have no meaning for a screen reader (the aspect chips and the turn buttons do).
            .clearAndSetSemantics { }
            .pointerInput(interactive) {
                if (!interactive) return@pointerInput
                detectDragGestures(
                    onDragStart = { at -> handle = handleAt(at, cropNow.inPixels(imageNow), reach) },
                    onDrag = { change, amount ->
                        val held = handle
                        if (held != null && imageNow.width > 0f && imageNow.height > 0f) {
                            change.consume()
                            onDrag(held, amount.x / imageNow.width, amount.y / imageNow.height)
                        }
                    },
                    onDragEnd = {
                        handle = null
                        onEnd()
                    },
                    onDragCancel = {
                        handle = null
                        onEnd()
                    },
                )
            },
    ) {
        val frame = crop.inPixels(image)
        // Dim what the crop leaves out: four bands around the frame, inside the picture.
        drawRect(Scrim, Offset(image.left, image.top), Size(image.width, frame.top - image.top))
        drawRect(Scrim, Offset(image.left, frame.bottom), Size(image.width, image.bottom - frame.bottom))
        drawRect(Scrim, Offset(image.left, frame.top), Size(frame.left - image.left, frame.height))
        drawRect(Scrim, Offset(frame.right, frame.top), Size(image.right - frame.right, frame.height))
        drawRect(Frame, frame.topLeft, frame.size, style = Stroke(1.5.dp.toPx()))
        val thin = Stroke(0.75.dp.toPx())
        for (i in 1..2) {
            val x = frame.left + frame.width * i / 3f
            val y = frame.top + frame.height * i / 3f
            drawLine(Frame.copy(alpha = 0.5f), Offset(x, frame.top), Offset(x, frame.bottom), thin.width)
            drawLine(Frame.copy(alpha = 0.5f), Offset(frame.left, y), Offset(frame.right, y), thin.width)
        }
        val arm = 18.dp.toPx()
        val thick = 3.dp.toPx()
        fun corner(x: Float, y: Float, sx: Float, sy: Float) {
            drawLine(Frame, Offset(x - thick / 2 * sx, y), Offset(x + arm * sx, y), thick)
            drawLine(Frame, Offset(x, y - thick / 2 * sy), Offset(x, y + arm * sy), thick)
        }
        corner(frame.left, frame.top, 1f, 1f)
        corner(frame.right, frame.top, -1f, 1f)
        corner(frame.left, frame.bottom, 1f, -1f)
        corner(frame.right, frame.bottom, -1f, -1f)
    }
}
