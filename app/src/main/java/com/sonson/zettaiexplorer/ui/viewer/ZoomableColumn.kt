package com.sonson.zettaiexplorer.ui.viewer

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.domain.DoubleTapScrollZoom
import com.sonson.zettaiexplorer.domain.MaxScrollZoom
import com.sonson.zettaiexplorer.domain.clampPan
import com.sonson.zettaiexplorer.domain.zoomedOffset
import com.sonson.zettaiexplorer.ui.theme.Motion
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * A vertical list of pages that zooms with a pinch or a double tap. The zoom widens the layout itself (not a drawn
 * layer), so the list scrolls to the very edges and [content] can render its pages finer: it receives the zoom the
 * gesture settled on. While zoomed, a horizontal drag pans.
 */
@Composable
fun ZoomableColumn(
    listState: LazyListState,
    modifier: Modifier = Modifier,
    spacing: Dp = 8.dp,
    onTap: () -> Unit = {},
    content: LazyListScope.(settledZoom: Float) -> Unit,
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var settled by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var width by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    var animation by remember { mutableStateOf<Job?>(null) }
    val currentOnTap by rememberUpdatedState(onTap)

    // Rescales about [focus] and moves by [pan], both in one scroll request applied at the next measure.
    fun zoomTo(target: Float, focus: Offset, pan: Offset = Offset.Zero) {
        val old = scale
        val new = target.coerceIn(1f, MaxScrollZoom)
        panX = clampPan(zoomedOffset(panX, focus.x, old, new) - pan.x, width, new)
        val top = zoomedOffset(listState.firstVisibleItemScrollOffset.toFloat(), focus.y, old, new) - pan.y
        listState.requestScrollToItem(listState.firstVisibleItemIndex, top.roundToInt())
        scale = new
    }

    Box(
        modifier = modifier
            .clipToBounds()
            .pointerInput(listState) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    animation?.cancel()
                    var pinched = false
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.count { it.pressed } >= 2) {
                            pinched = true
                            val centroid = event.calculateCentroid(useCurrent = false)
                            if (centroid.isSpecified) {
                                zoomTo(scale * event.calculateZoom(), centroid, event.calculatePan())
                            }
                        } else if (!pinched && scale > 1f) {
                            // Not consumed: the list keeps scrolling vertically under the same finger.
                            panX = clampPan(panX - event.calculatePan().x, width, scale)
                        }
                        // After a pinch the remaining finger must not fling the list.
                        if (pinched) event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                    if (pinched) settled = scale
                }
            }
            .pointerInput(listState) {
                detectTapGestures(
                    onTap = { currentOnTap() },
                    onDoubleTap = { tap ->
                        animation?.cancel()
                        val target = if (scale > 1f) 1f else DoubleTapScrollZoom
                        animation = scope.launch {
                            animate(scale, target, animationSpec = tween(Motion.ZoomMillis, easing = FastOutSlowInEasing)) { value, _ ->
                                zoomTo(value, tap)
                            }
                            settled = target
                        }
                    },
                )
            },
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .layout { measurable, constraints ->
                    width = constraints.maxWidth.toFloat()
                    val placeable = measurable.measure(
                        Constraints.fixed((constraints.maxWidth * scale).roundToInt(), constraints.maxHeight),
                    )
                    layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(-panX.roundToInt(), 0) }
                },
            contentPadding = PaddingValues(vertical = spacing),
            verticalArrangement = Arrangement.spacedBy(spacing),
        ) {
            content(settled)
        }
    }
}
