package com.sonson.zettaiexplorer.data.archive

import com.sonson.zettaiexplorer.domain.ArchiveEntry
import com.sonson.zettaiexplorer.domain.normalizedEntryPath
import java.io.File
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.util.zip.CRC32
import java.util.zip.ZipException
import java.util.zip.ZipFile

/**
 * Zip, read with the platform's `java.util.zip` (no library). File names are read as UTF-8, and as Latin-1 when that fails (old tools wrote
 * the local code page). The platform does not check a CRC and cannot tell that an entry is password-protected: the content is checked here
 * as it is read, so a damaged or protected entry fails as a [ZipException] instead of being written as garbage.
 */
object ZipFormat : ArchiveFormat {
    override fun read(archive: File, visit: (ArchiveEntry, () -> InputStream) -> Boolean) {
        open(archive).use { zip ->
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val raw = entries.nextElement()
                val path = normalizedEntryPath(raw.name)
                val entry = if (path == null) {
                    ArchiveEntry(raw.name, raw.isDirectory, 0, raw.time.coerceAtLeast(0), unsafe = true)
                } else {
                    ArchiveEntry(path, raw.isDirectory, raw.size.coerceAtLeast(0), raw.time.coerceAtLeast(0))
                }
                if (!visit(entry) { CrcCheckedStream(zip.getInputStream(raw), raw.crc) }) return
            }
        }
    }

    private fun open(archive: File): ZipFile = try {
        ZipFile(archive, Charsets.UTF_8)
    } catch (_: IllegalArgumentException) {
        ZipFile(archive, Charsets.ISO_8859_1)
    } catch (e: ZipException) {
        throw IOException("not a readable zip", e)
    }
}

/** Throws [ZipException] at the end of the content when its CRC is not the one the archive announced ([expected] -1 = unknown). */
private class CrcCheckedStream(inner: InputStream, private val expected: Long) : FilterInputStream(inner) {
    private val crc = CRC32()

    override fun read(): Int {
        val b = super.read()
        if (b >= 0) crc.update(b) else verify()
        return b
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        val n = super.read(buffer, offset, length)
        if (n > 0) crc.update(buffer, offset, n) else if (n < 0) verify()
        return n
    }

    private fun verify() {
        if (expected != -1L && crc.value != expected) throw ZipException("damaged or password-protected entry")
    }
}
