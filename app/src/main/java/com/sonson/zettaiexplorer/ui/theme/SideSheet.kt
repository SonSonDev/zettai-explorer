package com.sonson.zettaiexplorer.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import kotlinx.coroutines.launch

/** What stays visible of the page on the left of the panel, to tap it away. */
private val SideSheetGap = 56.dp
private val SideSheetMaxWidth = 400.dp

/** A flick at least this fast to the right closes the panel, however far it has moved. */
private const val FlingDp = 400

/**
 * A panel that slides in from the right over the whole height, for acting on what is selected (the side panel on the left is for
 * going somewhere). Back, a tap beside it or a swipe to the right close it. [content] is given the function that closes it with
 * its slide, so a button of its own does the same; [onDismiss] is called once the panel is gone.
 */
@Composable
fun SideSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.(close: () -> Unit) -> Unit) {
    // How far the panel is from its place, as a fraction of its width: 1 is out of the screen.
    val hidden = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    fun settle(target: Float) {
        scope.launch {
            hidden.animateTo(target, tween(Motion.DrawerMillis))
            if (target == 1f) onDismiss()
        }
    }
    val close = { settle(1f) }
    LaunchedEffect(Unit) { hidden.animateTo(0f, tween(Motion.DrawerMillis)) }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        // This dialog has its own window: the scrim is drawn here so that it fades with the slide, and the system bar icons,
        // which sit over the panel, follow its colour.
        val view = LocalView.current
        val light = MaterialTheme.colorScheme.surface.luminance() > 0.5f
        SideEffect {
            (view.parent as? DialogWindowProvider)?.window?.let { window ->
                window.setDimAmount(0f)
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = light
                    isAppearanceLightNavigationBars = light
                }
            }
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val width = minOf(maxWidth - SideSheetGap, SideSheetMaxWidth)
            val widthPx = with(LocalDensity.current) { width.toPx() }
            val flingPx = with(LocalDensity.current) { FlingDp.dp.toPx() }
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = 1f - hidden.value }
                    .background(Color.Black.copy(alpha = 0.5f))
                    .pointerInput(Unit) { detectTapGestures { close() } },
            )
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.large.copy(topEnd = CornerSize(0.dp), bottomEnd = CornerSize(0.dp)),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(width)
                    .fillMaxHeight()
                    .graphicsLayer { translationX = hidden.value * widthPx }
                    .draggable(
                        orientation = Orientation.Horizontal,
                        state = rememberDraggableState { delta ->
                            scope.launch { hidden.snapTo((hidden.value + delta / widthPx).coerceIn(0f, 1f)) }
                        },
                        onDragStopped = { velocity -> settle(if (velocity > flingPx || hidden.value > 0.4f) 1f else 0f) },
                    ),
            ) {
                Column(Modifier.statusBarsPadding()) { content(close) }
            }
        }
    }
}
