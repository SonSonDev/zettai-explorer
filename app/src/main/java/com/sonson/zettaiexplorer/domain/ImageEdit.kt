package com.sonson.zettaiexplorer.domain

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * A rectangle in the picture as it is shown, as fractions of its width and height: (0, 0) is the top left corner, (1, 1) the bottom right.
 * Keeping fractions makes the crop independent of the size the picture is drawn at.
 */
data class CropRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top

    companion object {
        val Full = CropRect(0f, 0f, 1f, 1f)
    }
}

/** How the picture is scaled when saved: not at all, by a percentage, or so that its longer side has this many pixels. */
sealed interface ResizeSpec {
    data object Original : ResizeSpec
    data class Percent(val percent: Int) : ResizeSpec
    data class LongSide(val pixels: Int) : ResizeSpec
}

/**
 * Everything the editor changes, applied to the picture in this order: the turn and the mirror, then the crop, then the resize, then the colour
 * ([filter] and [adjust], see [colorMatrixOf]). The turn and the
 * mirror are kept as [quarterTurns] clockwise (0 to 3) applied after an optional [mirrored] (a flip left to right of the original): every
 * combination of turns and flips is one of these eight, which is what makes them easy to compose and to undo.
 */
data class ImageEdit(
    val quarterTurns: Int = 0,
    val mirrored: Boolean = false,
    val crop: CropRect = CropRect.Full,
    val resize: ResizeSpec = ResizeSpec.Original,
    val adjust: ColorAdjust = ColorAdjust(),
    val filter: PhotoFilter = PhotoFilter.None,
    /** Zones hidden in the turned picture, before the crop (so the crop can cut them or not without moving them). */
    val zones: List<HiddenZone> = emptyList(),
) {
    /** The picture is on its side: its width and height swap. */
    val sideways: Boolean get() = quarterTurns % 2 != 0

    /** Nothing changed: saving would only copy the picture. */
    val isUntouched: Boolean get() = this == ImageEdit()

    /** A quarter turn clockwise; the crop turns with the picture. */
    fun rotatedRight(): ImageEdit = copy(quarterTurns = (quarterTurns + 1) % 4, crop = crop.rotatedRight(), zones = zones.mapRects { it.rotatedRight() })

    fun rotatedLeft(): ImageEdit = copy(quarterTurns = (quarterTurns + 3) % 4, crop = crop.rotatedLeft(), zones = zones.mapRects { it.rotatedLeft() })

    /** A flip left to right of what is shown: the picture is mirrored the other way round and turns back, so the pair stays canonical. */
    fun flippedHorizontally(): ImageEdit =
        copy(quarterTurns = (4 - quarterTurns) % 4, mirrored = !mirrored, crop = crop.flippedHorizontally(), zones = zones.mapRects { it.flippedHorizontally() })

    /** A flip top to bottom is a half turn followed by a flip left to right. */
    fun flippedVertically(): ImageEdit {
        val turned = (quarterTurns + 2) % 4
        return copy(quarterTurns = (4 - turned) % 4, mirrored = !mirrored, crop = crop.flippedVertically(), zones = zones.mapRects { it.flippedVertically() })
    }
}

private fun List<HiddenZone>.mapRects(change: (CropRect) -> CropRect): List<HiddenZone> = map { it.copy(rect = change(it.rect)) }

fun CropRect.rotatedRight(): CropRect = CropRect(1f - bottom, left, 1f - top, right)

fun CropRect.rotatedLeft(): CropRect = CropRect(top, 1f - right, bottom, 1f - left)

fun CropRect.flippedHorizontally(): CropRect = CropRect(1f - right, top, 1f - left, bottom)

fun CropRect.flippedVertically(): CropRect = CropRect(left, 1f - bottom, right, 1f - top)

/** Width and height in pixels. */
data class PixelSize(val width: Int, val height: Int)

/** The size of the picture once it is turned (the source's sides swap on a quarter turn). */
fun orientedSize(source: PixelSize, edit: ImageEdit): PixelSize = if (edit.sideways) PixelSize(source.height, source.width) else source

/** The size of the cropped part, before any resize. */
fun croppedSize(source: PixelSize, edit: ImageEdit): PixelSize {
    val oriented = orientedSize(source, edit)
    return PixelSize(
        (oriented.width * edit.crop.width).roundToInt().coerceAtLeast(1),
        (oriented.height * edit.crop.height).roundToInt().coerceAtLeast(1),
    )
}

/** The size of the saved picture: the crop, then the resize. A resize never makes a picture bigger. */
fun outputSize(source: PixelSize, edit: ImageEdit): PixelSize {
    val cropped = croppedSize(source, edit)
    val scale = when (val resize = edit.resize) {
        ResizeSpec.Original -> 1f
        is ResizeSpec.Percent -> (resize.percent / 100f).coerceIn(0f, 1f)
        is ResizeSpec.LongSide -> min(1f, resize.pixels.toFloat() / max(cropped.width, cropped.height))
    }
    if (scale >= 1f) return cropped
    return PixelSize((cropped.width * scale).roundToInt().coerceAtLeast(1), (cropped.height * scale).roundToInt().coerceAtLeast(1))
}

/** The aspect a crop can be held to. [Free] moves each side alone; [Original] keeps the shape of the picture as it is shown. */
sealed interface CropAspect {
    data object Free : CropAspect
    data object Original : CropAspect
    data class Ratio(val width: Int, val height: Int) : CropAspect
}

/** Width over height of a [CropAspect] for a picture shown at [shown], or null when the crop is free. A ratio is turned to the picture's way. */
fun aspectValue(aspect: CropAspect, shown: PixelSize): Float? = when (aspect) {
    CropAspect.Free -> null
    CropAspect.Original -> shown.width.toFloat() / shown.height
    is CropAspect.Ratio -> {
        val ratio = aspect.width.toFloat() / aspect.height
        if (shown.width >= shown.height) ratio else 1f / ratio
    }
}

private const val MinCropFraction = 0.05f

/**
 * The biggest crop of the given [aspect] (width over height in pixels) that fits in the picture shown at [shown], centred on [around]; the
 * crop keeps what it can of that centre. Used when a ratio is chosen.
 */
fun cropForAspect(around: CropRect, aspect: Float, shown: PixelSize): CropRect {
    val widthFraction: Float
    val heightFraction: Float
    // In fractions, a crop of w by h fractions has the pixel shape (w * shown.width) / (h * shown.height).
    val shape = aspect * shown.height / shown.width // the wanted w / h in fractions
    if (shape >= 1f) {
        widthFraction = 1f
        heightFraction = 1f / shape
    } else {
        heightFraction = 1f
        widthFraction = shape
    }
    val centreX = ((around.left + around.right) / 2f).coerceIn(widthFraction / 2f, 1f - widthFraction / 2f)
    val centreY = ((around.top + around.bottom) / 2f).coerceIn(heightFraction / 2f, 1f - heightFraction / 2f)
    return CropRect(centreX - widthFraction / 2f, centreY - heightFraction / 2f, centreX + widthFraction / 2f, centreY + heightFraction / 2f)
}

/** The corners and the sides of the crop frame that can be dragged. */
enum class CropHandle { TopLeft, Top, TopRight, Right, BottomRight, Bottom, BottomLeft, Left, Move }

/**
 * The crop after a drag of [handle] by [dx] and [dy] (fractions of the picture). A side moves alone, a corner moves two sides, [CropHandle.Move]
 * slides the whole frame; the frame stays inside the picture and never gets smaller than 5 %. With an [aspect] (width over height of the
 * crop in pixels, [shown] being the picture's size) a corner keeps the shape, and a side is not offered a free change (it is treated as the
 * nearest corner would be: the opposite side stays and the other side follows).
 */
fun draggedCrop(crop: CropRect, handle: CropHandle, dx: Float, dy: Float, aspect: Float?, shown: PixelSize): CropRect {
    if (handle == CropHandle.Move) {
        val x = dx.coerceIn(-crop.left, 1f - crop.right)
        val y = dy.coerceIn(-crop.top, 1f - crop.bottom)
        return CropRect(crop.left + x, crop.top + y, crop.right + x, crop.bottom + y)
    }
    // Only the side(s) the handle holds move, each held between the picture's edge and the side that stays, a minimum away from it.
    val movesLeft = handle == CropHandle.TopLeft || handle == CropHandle.Left || handle == CropHandle.BottomLeft
    val movesRight = handle == CropHandle.TopRight || handle == CropHandle.Right || handle == CropHandle.BottomRight
    val movesTop = handle == CropHandle.TopLeft || handle == CropHandle.Top || handle == CropHandle.TopRight
    val movesBottom = handle == CropHandle.BottomLeft || handle == CropHandle.Bottom || handle == CropHandle.BottomRight
    val left = if (movesLeft) (crop.left + dx).coerceIn(0f, crop.right - MinCropFraction) else crop.left
    val right = if (movesRight) (crop.right + dx).coerceIn(crop.left + MinCropFraction, 1f) else crop.right
    val top = if (movesTop) (crop.top + dy).coerceIn(0f, crop.bottom - MinCropFraction) else crop.top
    val bottom = if (movesBottom) (crop.bottom + dy).coerceIn(crop.top + MinCropFraction, 1f) else crop.bottom
    val moved = CropRect(left, top, right, bottom)
    return if (aspect == null) moved else holdAspect(moved, crop, handle, aspect, shown)
}

/** Makes [moved] have the pixel shape [aspect] by changing the side(s) the [handle] did not anchor, then keeps it inside the picture. */
private fun holdAspect(moved: CropRect, before: CropRect, handle: CropHandle, aspect: Float, shown: PixelSize): CropRect {
    val shape = aspect * shown.height / shown.width // wanted width / height in fractions
    val anchorLeft = handle in setOf(CropHandle.TopRight, CropHandle.Right, CropHandle.BottomRight, CropHandle.Top, CropHandle.Bottom)
    val anchorTop = handle in setOf(CropHandle.BottomLeft, CropHandle.Bottom, CropHandle.BottomRight, CropHandle.Left, CropHandle.Right)
    // The dragged side sets the size; the other dimension follows from the shape.
    var width = if (handle == CropHandle.Top || handle == CropHandle.Bottom) moved.height * shape else moved.width
    // Keep it inside the room left between the anchored corner and the edges, but not smaller than the minimum on either side.
    val roomX = if (anchorLeft) 1f - before.left else before.right
    val roomY = if (anchorTop) 1f - before.top else before.bottom
    width = min(width, min(roomX, roomY * shape))
    width = max(width, max(MinCropFraction, MinCropFraction * shape))
    val height = width / shape
    val left = if (anchorLeft) before.left else before.right - width
    val top = if (anchorTop) before.top else before.bottom - height
    return CropRect(left, top, left + width, top + height)
}

/**
 * The steps of an edit with undo and redo: [present] is what is shown, [undo] and [redo] step back and forward, and a new change clears
 * what could be redone.
 */
data class EditHistory(val past: List<ImageEdit> = emptyList(), val present: ImageEdit = ImageEdit(), val future: List<ImageEdit> = emptyList()) {
    val canUndo: Boolean get() = past.isNotEmpty()
    val canRedo: Boolean get() = future.isNotEmpty()

    /** [next] becomes the present; an identical one adds no step. */
    fun push(next: ImageEdit): EditHistory = if (next == present) this else copy(past = past + present, present = next, future = emptyList())

    fun undo(): EditHistory = if (past.isEmpty()) this else copy(past = past.dropLast(1), present = past.last(), future = listOf(present) + future)

    fun redo(): EditHistory = if (future.isEmpty()) this else copy(past = past + present, present = future.first(), future = future.drop(1))
}
