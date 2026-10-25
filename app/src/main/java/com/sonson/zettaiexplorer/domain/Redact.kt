package com.sonson.zettaiexplorer.domain

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** How a zone is hidden: big blocks of one colour, or a smear strong enough that text under it cannot be read. */
enum class HideStyle { Pixelate, Blur }

/** A rectangle of the turned picture (before the crop), as fractions like [CropRect], and how it is hidden. */
data class HiddenZone(val rect: CropRect, val style: HideStyle)

/** A zone in pixels of a picture of the given size; at least one pixel, inside the picture. */
data class PixelRect(val x: Int, val y: Int, val width: Int, val height: Int)

fun pixelRectOf(rect: CropRect, width: Int, height: Int): PixelRect {
    val x = (rect.left * width).roundToInt().coerceIn(0, width - 1)
    val y = (rect.top * height).roundToInt().coerceIn(0, height - 1)
    val right = (rect.right * width).roundToInt().coerceIn(x + 1, width)
    val bottom = (rect.bottom * height).roundToInt().coerceIn(y + 1, height)
    return PixelRect(x, y, right - x, bottom - y)
}

/** How coarse the hiding is for a zone of this size: a sixth of its shorter side, so a face stays unrecognisable and a line of text unreadable. */
fun hideStrength(width: Int, height: Int): Int = max(4, min(width, height) / 6)

/** Replaces each [block] x [block] square of [pixels] (a [width] x [height] ARGB picture) by its average colour, in place. */
fun pixelate(pixels: IntArray, width: Int, height: Int, block: Int) {
    val size = max(1, block)
    var top = 0
    while (top < height) {
        val bottom = min(top + size, height)
        var left = 0
        while (left < width) {
            val right = min(left + size, width)
            var a = 0L
            var r = 0L
            var g = 0L
            var b = 0L
            for (y in top until bottom) {
                for (x in left until right) {
                    val p = pixels[y * width + x]
                    a += p ushr 24
                    r += (p shr 16) and 0xFF
                    g += (p shr 8) and 0xFF
                    b += p and 0xFF
                }
            }
            val count = ((bottom - top) * (right - left)).toLong()
            val average = ((a / count).toInt() shl 24) or ((r / count).toInt() shl 16) or ((g / count).toInt() shl 8) or (b / count).toInt()
            for (y in top until bottom) for (x in left until right) pixels[y * width + x] = average
            left = right
        }
        top = bottom
    }
}

/** Blurs [pixels] in place with three passes of a box blur of [radius] pixels (close to a Gaussian), edges held at their own colour. */
fun boxBlur(pixels: IntArray, width: Int, height: Int, radius: Int) {
    if (radius < 1) return
    val line = IntArray(max(width, height))
    val out = IntArray(max(width, height))
    repeat(3) {
        for (y in 0 until height) {
            for (x in 0 until width) line[x] = pixels[y * width + x]
            blurLine(line, width, radius, out)
            for (x in 0 until width) pixels[y * width + x] = out[x]
        }
        for (x in 0 until width) {
            for (y in 0 until height) line[y] = pixels[y * width + x]
            blurLine(line, height, radius, out)
            for (y in 0 until height) pixels[y * width + x] = out[y]
        }
    }
}

/** One row or column: each value becomes the average of the [radius] values either side, the ends counting as repeated. */
private fun blurLine(line: IntArray, n: Int, radius: Int, out: IntArray) {
    val window = 2 * radius + 1
    var a = 0L
    var r = 0L
    var g = 0L
    var b = 0L
    fun add(p: Int, sign: Int) {
        a += sign * (p ushr 24).toLong()
        r += sign * ((p shr 16) and 0xFF).toLong()
        g += sign * ((p shr 8) and 0xFF).toLong()
        b += sign * (p and 0xFF).toLong()
    }
    for (k in -radius..radius) add(line[k.coerceIn(0, n - 1)], 1)
    for (i in 0 until n) {
        out[i] = ((a / window).toInt() shl 24) or ((r / window).toInt() shl 16) or ((g / window).toInt() shl 8) or (b / window).toInt()
        add(line[(i - radius).coerceIn(0, n - 1)], -1)
        add(line[(i + radius + 1).coerceIn(0, n - 1)], 1)
    }
}
