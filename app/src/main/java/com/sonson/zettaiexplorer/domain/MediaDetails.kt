package com.sonson.zettaiexplorer.domain

import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** A place on Earth in decimal degrees. */
data class GeoPoint(val latitude: Double, val longitude: Double)

/** What the details panel shows about one picture or video; every field the file does not have is null. */
data class MediaDetails(
    val path: String,
    val sizeBytes: Long,
    val modifiedMillis: Long,
    val width: Int? = null,
    val height: Int? = null,
    val durationMillis: Long? = null,
    /** When it was taken, from the picture's own metadata (not the file's date). */
    val takenMillis: Long? = null,
    val camera: String? = null,
    /** Shutter, aperture, focal length and ISO on one line, as the camera recorded them. */
    val exposure: String? = null,
    val location: GeoPoint? = null,
)

/** "1/250 s" for a fast shutter, "2 s" or "1.3 s" for a slow one; null for a missing or impossible value. */
fun formatExposure(seconds: Double?): String? {
    if (seconds == null || seconds <= 0.0) return null
    if (seconds < 0.95) return "1/${(1.0 / seconds).roundToInt()} s"
    return trimmed(seconds) + " s"
}

/** "f/1.8", "f/2". */
fun formatAperture(fNumber: Double?): String? = fNumber?.takeIf { it > 0.0 }?.let { "f/" + trimmed(it) }

/** "4.2 mm". */
fun formatFocalLength(millimetres: Double?): String? = millimetres?.takeIf { it > 0.0 }?.let { trimmed(it) + " mm" }

/** "48.8567° N, 2.3522° E": four decimals (about 10 m), the hemisphere as a letter. */
fun formatCoordinates(point: GeoPoint): String {
    val latitude = String.format(Locale.ROOT, "%.4f", abs(point.latitude))
    val longitude = String.format(Locale.ROOT, "%.4f", abs(point.longitude))
    return "$latitude° ${if (point.latitude >= 0) "N" else "S"}, $longitude° ${if (point.longitude >= 0) "E" else "W"}"
}

/** The camera's make and model as one name, without saying the make twice ("Canon EOS R5", not "Canon Canon EOS R5"). */
fun cameraName(make: String?, model: String?): String? {
    val maker = make?.trim().orEmpty()
    val named = model?.trim().orEmpty()
    return when {
        named.isEmpty() -> maker.ifEmpty { null }
        maker.isEmpty() || named.startsWith(maker, ignoreCase = true) -> named
        else -> "$maker $named"
    }
}

/** The settings line: the parts that exist, in a fixed order, joined with a dot; null when there are none. */
fun exposureLine(seconds: Double?, fNumber: Double?, focalMillimetres: Double?, iso: Int?): String? =
    listOfNotNull(formatExposure(seconds), formatAperture(fNumber), formatFocalLength(focalMillimetres), iso?.takeIf { it > 0 }?.let { "ISO $it" })
        .joinToString(" · ")
        .ifEmpty { null }

/** A date as the camera writes it ("2026:10:20 08:15:00", local time) in milliseconds; null when it is not in that shape. */
fun parseExifDate(text: String?): Long? {
    if (text.isNullOrBlank()) return null
    val format = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.ROOT).apply { isLenient = false }
    return format.parse(text.trim(), ParsePosition(0))?.time
}

private fun trimmed(value: Double): String {
    val text = String.format(Locale.ROOT, "%.1f", value)
    return if (text.endsWith(".0")) text.dropLast(2) else text
}
