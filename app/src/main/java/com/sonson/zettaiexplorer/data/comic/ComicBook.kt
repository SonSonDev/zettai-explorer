package com.sonson.zettaiexplorer.data.comic

import com.sonson.zettaiexplorer.domain.comicPageNames
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipException
import java.util.zip.ZipFile

/** A page is never read beyond this: a picture this big is a mistake or a trap. */
private const val MaxPageBytes = 64 * 1024 * 1024
private const val MaxInfoBytes = 1024 * 1024

/**
 * An open comic archive (zip): its pages are read one at a time, nothing is extracted to disk. Calls block and are meant for an
 * I/O dispatcher.
 */
class ComicBook private constructor(
    private val zip: ZipFile,
    private val names: List<String>,
    private val maxPageBytes: Int,
    private val infoName: String?,
) {
    private val lock = Any()
    private var closed = false

    val pageCount: Int = names.size

    /** The archive entries that are pages, in reading order. */
    val pageNames: List<String> get() = names

    /** The picture of page [index], or null when it cannot be read (damaged, protected, too big) or the book is closed. */
    fun page(index: Int): ByteArray? = synchronized(lock) {
        if (closed) return null
        val entry = zip.getEntry(names.getOrNull(index) ?: return null) ?: return null
        try {
            zip.getInputStream(entry).use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    if (out.size() + count > maxPageBytes) return null
                    out.write(buffer, 0, count)
                }
                out.toByteArray()
            }
        } catch (_: IOException) {
            null
        }
    }

    /** The text of the archive's `ComicInfo.xml`, or null when there is none (or it is unreadable or absurdly big). */
    fun info(): String? = synchronized(lock) {
        if (closed) return null
        val entry = zip.getEntry(infoName ?: return null) ?: return null
        try {
            zip.getInputStream(entry).use { input ->
                val bytes = input.readNBytes(MaxInfoBytes + 1)
                if (bytes.size > MaxInfoBytes) null else String(bytes, Charsets.UTF_8)
            }
        } catch (_: IOException) {
            null
        }
    }

    /** Reads the start of page [index] (its header, say) without loading it whole; null when it cannot be read. */
    fun <T> readPage(index: Int, read: (InputStream) -> T): T? = synchronized(lock) {
        if (closed) return null
        val entry = zip.getEntry(names.getOrNull(index) ?: return null) ?: return null
        try {
            zip.getInputStream(entry).use(read)
        } catch (_: IOException) {
            null
        }
    }

    fun close() {
        synchronized(lock) {
            if (closed) return
            closed = true
            zip.close()
        }
    }

    companion object {
        /** @throws IOException when the file is missing or is not a zip. */
        fun open(file: File, maxPageBytes: Int = MaxPageBytes): ComicBook {
            val zip = openComicZip(file)
            val names = zip.entries().asSequence().filterNot { it.isDirectory }.map { it.name }.toList()
            // At the root as a rule; some tools nest everything in one folder.
            val info = names.filter { it.substringAfterLast('/').equals("ComicInfo.xml", ignoreCase = true) }.minByOrNull { it.length }
            return ComicBook(zip, comicPageNames(names), maxPageBytes, info)
        }

    }
}

/** Opens a comic zip; old tools wrote the local code page in the names, read as Latin-1 when they are not UTF-8. */
internal fun openComicZip(file: File): ZipFile = try {
    openZip(file, Charsets.UTF_8)
} catch (_: IllegalArgumentException) {
    openZip(file, Charsets.ISO_8859_1)
}

private fun openZip(file: File, charset: java.nio.charset.Charset): ZipFile = try {
    ZipFile(file, charset)
} catch (e: ZipException) {
    throw IOException("not a readable zip", e)
}
