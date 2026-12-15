package com.sonson.zettaiexplorer.ui.viewer.image

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.unit.IntSize
import coil3.compose.AsyncImage
import com.sonson.zettaiexplorer.ui.theme.Motion
import java.io.File
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private const val MaxScale = 5f
private const val DoubleTapScale = 2.5f

/**
 * Image with pinch-zoom, pan (only while zoomed, so the pager can still swipe at 1x) and double-tap to toggle zoom.
 * [onTap] is a single tap, used to show or hide the viewer chrome.
 */
@Composable
fun ZoomableImage(file: File, contentDescription: String?, onTap: () -> Unit, modifier: Modifier = Modifier) {
    ZoomableBox(onTap, modifier) { zoomed ->
        AsyncImage(
            model = file,
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = zoomed.fillMaxSize(),
        )
    }
}

/**
 * The zoom gestures of a picture around any [content], which applies the modifier it is given to what must move. A single tap is
 * only known once no second tap follows, so [onTap] comes one double tap delay late: [doubleTapMillis] shortens that wait
 * (null keeps the system's, about 300 ms) at the price of a double tap that must be quicker.
 */
@Composable
fun ZoomableBox(
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
    doubleTapMillis: Long? = null,
    content: @Composable (Modifier) -> Unit,
) {
    val base = LocalViewConfiguration.current
    val configuration = remember(base, doubleTapMillis) {
        if (doubleTapMillis == null) {
            base
        } else {
            object : ViewConfiguration by base {
                override val doubleTapTimeoutMillis: Long = doubleTapMillis
            }
        }
    }
    CompositionLocalProvider(LocalViewConfiguration provides configuration) { ZoomableBoxContent(onTap, modifier, content) }
}

@Composable
private fun ZoomableBoxContent(onTap: () -> Unit, modifier: Modifier, content: @Composable (Modifier) -> Unit) {
    var zoom by remember { mutableStateOf(Zoom()) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val scope = rememberCoroutineScope()
    var doubleTapAnimation by remember { mutableStateOf<Job?>(null) }
    val currentOnTap by rememberUpdatedState(onTap)

    val transformState = rememberTransformableState { centroid, zoomChange, panChange, _ ->
        // The fingers win over a double tap still animating.
        doubleTapAnimation?.cancel()
        zoom = zoom.transformed(centroid, zoomChange, panChange, size, MaxScale)
    }

    fun animateTo(target: Zoom) {
        doubleTapAnimation?.cancel()
        val from = zoom
        doubleTapAnimation = scope.launch {
            animate(0f, 1f, animationSpec = tween(Motion.ZoomMillis, easing = FastOutSlowInEasing)) { fraction, _ ->
                zoom = from.lerp(target, fraction)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { size = it }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { currentOnTap() },
                    // Zooms in on the tapped point, or back out to the whole image.
                    onDoubleTap = { tap ->
                        animateTo(if (zoom.scale > 1f) Zoom() else Zoom().transformed(tap, DoubleTapScale, Offset.Zero, size, MaxScale))
                    },
                )
            }
            .transformable(state = transformState, canPan = { zoom.scale > 1f }),
        contentAlignment = Alignment.Center,
    ) {
        content(
            Modifier.graphicsLayer {
                scaleX = zoom.scale
                scaleY = zoom.scale
                translationX = zoom.offset.x
                translationY = zoom.offset.y
            },
        )
    }
}
