package com.sonson.zettaiexplorer.data.audio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import androidx.core.net.toUri
import com.sonson.zettaiexplorer.domain.coverSize
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/** Turns a picture the user chose (a content address from the system picker) into the bytes of an embedded cover. */
class CoverImage(private val context: Context, private val io: CoroutineDispatcher) {
    /**
     * The picture reduced to [com.sonson.zettaiexplorer.domain.CoverMaxSide] on its longest side and encoded as JPEG (transparent parts
     * become white: JPEG has no alpha). Null when it cannot be read as a picture.
     */
    suspend fun prepare(address: String): ByteArray? = withContext(io) {
        try {
            val source = ImageDecoder.createSource(context.contentResolver, address.toUri())
            val decoded = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val size = coverSize(info.size.width, info.size.height)
                decoder.setTargetSize(size.width, size.height)
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
            val flat = Bitmap.createBitmap(decoded.width, decoded.height, Bitmap.Config.ARGB_8888)
            Canvas(flat).apply { drawColor(android.graphics.Color.WHITE); drawBitmap(decoded, 0f, 0f, null) }
            decoded.recycle()
            val out = ByteArrayOutputStream()
            val ok = flat.compress(Bitmap.CompressFormat.JPEG, JpegQuality, out)
            flat.recycle()
            if (ok) out.toByteArray() else null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // An unreadable file, a format the platform cannot decode, a picture too big for memory: all mean "not a usable cover".
            null
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    private companion object {
        const val JpegQuality = 90
    }
}
