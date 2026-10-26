package com.sonson.zettaiexplorer.ui.browser

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.ui.theme.Motion
import kotlinx.coroutines.launch

/** How dark the rest of the screen gets behind the open drawer. */
private const val ScrimAlpha = 0.32f

/** A release faster than this (px/s) in one direction opens or closes the drawer whatever its position. */
private const val FlingVelocity = 800f

/**
 * The phone's drawer, sliding in from the left edge: the app's name, the shortcuts, Favourites and the volumes (see
 * [DrawerPanel]). [content] gets a function that opens it (for the menu button). Choosing an entry closes it. A horizontal drag
 * opens or closes it and, once the finger is up, it settles in [Motion.DrawerMillis]: Material's own drawer settles with a
 * spring that takes about half a second, hence this small version. The drag is off while selecting or searching, where it
 * would fight other gestures.
 */
@Composable
internal fun PhoneDrawer(
    state: BrowserState,
    actions: BrowserActions,
    content: @Composable (openDrawer: () -> Unit) -> Unit,
) {
    val scope = rememberCoroutineScope()
    // 0 = closed, 1 = fully open; follows the finger while dragging.
    val progress = remember { Animatable(0f) }
    val open by remember { derivedStateOf { progress.value > 0f } }

    fun settle(target: Float) {
        scope.launch { progress.animateTo(target, tween(Motion.DrawerMillis, easing = FastOutSlowInEasing)) }
    }
    val close: () -> Unit = { settle(0f) }
    val inDrawer = actions.copy(
        onNavigate = { dir ->
            close()
            actions.onNavigate(dir)
        },
        onOpenType = { filter ->
            close()
            actions.onOpenType(filter)
        },
        onOpenFavourites = {
            close()
            actions.onOpenFavourites()
        },
        onOpenGallery = {
            close()
            actions.onOpenGallery()
        },
        onOpenMusic = {
            close()
            actions.onOpenMusic()
        },
    )
    BackHandler(enabled = open) { close() }

    val dragEnabled = open || (!state.selecting && !state.searchOpen)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Like Material's: the screen minus a strip to tap on, at most 360 dp.
        val panelWidth = minOf(maxWidth - 56.dp, 360.dp)
        val panelPx = with(LocalDensity.current) { panelWidth.toPx() }
        val dragState = rememberDraggableState { delta ->
            scope.launch { progress.snapTo((progress.value + delta / panelPx).coerceIn(0f, 1f)) }
        }
        Box(
            Modifier
                .fillMaxSize()
                .then(
                    if (dragEnabled) {
                        Modifier.draggable(
                            state = dragState,
                            orientation = Orientation.Horizontal,
                            onDragStopped = { velocity ->
                                settle(if (velocity > FlingVelocity || (velocity > -FlingVelocity && progress.value > 0.5f)) 1f else 0f)
                            },
                        )
                    } else {
                        Modifier
                    },
                ),
        ) {
            content { settle(1f) }
            // The scrim only takes touches while the drawer is open: a tap on it closes the drawer.
            Box(
                Modifier
                    .fillMaxSize()
                    .drawBehind { drawRect(Color.Black.copy(alpha = ScrimAlpha * progress.value)) }
                    .then(if (open) Modifier.pointerInput(Unit) { detectTapGestures { close() } } else Modifier),
            )
            ModalDrawerSheet(
                modifier = Modifier
                    .width(panelWidth)
                    .fillMaxHeight()
                    .graphicsLayer { translationX = (progress.value - 1f) * panelPx },
            ) {
                DrawerPanel(state, inDrawer)
            }
        }
    }
}
