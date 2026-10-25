package com.sonson.zettaiexplorer.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.domain.CropRect
import kotlin.math.max
import kotlin.math.min

/** A zone smaller than this share of the picture, either way, is a slip of the finger and is dropped. */
private const val MinZone = 0.02f

/**
 * The layer of the "Hide" tool: a drag on the picture draws a rectangle (dashed while the finger is down) and, when the finger lifts, the
 * zone is handed over. [drawn] is where the picture sits in this layer, so the rectangle can be given as fractions of the picture.
 */
@Composable
internal fun ZoneOverlay(drawn: Rect, onZone: (CropRect) -> Unit) {
    var start by remember { mutableStateOf<Offset?>(null) }
    var end by remember { mutableStateOf<Offset?>(null) }
    fun fraction(point: Offset) = Offset(
        ((point.x - drawn.left) / drawn.width).coerceIn(0f, 1f),
        ((point.y - drawn.top) / drawn.height).coerceIn(0f, 1f),
    )
    Canvas(
        Modifier
            .fillMaxSize()
            .pointerInput(drawn) {
                detectDragGestures(
                    onDragStart = { point ->
                        start = fraction(point)
                        end = start
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        end = fraction(change.position)
                    },
                    onDragEnd = {
                        val a = start
                        val b = end
                        start = null
                        end = null
                        if (a != null && b != null) {
                            val rect = CropRect(min(a.x, b.x), min(a.y, b.y), max(a.x, b.x), max(a.y, b.y))
                            if (rect.width >= MinZone && rect.height >= MinZone) onZone(rect)
                        }
                    },
                    onDragCancel = {
                        start = null
                        end = null
                    },
                )
            },
    ) {
        val a = start
        val b = end
        if (a != null && b != null) {
            val topLeft = Offset(drawn.left + min(a.x, b.x) * drawn.width, drawn.top + min(a.y, b.y) * drawn.height)
            val size = Size(kotlin.math.abs(b.x - a.x) * drawn.width, kotlin.math.abs(b.y - a.y) * drawn.height)
            drawRect(Color.Black.copy(alpha = 0.55f), topLeft, size, style = Stroke(width = 5.dp.toPx()))
            drawRect(Color.White, topLeft, size, style = Stroke(width = 2.dp.toPx()))
        }
    }
}
