package com.sonson.zettaiexplorer.ui.viewer.image

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize

/** How an image is zoomed: [offset] is the shift of its centre, in pixels of the view. */
internal data class Zoom(val scale: Float = 1f, val offset: Offset = Offset.Zero)

/**
 * The zoom [fraction] of the way from this one to [target] (0 = this, 1 = [target]). From the whole image to a zoom about a point,
 * the offset grows with the scale, so the point stays in place all the way.
 */
internal fun Zoom.lerp(target: Zoom, fraction: Float): Zoom = Zoom(
    scale = scale + (target.scale - scale) * fraction,
    offset = offset + (target.offset - offset) * fraction,
)

/**
 * Zooms by [zoomChange] about [centroid] (a point of the view, from its top-left corner), which stays under the fingers, then
 * moves by [pan]. The scale stays within 1 and [maxScale]; the image never leaves the view (at 1x it is centred).
 */
internal fun Zoom.transformed(centroid: Offset, zoomChange: Float, pan: Offset, size: IntSize, maxScale: Float): Zoom {
    val newScale = (scale * zoomChange).coerceIn(1f, maxScale)
    // The image is scaled about the centre of the view: work from there.
    val fromCentre = centroid - Offset(size.width / 2f, size.height / 2f)
    val moved = fromCentre - (fromCentre - offset) * (newScale / scale) + pan
    val maxX = size.width * (newScale - 1f) / 2f
    val maxY = size.height * (newScale - 1f) / 2f
    return Zoom(newScale, Offset(moved.x.coerceIn(-maxX, maxX), moved.y.coerceIn(-maxY, maxY)))
}
