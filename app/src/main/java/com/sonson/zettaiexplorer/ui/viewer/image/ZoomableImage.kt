package com.sonson.zettaiexplorer.ui.viewer.image

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import coil3.compose.AsyncImage
import java.io.File

private const val MaxScale = 5f
private const val DoubleTapScale = 2.5f

/**
 * Image with pinch-zoom, pan (only while zoomed, so the pager can still swipe at 1x) and double-tap to toggle zoom.
 * [onTap] is a single tap, used to show or hide the viewer chrome.
 */
@Composable
fun ZoomableImage(file: File, contentDescription: String?, onTap: () -> Unit, modifier: Modifier = Modifier) {
    var zoom by remember { mutableStateOf(Zoom()) }
    var size by remember { mutableStateOf(IntSize.Zero) }

    val transformState = rememberTransformableState { centroid, zoomChange, panChange, _ ->
        zoom = zoom.transformed(centroid, zoomChange, panChange, size, MaxScale)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { size = it }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onTap() },
                    // Zooms in on the tapped point, or back out to the whole image.
                    onDoubleTap = { tap ->
                        zoom = if (zoom.scale > 1f) Zoom() else Zoom().transformed(tap, DoubleTapScale, Offset.Zero, size, MaxScale)
                    },
                )
            }
            .transformable(state = transformState, canPan = { zoom.scale > 1f }),
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = file,
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = zoom.scale
                    scaleY = zoom.scale
                    translationX = zoom.offset.x
                    translationY = zoom.offset.y
                },
        )
    }
}
