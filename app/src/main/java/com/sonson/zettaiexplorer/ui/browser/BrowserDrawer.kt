package com.sonson.zettaiexplorer.ui.browser

import androidx.compose.runtime.CompositionLocalProvider
import com.sonson.zettaiexplorer.ui.library.LocalSectionMenu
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
import androidx.compose.runtime.LaunchedEffect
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
 * The side panel, sliding in from the left edge over whatever page is shown: the app's name, "Home", the entries and the volumes (see
 * [DrawerPanel]). The app wraps its whole navigation in it, so every page that has a menu button (see `DrawerMenuButton`) can open it.
 * Choosing an entry closes it. A horizontal drag opens or closes it and, once the finger is up, it settles in [Motion.DrawerMillis]:
 * Material's own drawer settles with a spring that takes about half a second, hence this small version.
 *
 * [available] is false on the pages that have no panel (full-screen viewers, editors, the tablet explorer with its fixed pane). [swipe]
 * is false where a drag would fight other gestures (selecting or searching in the explorer). [outsideExplorer] and [currentEntry] tell
 * the panel which row to highlight when the page shown is not the explorer.
 */
@Composable
internal fun PhoneDrawer(
    state: BrowserState,
    actions: BrowserActions,
    available: Boolean,
    swipe: Boolean,
    /** The panel of a library, in place of the explorer's: given what closes it. */
    sheet: (@Composable (close: () -> Unit) -> Unit)? = null,
    content: @Composable () -> Unit,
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
        onOpenVault = {
            close()
            actions.onOpenVault()
        },
        onOpenSettings = {
            close()
            actions.onOpenSettings()
        },
    )
    // A page without a panel (a viewer opened from a notification, say) must not keep one half open.
    LaunchedEffect(available) { if (!available) progress.snapTo(0f) }

    val dragEnabled = available && (open || swipe)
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
            val openPanel: () -> Unit = remember { { settle(1f) } }
            CompositionLocalProvider(
                LocalSectionMenu provides openPanel.takeIf { sheet != null && available },
                LocalPanelOpen provides open,
            ) { content() }
            // After the content: the handler registered last is asked first, so Back closes the panel before the page or the navigation sees it.
            BackHandler(enabled = open) { close() }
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
                if (sheet != null) sheet(close) else DrawerPanel(state, inDrawer)
            }
        }
    }
}

/**
 * True while the side panel is open. A page's own Back handler is composed after the panel's (the navigation shows its pages late), so it
 * would be asked first and leave the page instead of closing the panel; a page that handles Back reads this and stands aside.
 */
val LocalPanelOpen = androidx.compose.runtime.compositionLocalOf { false }
