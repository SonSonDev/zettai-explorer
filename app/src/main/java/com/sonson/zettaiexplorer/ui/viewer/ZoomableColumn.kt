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
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.gestures.Orientation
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

/** A vertical list of pages that zooms: see [ZoomableStrip]. */
@Composable
fun ZoomableColumn(
    listState: LazyListState,
    modifier: Modifier = Modifier,
    spacing: Dp = 8.dp,
    onTap: () -> Unit = {},
    content: LazyListScope.(settledZoom: Float) -> Unit,
) = ZoomableStrip(listState, Orientation.Vertical, modifier, spacing = spacing, onTap = onTap, content = content)

/**
 * A list of pages, [orientation] saying which way it scrolls, that zooms with a pinch or a double tap. The zoom enlarges the
 * layout itself across the list (not a drawn layer), so the list scrolls to the very edges and [content] can render its pages
 * finer: it receives the zoom the gesture settled on. While zoomed, a drag across the list pans. [reverseLayout] starts the
 * list at its far end (a right-to-left book).
 */
@Composable
fun ZoomableStrip(
    listState: LazyListState,
    orientation: Orientation,
    modifier: Modifier = Modifier,
    reverseLayout: Boolean = false,
    spacing: Dp = 8.dp,
    onTap: () -> Unit = {},
    content: LazyListScope.(settledZoom: Float) -> Unit,
) {
    val vertical = orientation == Orientation.Vertical
    var scale by remember { mutableFloatStateOf(1f) }
    var settled by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableFloatStateOf(0f) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    val scope = rememberCoroutineScope()
    var animation by remember { mutableStateOf<Job?>(null) }
    val currentOnTap by rememberUpdatedState(onTap)
    val reversed by rememberUpdatedState(reverseLayout)

    fun cross(offset: Offset) = if (vertical) offset.x else offset.y
    fun crossSize() = (if (vertical) viewport.width else viewport.height).toFloat()

    // Rescales about [focus] and moves by [drag], both in one scroll request applied at the next measure.
    fun zoomTo(target: Float, focus: Offset, drag: Offset = Offset.Zero) {
        val old = scale
        val new = target.coerceIn(1f, MaxScrollZoom)
        pan = clampPan(zoomedOffset(pan, cross(focus), old, new) - cross(drag), crossSize(), new)
        // Along the list, positions count from where it starts: the far end when it is reversed.
        val alongFocus = when {
            vertical -> focus.y
            reversed -> viewport.width - focus.x
            else -> focus.x
        }
        val alongDrag = when {
            vertical -> drag.y
            reversed -> -drag.x
            else -> drag.x
        }
        val offset = zoomedOffset(listState.firstVisibleItemScrollOffset.toFloat(), alongFocus, old, new) - alongDrag
        listState.requestScrollToItem(listState.firstVisibleItemIndex, offset.roundToInt())
        scale = new
    }

    Box(
        modifier = modifier
            .clipToBounds()
            .onSizeChanged { viewport = it }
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
                            // Not consumed: the list keeps scrolling its own way under the same finger.
                            pan = clampPan(pan - cross(event.calculatePan()), crossSize(), scale)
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
        // The list is measured larger across its scroll direction, and placed back by the pan.
        val zoomedList = Modifier
            .fillMaxSize()
            .layout { measurable, constraints ->
                val width = if (vertical) (constraints.maxWidth * scale).roundToInt() else constraints.maxWidth
                val height = if (vertical) constraints.maxHeight else (constraints.maxHeight * scale).roundToInt()
                val placeable = measurable.measure(Constraints.fixed(width, height))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    placeable.place(if (vertical) -pan.roundToInt() else 0, if (vertical) 0 else -pan.roundToInt())
                }
            }
        if (vertical) {
            LazyColumn(
                state = listState,
                reverseLayout = reverseLayout,
                modifier = zoomedList,
                contentPadding = PaddingValues(vertical = spacing),
                verticalArrangement = Arrangement.spacedBy(spacing),
            ) {
                content(settled)
            }
        } else {
            LazyRow(
                state = listState,
                reverseLayout = reverseLayout,
                modifier = zoomedList,
                contentPadding = PaddingValues(horizontal = spacing),
                horizontalArrangement = Arrangement.spacedBy(spacing),
            ) {
                content(settled)
            }
        }
    }
}
