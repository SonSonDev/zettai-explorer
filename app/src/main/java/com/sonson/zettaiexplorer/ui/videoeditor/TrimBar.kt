package com.sonson.zettaiexplorer.ui.videoeditor

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import com.sonson.zettaiexplorer.domain.TrimTarget
import com.sonson.zettaiexplorer.domain.trimMs
import com.sonson.zettaiexplorer.domain.trimTouch
import com.sonson.zettaiexplorer.domain.trimX
import kotlin.math.roundToInt

private val HandleWidth = 14.dp
private val BarHeight = 56.dp
private val TouchSlop = 28.dp

/**
 * The strip under the picture: small pictures of the whole video, the part kept between two handles (the rest dimmed) and the playhead. A
 * touch near a handle moves it, a touch anywhere else (a tap or a drag) moves the playhead, so the cut and the picture shown are placed by
 * eye on one line. [active] is the one the "previous / next picture" buttons act on; it follows what the finger last took hold of.
 */
@Composable
internal fun TrimBar(
    durationMs: Long,
    startMs: Long,
    endMs: Long,
    positionMs: Long,
    thumbnails: List<Bitmap?>,
    active: TrimTarget,
    onGrab: (TrimTarget) -> Unit,
    onTrim: (startMs: Long, endMs: Long, moved: TrimTarget) -> Unit,
    onScrub: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val handle = with(density) { HandleWidth.toPx() }
    val slop = with(density) { TouchSlop.toPx() }
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val placeholder = MaterialTheme.colorScheme.surfaceVariant
    // The gesture below lives across a whole drag: it reads the latest values through these instead of being restarted by each change.
    val start by rememberUpdatedState(startMs)
    val end by rememberUpdatedState(endMs)
    val duration by rememberUpdatedState(durationMs)

    Canvas(
        modifier
            .fillMaxWidth()
            .height(BarHeight)
            .pointerInput(Unit) {
                fun stripWidth() = size.width - 2 * handle
                detectTapGestures(onTap = { offset ->
                    onGrab(TrimTarget.Position)
                    onScrub(trimMs(offset.x - handle, stripWidth(), duration))
                })
            }
            .pointerInput(Unit) {
                fun stripWidth() = size.width - 2 * handle
                var target = TrimTarget.Position
                // How far the finger was from the handle it took hold of, so the handle does not jump under it.
                var grabOffset = 0f
                detectDragGestures(
                    onDragStart = { offset ->
                        val startX = trimX(start, duration, stripWidth())
                        val endX = trimX(end, duration, stripWidth())
                        val x = offset.x - handle
                        target = trimTouch(x, startX, endX, slop)
                        grabOffset = when (target) {
                            TrimTarget.Start -> x - startX
                            TrimTarget.End -> x - endX
                            TrimTarget.Position -> 0f
                        }
                        onGrab(target)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val ms = trimMs(change.position.x - handle - grabOffset, stripWidth(), duration)
                        when (target) {
                            TrimTarget.Start -> onTrim(ms, end, TrimTarget.Start)
                            TrimTarget.End -> onTrim(start, ms, TrimTarget.End)
                            TrimTarget.Position -> onScrub(ms)
                        }
                    },
                )
            },
    ) {
        val stripW = size.width - 2 * handle
        val h = size.height
        val tileW = stripW / thumbnails.size.coerceAtLeast(1)
        // The pictures, each cut to the middle of its tile when it is wider than the tile; a slice not ready yet is a quiet block.
        thumbnails.forEachIndexed { index, bitmap ->
            val x = handle + index * tileW
            if (bitmap == null) {
                drawRect(placeholder, Offset(x, 0f), Size(tileW, h))
            } else {
                val scale = h / bitmap.height
                val srcW = (tileW / scale).coerceAtMost(bitmap.width.toFloat())
                val srcX = ((bitmap.width - srcW) / 2f).roundToInt()
                drawImage(
                    bitmap.asImageBitmap(),
                    srcOffset = IntOffset(srcX, 0),
                    srcSize = IntSize(srcW.roundToInt().coerceAtLeast(1), bitmap.height),
                    dstOffset = IntOffset(x.roundToInt(), 0),
                    dstSize = IntSize(tileW.roundToInt() + 1, h.roundToInt()),
                )
            }
        }
        val startX = handle + trimX(startMs, durationMs, stripW)
        val endX = handle + trimX(endMs, durationMs, stripW)
        // What is cut away is dimmed.
        drawRect(Color.Black.copy(alpha = 0.6f), Offset(handle, 0f), Size(startX - handle, h))
        drawRect(Color.Black.copy(alpha = 0.6f), Offset(endX, 0f), Size(handle + stripW - endX, h))
        // A frame around the part kept, joining the two handles.
        drawRect(primary, Offset(startX, 0f), Size(endX - startX, h), style = Stroke(width = 3.dp.toPx()))
        // The handles sit just outside the part kept; the one in use is outlined.
        fun drawHandle(left: Float, target: TrimTarget) {
            val corner = CornerRadius(4.dp.toPx())
            drawRoundRect(primary, Offset(left, 0f), Size(handle, h), corner)
            if (active == target) drawRoundRect(onPrimary, Offset(left, 0f), Size(handle, h), corner, style = Stroke(2.dp.toPx()))
            val grip = Offset(left + handle / 2f, 0f)
            drawLine(onPrimary, Offset(grip.x, h * 0.3f), Offset(grip.x, h * 0.7f), strokeWidth = 2.dp.toPx())
        }
        drawHandle(startX - handle, TrimTarget.Start)
        drawHandle(endX, TrimTarget.End)
        // The playhead: a line across the strip with a small head, wider while it is the one in use.
        val headX = handle + trimX(positionMs, durationMs, stripW)
        val line = if (active == TrimTarget.Position) 3.dp.toPx() else 2.dp.toPx()
        drawLine(Color.White, Offset(headX, 0f), Offset(headX, h), strokeWidth = line)
        drawCircle(Color.White, radius = 5.dp.toPx(), center = Offset(headX, 0f))
    }
}
