package com.sonson.zettaiexplorer.ui.gallery

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.domain.DayGroup
import com.sonson.zettaiexplorer.domain.groupIndexAt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

/** What the date scroller needs from whichever lazy layout is on screen (a list, a grid or a staggered grid). */
internal class ScrollBridge(
    val firstVisible: () -> Int,
    val count: () -> Int,
    val isScrolling: () -> Boolean,
    val scrollTo: suspend (Int) -> Unit,
)

internal fun LazyListState.bridge() = ScrollBridge({ firstVisibleItemIndex }, { layoutInfo.totalItemsCount }, { isScrollInProgress }, { scrollToItem(it) })

internal fun LazyGridState.bridge() = ScrollBridge({ firstVisibleItemIndex }, { layoutInfo.totalItemsCount }, { isScrollInProgress }, { scrollToItem(it) })

internal fun LazyStaggeredGridState.bridge() =
    ScrollBridge({ firstVisibleItemIndex }, { layoutInfo.totalItemsCount }, { isScrollInProgress }, { scrollToItem(it) })

/** "October 2026" (in the phone's language) for the day that holds item [index], the days taking [sizes] items each. */
internal fun monthLabelAt(groups: List<DayGroup>, sizes: List<Int>, index: Int): String {
    val day = groups.getOrNull(groupIndexAt(index, sizes))?.day ?: return ""
    val month = day.month.getDisplayName(TextStyle.FULL_STANDALONE, Locale.getDefault())
    return "${month.replaceFirstChar { it.uppercase() }} ${day.year}"
}

private const val MinItemsForScroller = 30
private const val HideAfterMillis = 2500L
private const val HandleWidthDp = 28
private const val HandleHeightDp = 56

/**
 * A handle on the right edge that appears while the timeline scrolls: dragging it jumps through the timeline, and a bubble names the
 * month under it. Only the handle takes touches, so the pictures stay tappable. Short timelines do not get one.
 */
@Composable
internal fun DateScroller(bridge: ScrollBridge, labelAt: (Int) -> String, modifier: Modifier = Modifier) {
    val count = bridge.count()
    if (count < MinItemsForScroller) return
    val scope = rememberCoroutineScope()
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var shown by remember { mutableStateOf(false) }
    val scrolling = bridge.isScrolling()
    // Shown while the list moves or the handle is held, and a moment after.
    LaunchedEffect(scrolling, dragging) {
        if (scrolling || dragging) {
            shown = true
        } else {
            delay(HideAfterMillis)
            shown = false
        }
    }
    Box(modifier.fillMaxHeight().width(HandleWidthDp.dp)) {
        val density = LocalDensity.current
        BoxWithConstraints(Modifier.fillMaxHeight()) {
            val trackPx = with(density) { (maxHeight - HandleHeightDp.dp).toPx() }.coerceAtLeast(1f)
            val last = (count - 1).coerceAtLeast(1)
            val fraction = if (dragging) dragFraction else (bridge.firstVisible().toFloat() / last).coerceIn(0f, 1f)
            val handleTop = (fraction * trackPx).roundToInt()
            // Anchored to the right edge and free to grow to the left, where the bubble sits.
            AnimatedVisibility(
                visible = shown,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.wrapContentWidth(Alignment.End, unbounded = true).offset { IntOffset(0, handleTop) },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (dragging) {
                        Surface(shape = RoundedCornerShape(12.dp), tonalElevation = 6.dp, shadowElevation = 2.dp) {
                            Text(
                                labelAt((fraction * last).roundToInt()),
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                    Box(
                        Modifier
                            .width(HandleWidthDp.dp)
                            .height(HandleHeightDp.dp)
                            .pointerInput(count) {
                                detectVerticalDragGestures(
                                    onDragStart = {
                                        dragFraction = (bridge.firstVisible().toFloat() / last).coerceIn(0f, 1f)
                                        dragging = true
                                    },
                                    onDragEnd = { dragging = false },
                                    onDragCancel = { dragging = false },
                                ) { change, delta ->
                                    change.consume()
                                    dragFraction = (dragFraction + delta / trackPx).coerceIn(0f, 1f)
                                    scope.launch { bridge.scrollTo((dragFraction * last).roundToInt()) }
                                }
                            },
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        Box(
                            Modifier
                                .width(6.dp)
                                .height(40.dp)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = if (dragging) 1f else 0.7f), RoundedCornerShape(3.dp)),
                        )
                    }
                }
            }
        }
    }
}
