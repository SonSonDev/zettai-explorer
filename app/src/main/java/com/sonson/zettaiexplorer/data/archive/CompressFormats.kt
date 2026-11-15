package com.sonson.zettaiexplorer.data.archive

import com.sonson.zettaiexplorer.domain.ArchiveEntry
import com.sonson.zettaiexplorer.domain.normalizedEntryPath
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipException

/**
 * The formats that need Apache Commons Compress: 7z, tar (plain or compressed as a whole) and a single file compressed with gz, bz2 or xz.
 * Like the zip, each only walks its entries; the extractor holds the safety rules. A content that fails while it is read (a bad checksum, a
 * truncated stream, a password) surfaces as a [ZipException], which the extractor reports as a damaged or protected entry.
 */

/** The most memory a decompressor may ask for its dictionary (KiB): a bigger one is refused as unreadable instead of exhausting the heap. */
private const val MemoryLimitKiB = 96 * 1024

/** An entry's content, read so a failure is a [ZipException] and closing it never closes the archive being walked. */
private class GuardedStream(inner: InputStream) : FilterInputStream(inner) {
    override fun read(): Int = try {
        super.read()
    } catch (e: IOException) {
        throw damaged(e)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int = try {
        super.read(buffer, offset, length)
    } catch (e: IOException) {
        throw damaged(e)
    }

    override fun close() {
        // The walk owns the archive stream.
    }

    private fun damaged(cause: IOException) = ZipException("damaged or password-protected entry").also { it.initCause(cause) }
}

/** 7z. Names are always UTF-16 in the format, so there is no charset to guess. */
object SevenZipFormat : ArchiveFormat {
    override fun read(archive: File, visit: (ArchiveEntry, () -> InputStream) -> Boolean) {
        SevenZFile.builder().setFile(archive).setMaxMemoryLimitKiB(MemoryLimitKiB).get().use { sevenZ ->
            while (true) {
                val raw = sevenZ.nextEntry ?: return
                val path = normalizedEntryPath(raw.name)
                val modified = if (raw.hasLastModifiedDate) raw.lastModifiedDate.time.coerceAtLeast(0) else 0L
                val entry = if (path == null || raw.isAntiItem) {
                    ArchiveEntry(raw.name, raw.isDirectory, 0, modified, unsafe = true)
                } else {
                    ArchiveEntry(path, raw.isDirectory, raw.size.coerceAtLeast(0), modified)
                }
                if (!visit(entry) { GuardedStream(sevenZ.getInputStream(raw)) }) return
            }
        }
    }
}

/** How a tar, or a single file, is compressed as a whole. */
enum class WholeCompression { None, Gzip, Bzip2, Xz }

private fun decompress(raw: InputStream, compression: WholeCompression): InputStream = when (compression) {
    WholeCompression.None -> raw
    WholeCompression.Gzip -> GzipCompressorInputStream(raw)
    WholeCompression.Bzip2 -> BZip2CompressorInputStream(raw)
    WholeCompression.Xz -> XZCompressorInputStream(raw, false, MemoryLimitKiB)
}

/** A tar, optionally gzip, bzip2 or xz compressed as a whole (`.tar.gz`, `.tgz`...). Links and device files are refused as unsafe entries. */
class TarFormat(private val compression: WholeCompression) : ArchiveFormat {
    override fun read(archive: File, visit: (ArchiveEntry, () -> InputStream) -> Boolean) {
        BufferedInputStream(archive.inputStream()).use { raw ->
            TarArchiveInputStream(decompress(raw, compression)).use { tar ->
                while (true) {
                    val item = tar.nextEntry ?: return
                    val path = normalizedEntryPath(item.name)
                    val modified = item.lastModifiedDate.time.coerceAtLeast(0)
                    val entry = when {
                        path == null -> ArchiveEntry(item.name, item.isDirectory, 0, modified, unsafe = true)
                        item.isDirectory -> ArchiveEntry(path, true, 0, modified)
                        item.isRegular() -> ArchiveEntry(path, false, item.size.coerceAtLeast(0), modified)
                        else -> ArchiveEntry(item.name, false, 0, modified, unsafe = true)
                    }
                    if (!visit(entry) { GuardedStream(tar) }) return
                }
            }
        }
    }

    private fun TarArchiveEntry.isRegular() = isFile && !isSymbolicLink && !isLink
}

/** One file compressed with gz, bz2 or xz: an archive of a single entry, named like the file without its extension. */
class SingleFileFormat(private val compression: WholeCompression) : ArchiveFormat {
    override fun read(archive: File, visit: (ArchiveEntry, () -> InputStream) -> Boolean) {
        val name = normalizedEntryPath(archive.nameWithoutExtension) ?: "file"
        BufferedInputStream(archive.inputStream()).use { raw ->
            val stream = decompress(raw, compression)
            // The size is not stored (or not reliably), so it is unknown here: the free-space check cannot count it.
            visit(ArchiveEntry(name, false, 0, archive.lastModified())) { GuardedStream(stream) }
        }
    }
}
