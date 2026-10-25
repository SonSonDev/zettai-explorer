package com.sonson.zettaiexplorer.domain

/** The three sliders of the editor, each from -100 to 100 with 0 meaning "as it is". */
data class ColorAdjust(val brightness: Int = 0, val contrast: Int = 0, val saturation: Int = 0) {
    val isNeutral: Boolean get() = this == ColorAdjust()

    companion object {
        const val Range = 100
    }
}

/** A preset look applied before the sliders. */
enum class PhotoFilter { None, Mono, Sepia, Vivid, Warm, Cool, Fade }

/**
 * The colour change as a 4 x 5 matrix in the platform's `ColorMatrix` layout (row-major, red green blue alpha rows, the last column an
 * offset on the 0 to 255 scale), or null when nothing changes. The filter is applied first, then the sliders. Kept as plain numbers so
 * the same matrix draws the live preview and the saved picture, and so it can be tested without the platform.
 */
fun colorMatrixOf(adjust: ColorAdjust, filter: PhotoFilter): FloatArray? {
    if (adjust.isNeutral && filter == PhotoFilter.None) return null
    var matrix = filterMatrix(filter)
    if (adjust.saturation != 0) matrix = then(matrix, saturationMatrix(1f + adjust.saturation / ColorAdjust.Range.toFloat()))
    if (adjust.contrast != 0) matrix = then(matrix, contrastMatrix(1f + adjust.contrast / ColorAdjust.Range.toFloat()))
    if (adjust.brightness != 0) matrix = then(matrix, brightnessMatrix(adjust.brightness * BrightnessStep))
    return matrix
}

/** The matrix that does [first], then [second]. */
internal fun then(first: FloatArray, second: FloatArray): FloatArray {
    val out = FloatArray(20)
    for (row in 0 until 4) {
        for (column in 0 until 5) {
            var sum = if (column == 4) second[row * 5 + 4] else 0f
            for (k in 0 until 4) sum += second[row * 5 + k] * first[k * 5 + column]
            out[row * 5 + column] = sum
        }
    }
    return out
}

/** The colour [matrix] gives to (red, green, blue), each 0 to 255, clamped like the platform does. */
internal fun applyColorMatrix(matrix: FloatArray, red: Float, green: Float, blue: Float): Triple<Float, Float, Float> {
    fun channel(row: Int) = (matrix[row * 5] * red + matrix[row * 5 + 1] * green + matrix[row * 5 + 2] * blue + matrix[row * 5 + 4]).coerceIn(0f, 255f)
    return Triple(channel(0), channel(1), channel(2))
}

/** Full brightness (100) adds this much on the 0 to 255 scale. */
private const val BrightnessStep = 1.5f

private const val LumRed = 0.2126f
private const val LumGreen = 0.7152f
private const val LumBlue = 0.0722f

private fun identity() = floatArrayOf(
    1f, 0f, 0f, 0f, 0f,
    0f, 1f, 0f, 0f, 0f,
    0f, 0f, 1f, 0f, 0f,
    0f, 0f, 0f, 1f, 0f,
)

private fun saturationMatrix(s: Float): FloatArray {
    val r = (1f - s) * LumRed
    val g = (1f - s) * LumGreen
    val b = (1f - s) * LumBlue
    return floatArrayOf(
        r + s, g, b, 0f, 0f,
        r, g + s, b, 0f, 0f,
        r, g, b + s, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )
}

/** Stretches the values around the middle grey. */
private fun contrastMatrix(c: Float): FloatArray {
    val offset = 127.5f * (1f - c)
    return floatArrayOf(
        c, 0f, 0f, 0f, offset,
        0f, c, 0f, 0f, offset,
        0f, 0f, c, 0f, offset,
        0f, 0f, 0f, 1f, 0f,
    )
}

private fun brightnessMatrix(offset: Float): FloatArray = identity().also {
    it[4] = offset
    it[9] = offset
    it[14] = offset
}

private fun scaleMatrix(red: Float, green: Float, blue: Float): FloatArray = identity().also {
    it[0] = red
    it[6] = green
    it[12] = blue
}

private fun filterMatrix(filter: PhotoFilter): FloatArray = when (filter) {
    PhotoFilter.None -> identity()
    PhotoFilter.Mono -> saturationMatrix(0f)
    PhotoFilter.Sepia -> floatArrayOf(
        0.393f, 0.769f, 0.189f, 0f, 0f,
        0.349f, 0.686f, 0.168f, 0f, 0f,
        0.272f, 0.534f, 0.131f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )
    PhotoFilter.Vivid -> then(saturationMatrix(1.4f), contrastMatrix(1.1f))
    PhotoFilter.Warm -> scaleMatrix(1.08f, 1f, 0.9f)
    PhotoFilter.Cool -> scaleMatrix(0.9f, 1f, 1.08f)
    PhotoFilter.Fade -> then(then(saturationMatrix(0.8f), contrastMatrix(0.85f)), brightnessMatrix(18f))
}
