package com.sonson.zettaiexplorer.data.images

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import com.sonson.zettaiexplorer.domain.HiddenZone
import com.sonson.zettaiexplorer.domain.HideStyle
import com.sonson.zettaiexplorer.domain.ImageEdit
import com.sonson.zettaiexplorer.domain.boxBlur
import com.sonson.zettaiexplorer.domain.colorMatrixOf
import com.sonson.zettaiexplorer.domain.hideStrength
import com.sonson.zettaiexplorer.domain.pixelRectOf
import com.sonson.zettaiexplorer.domain.pixelate
import com.sonson.zettaiexplorer.domain.PixelSize
import com.sonson.zettaiexplorer.domain.SaveFormat
import com.sonson.zettaiexplorer.domain.outputSize
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.math.max
import kotlin.math.roundToInt

/** A picture decoded for the editor's screen: [preview] is at most as big as asked, [size] is the real size as it is shown. */
class OpenedImage(val preview: Bitmap, val size: PixelSize, val hasLocation: Boolean = false)

enum class SaveFailure { Unreadable, TooBig, CouldNotWrite }

sealed interface SaveOutcome {
    data object Saved : SaveOutcome
    data class Failed(val reason: SaveFailure) : SaveOutcome
}

/** What the editor's screen asks of the image work; the platform one is [ImageEditor], a test puts a fake in its place. */
interface ImageEditing {
    /** Reads [file] for the screen, at most [maxSide] on its longer side. Null when it cannot be read. */
    suspend fun open(file: File, maxSide: Int): OpenedImage?

    /** [source] turned and flipped as [edit] says, nothing cut. */
    fun turned(source: Bitmap, edit: ImageEdit): Bitmap

    /** A copy of [source] with each of [zones] pixelated or blurred, or [source] itself when there is none. */
    fun hidden(source: Bitmap, zones: List<HiddenZone>): Bitmap

    /** Writes [source] with [edit] applied to [target] in [format]; see [ImageEditor.save]. */
    suspend fun save(source: File, edit: ImageEdit, format: SaveFormat, target: File, keepDate: Boolean = true, withLocation: Boolean = true): SaveOutcome
}

/**
 * The editor's image work, on the platform's own decoder and encoder: nothing here touches the picture it reads. A saved picture is written
 * under a hidden ".part" name next to its destination and renamed when complete, so no one ever sees half of one.
 */
class ImageEditor(private val io: CoroutineDispatcher) : ImageEditing {
    /** Reads [file] for the screen, at most [maxSide] on its longer side. Null when it cannot be read. */
    override suspend fun open(file: File, maxSide: Int): OpenedImage? = withContext(io) {
        try {
            var stored = PixelSize(1, 1)
            val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
                stored = PixelSize(info.size.width, info.size.height)
                val longest = max(stored.width, stored.height)
                if (longest > maxSide) {
                    val scale = maxSide.toFloat() / longest
                    decoder.setTargetSize((stored.width * scale).roundToInt().coerceAtLeast(1), (stored.height * scale).roundToInt().coerceAtLeast(1))
                }
                // Software, so the pixels can be turned and cut; the decoder also applies the picture's EXIF orientation.
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
            // The stored size can be the sensor's, before the orientation: what is shown is what the decoder returned.
            val sideways = (stored.width > stored.height) != (bitmap.width > bitmap.height) && stored.width != stored.height
            OpenedImage(bitmap, if (sideways) PixelSize(stored.height, stored.width) else stored, hasLocation(file))
        } catch (_: IOException) {
            null
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    /** Whether the picture carries the place it was taken, which a copy can leave out. */
    private fun hasLocation(file: File): Boolean = try {
        ExifInterface(file.path).getLatLong(FloatArray(2))
    } catch (_: IOException) {
        false
    }

    /** [source] turned and flipped as [edit] says, nothing cut: the picture the crop frame is drawn over. Returns [source] itself when unchanged. */
    override fun turned(source: Bitmap, edit: ImageEdit): Bitmap {
        if (edit.quarterTurns == 0 && !edit.mirrored) return source
        val matrix = Matrix()
        if (edit.mirrored) matrix.postScale(-1f, 1f)
        matrix.postRotate(edit.quarterTurns * 90f)
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    /** [source] with the whole of [edit] applied: the turn and flip, the crop, the resize, then the colour. */
    fun apply(source: Bitmap, edit: ImageEdit): Bitmap {
        val shaped = reshaped(source, edit)
        val matrix = colorMatrixOf(edit.adjust, edit.filter) ?: return shaped
        val tinted = Bitmap.createBitmap(shaped.width, shaped.height, Bitmap.Config.ARGB_8888)
        val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(ColorMatrix(matrix)) }
        Canvas(tinted).drawBitmap(shaped, 0f, 0f, paint)
        if (shaped !== source) shaped.recycle()
        return tinted
    }

    /** A copy of [source] with each of [zones] pixelated or blurred, or [source] itself when there is none. */
    override fun hidden(source: Bitmap, zones: List<HiddenZone>): Bitmap {
        if (zones.isEmpty()) return source
        val copy = source.copy(Bitmap.Config.ARGB_8888, true)
        for (zone in zones) {
            val area = pixelRectOf(zone.rect, copy.width, copy.height)
            val pixels = IntArray(area.width * area.height)
            copy.getPixels(pixels, 0, area.width, area.x, area.y, area.width, area.height)
            val strength = hideStrength(area.width, area.height)
            when (zone.style) {
                HideStyle.Pixelate -> pixelate(pixels, area.width, area.height, strength)
                HideStyle.Blur -> boxBlur(pixels, area.width, area.height, strength)
            }
            copy.setPixels(pixels, 0, area.width, area.x, area.y, area.width, area.height)
        }
        return copy
    }

    /** The turn and flip, the crop, then the resize: what changes the shape of the picture and not its colours. */
    private fun reshaped(source: Bitmap, edit: ImageEdit): Bitmap {
        val rotated = turned(source, edit)
        val turned = hidden(rotated, edit.zones)
        if (turned !== rotated && rotated !== source) rotated.recycle()
        val crop = edit.crop
        val x = (crop.left * turned.width).roundToInt().coerceIn(0, turned.width - 1)
        val y = (crop.top * turned.height).roundToInt().coerceIn(0, turned.height - 1)
        val width = (crop.width * turned.width).roundToInt().coerceIn(1, turned.width - x)
        val height = (crop.height * turned.height).roundToInt().coerceIn(1, turned.height - y)
        val cropped = if (x == 0 && y == 0 && width == turned.width && height == turned.height) turned else Bitmap.createBitmap(turned, x, y, width, height)
        if (cropped !== turned && turned !== source) turned.recycle()
        val target = outputSize(PixelSize(source.width, source.height), edit)
        if (target.width == cropped.width && target.height == cropped.height) return cropped
        val scaled = Bitmap.createScaledBitmap(cropped, target.width, target.height, true)
        if (scaled !== cropped && cropped !== source) cropped.recycle()
        return scaled
    }

    /**
     * Writes [source] with [edit] applied to [target] in [format] (the picture is read again at full size, up to [MaxPixels]). The copy
     * keeps the original's metadata (date, camera, place) without its orientation, which is now in the pixels, and, when [keepDate], its
     * modification date, so a copy lies next to the original in the Gallery. A picture that replaces its original takes the date of the
     * edit instead: its thumbnails are cached by path and date and must not stay out of date.
     */
    override suspend fun save(
        source: File,
        edit: ImageEdit,
        format: SaveFormat,
        target: File,
        keepDate: Boolean,
        withLocation: Boolean,
    ): SaveOutcome = withContext(io) {
        val part = File(target.parentFile, ".${target.name}.part")
        try {
            val full = ImageDecoder.decodeBitmap(ImageDecoder.createSource(source)) { decoder, info, _ ->
                val pixels = info.size.width.toLong() * info.size.height
                if (pixels > MaxPixels) {
                    val scale = Math.sqrt(MaxPixels.toDouble() / pixels)
                    decoder.setTargetSize((info.size.width * scale).roundToInt().coerceAtLeast(1), (info.size.height * scale).roundToInt().coerceAtLeast(1))
                }
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
            val result = apply(full, edit)
            part.outputStream().buffered().use { stream ->
                val encoded = when (format) {
                    SaveFormat.Jpeg -> result.compress(Bitmap.CompressFormat.JPEG, JpegQuality, stream)
                    SaveFormat.Png -> result.compress(Bitmap.CompressFormat.PNG, 100, stream)
                    SaveFormat.Webp -> result.compress(Bitmap.CompressFormat.WEBP_LOSSY, JpegQuality, stream)
                }
                if (!encoded) return@withContext SaveOutcome.Failed(SaveFailure.CouldNotWrite)
            }
            if (format == SaveFormat.Jpeg) copyMetadata(source, part, withLocation)
            if (keepDate) part.setLastModified(source.lastModified())
            if (!part.renameTo(target)) return@withContext SaveOutcome.Failed(SaveFailure.CouldNotWrite)
            SaveOutcome.Saved
        } catch (_: OutOfMemoryError) {
            SaveOutcome.Failed(SaveFailure.TooBig)
        } catch (_: ImageDecoder.DecodeException) {
            SaveOutcome.Failed(SaveFailure.Unreadable)
        } catch (_: IOException) {
            SaveOutcome.Failed(SaveFailure.CouldNotWrite)
        } finally {
            if (part.exists()) part.delete()
        }
    }

    /** Copies what the camera wrote (best effort: a picture without metadata, or one the platform cannot rewrite, is saved without it). */
    private fun copyMetadata(from: File, to: File, withLocation: Boolean) {
        try {
            val read = ExifInterface(from.path)
            val write = ExifInterface(to.path)
            val tags = if (withLocation) CameraTags + LocationTags else CameraTags
            for (tag in tags) read.getAttribute(tag)?.let { write.setAttribute(tag, it) }
            write.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
            write.saveAttributes()
        } catch (_: IOException) {
            // A copy without metadata is still a good copy.
        }
    }

    private companion object {
        /** Above this many pixels a picture is decoded smaller to fit in memory (about 64 megapixels, the largest phone cameras). */
        const val MaxPixels = 64_000_000L
        const val JpegQuality = 92

        @Suppress("DEPRECATION") // the platform has no newer name for the ISO tag
        val CameraTags = listOf(
            ExifInterface.TAG_DATETIME, ExifInterface.TAG_DATETIME_ORIGINAL, ExifInterface.TAG_DATETIME_DIGITIZED,
            ExifInterface.TAG_MAKE, ExifInterface.TAG_MODEL, ExifInterface.TAG_SOFTWARE, ExifInterface.TAG_EXPOSURE_TIME,
            ExifInterface.TAG_F_NUMBER, ExifInterface.TAG_ISO_SPEED_RATINGS, ExifInterface.TAG_FOCAL_LENGTH,
            ExifInterface.TAG_FLASH, ExifInterface.TAG_WHITE_BALANCE,
        )

        val LocationTags = listOf(
            ExifInterface.TAG_GPS_LATITUDE, ExifInterface.TAG_GPS_LATITUDE_REF, ExifInterface.TAG_GPS_LONGITUDE,
            ExifInterface.TAG_GPS_LONGITUDE_REF, ExifInterface.TAG_GPS_ALTITUDE, ExifInterface.TAG_GPS_ALTITUDE_REF,
            ExifInterface.TAG_GPS_TIMESTAMP, ExifInterface.TAG_GPS_DATESTAMP, ExifInterface.TAG_GPS_PROCESSING_METHOD,
        )
    }
}
