package com.sonson.zettaiexplorer.data.images

import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.domain.GeoPoint
import com.sonson.zettaiexplorer.domain.MediaDetails
import com.sonson.zettaiexplorer.domain.cameraName
import com.sonson.zettaiexplorer.domain.exposureLine
import com.sonson.zettaiexplorer.domain.parseExifDate
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/** Reads what a picture or a video says about itself (size, shape, camera, place) without decoding it. Nothing here writes. */
class MediaDetailsReader(private val io: CoroutineDispatcher) {
    suspend fun read(file: File, type: FileType): MediaDetails = withContext(io) {
        val base = MediaDetails(file.path, file.length(), file.lastModified())
        when (type) {
            FileType.Video -> video(file, base)
            else -> picture(file, base)
        }
    }

    @Suppress("DEPRECATION") // the platform has no newer name for the ISO tag
    private fun picture(file: File, base: MediaDetails): MediaDetails {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        val exif = try {
            ExifInterface(file.path)
        } catch (_: IOException) {
            null
        }
        // Sideways storage: the sensor's width and height are swapped by the orientation tag.
        val sideways = exif?.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) in SidewaysOrientations
        val known = bounds.outWidth > 0 && bounds.outHeight > 0
        val coordinates = FloatArray(2)
        val located = exif?.getLatLong(coordinates) == true
        return base.copy(
            width = if (!known) null else if (sideways) bounds.outHeight else bounds.outWidth,
            height = if (!known) null else if (sideways) bounds.outWidth else bounds.outHeight,
            takenMillis = exif?.let { parseExifDate(it.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL) ?: it.getAttribute(ExifInterface.TAG_DATETIME)) },
            camera = exif?.let { cameraName(it.getAttribute(ExifInterface.TAG_MAKE), it.getAttribute(ExifInterface.TAG_MODEL)) },
            exposure = exif?.let {
                exposureLine(
                    seconds = it.getAttributeDouble(ExifInterface.TAG_EXPOSURE_TIME, 0.0).takeIf { value -> value > 0.0 },
                    fNumber = it.getAttributeDouble(ExifInterface.TAG_F_NUMBER, 0.0).takeIf { value -> value > 0.0 },
                    focalMillimetres = it.getAttributeDouble(ExifInterface.TAG_FOCAL_LENGTH, 0.0).takeIf { value -> value > 0.0 },
                    iso = it.getAttributeInt(ExifInterface.TAG_ISO_SPEED_RATINGS, 0).takeIf { value -> value > 0 },
                )
            },
            location = if (located) GeoPoint(coordinates[0].toDouble(), coordinates[1].toDouble()) else null,
        )
    }

    private fun video(file: File, base: MediaDetails): MediaDetails {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.path)
            fun number(key: Int) = retriever.extractMetadata(key)?.toLongOrNull()
            val turned = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION) in setOf(90L, 270L)
            val width = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toInt()
            val height = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toInt()
            base.copy(
                width = if (turned) height else width,
                height = if (turned) width else height,
                durationMillis = number(MediaMetadataRetriever.METADATA_KEY_DURATION),
            )
        } catch (_: RuntimeException) {
            base
        } finally {
            retriever.release()
        }
    }

    private companion object {
        val SidewaysOrientations = setOf(
            ExifInterface.ORIENTATION_TRANSPOSE, ExifInterface.ORIENTATION_ROTATE_90,
            ExifInterface.ORIENTATION_TRANSVERSE, ExifInterface.ORIENTATION_ROTATE_270,
        )
    }
}
