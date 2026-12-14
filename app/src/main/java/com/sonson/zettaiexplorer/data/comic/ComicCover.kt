package com.sonson.zettaiexplorer.data.comic

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.key.Keyer
import coil3.request.Options
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path.Companion.toOkioPath

/** The cover of the comic at [path]: its first page. The date and size are part of it, so a replaced file gets a new cover. */
data class ComicCover(val path: String, val modifiedMillis: Long, val sizeBytes: Long)

private fun ComicCover.cacheKey() = "comiccover:$path:$modifiedMillis:$sizeBytes"

class ComicCoverKeyer : Keyer<ComicCover> {
    override fun key(data: ComicCover, options: Options): String = data.cacheKey()
}

/** Wide enough for a wall cell on a dense tablet. */
private const val CoverWidthPx = 400

/**
 * Loads a [ComicCover]: the first page reduced to [CoverWidthPx] and kept as a small JPEG in the app's cache, so an archive is
 * opened once. A comic with no readable page throws, and the wall keeps its placeholder.
 */
class ComicCoverFetcher(private val context: Context, private val data: ComicCover) : Fetcher {
    override suspend fun fetch(): FetchResult = withContext(Dispatchers.IO) {
        val folder = File(context.cacheDir, "comic-covers").apply { mkdirs() }
        val hash = MessageDigest.getInstance("SHA-1").digest(data.cacheKey().toByteArray()).joinToString("") { "%02x".format(it) }
        val cached = File(folder, "$hash.jpg")
        if (!cached.isFile) write(cached)
        SourceFetchResult(ImageSource(cached.toOkioPath(), FileSystem.SYSTEM), mimeType = "image/jpeg", dataSource = DataSource.DISK)
    }

    private fun write(target: File) {
        val book = ComicBook.open(File(data.path))
        val bytes = try {
            book.page(0)
        } finally {
            book.close()
        } ?: throw IOException("No cover in ${data.path}")
        val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(bytes))) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val width = info.size.width
            if (width > CoverWidthPx) {
                val height = (info.size.height.toLong() * CoverWidthPx / width).toInt().coerceAtLeast(1)
                // A very tall first page (a webtoon) is cut down as a whole rather than decoded huge.
                decoder.setTargetSize(CoverWidthPx, height)
            }
        }
        // Written aside then renamed: a cover cut short is never read.
        val part = File.createTempFile("cover", ".part", target.parentFile)
        try {
            part.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            if (!part.renameTo(target) && !target.isFile) throw IOException("cannot keep the cover of ${data.path}")
        } finally {
            part.delete()
            bitmap.recycle()
        }
    }

    class Factory(private val context: Context) : Fetcher.Factory<ComicCover> {
        override fun create(data: ComicCover, options: Options, imageLoader: ImageLoader): Fetcher = ComicCoverFetcher(context, data)
    }
}
