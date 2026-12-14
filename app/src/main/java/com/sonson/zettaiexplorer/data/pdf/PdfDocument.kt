package com.sonson.zettaiexplorer.data.pdf

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.core.graphics.createBitmap
import com.sonson.zettaiexplorer.domain.boundedRenderWidth
import com.sonson.zettaiexplorer.domain.scaledPageHeight
import java.io.File
import java.io.IOException

/**
 * An open PDF. `PdfRenderer` allows one open page at a time and is not thread-safe, so every access goes through
 * [lock]; calls are blocking and meant to run on an I/O dispatcher.
 */
class PdfDocument private constructor(
    private val descriptor: ParcelFileDescriptor,
    private val renderer: PdfRenderer,
) {
    private val lock = Any()
    private var closed = false

    val pageCount: Int = renderer.pageCount

    /** Renders page [index] to a white-backed bitmap [widthPx] wide, or null if the document was closed meanwhile. */
    fun render(index: Int, widthPx: Int): Bitmap? = synchronized(lock) {
        if (closed) return null
        renderer.openPage(index).use { page ->
            val width = boundedRenderWidth(widthPx, page.width.toFloat() / page.height.coerceAtLeast(1))
            val height = scaledPageHeight(width, page.width, page.height).coerceAtLeast(1)
            val bitmap = createBitmap(width, height) // ARGB_8888
            bitmap.eraseColor(Color.WHITE) // pages are transparent by default
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bitmap
        }
    }

    /** Width / height of page [index] (points), or null if closed. */
    fun aspectRatio(index: Int): Float? = synchronized(lock) {
        if (closed) return null
        renderer.openPage(index).use { page -> page.width.toFloat() / page.height.coerceAtLeast(1) }
    }

    fun close() {
        synchronized(lock) {
            if (closed) return
            closed = true
            renderer.close()
            descriptor.close()
        }
    }

    companion object {
        /**
         * @throws IOException if the file is missing or not a valid PDF
         * @throws SecurityException if the PDF is password-protected (unsupported)
         */
        fun open(file: File): PdfDocument {
            val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            return try {
                PdfDocument(descriptor, PdfRenderer(descriptor))
            } catch (e: IOException) {
                descriptor.close()
                throw e
            } catch (e: SecurityException) {
                descriptor.close()
                throw e
            }
        }
    }
}
