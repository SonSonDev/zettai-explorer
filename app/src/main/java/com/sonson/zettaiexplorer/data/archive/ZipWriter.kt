package com.sonson.zettaiexplorer.data.archive

import com.sonson.zettaiexplorer.data.files.Progress
import com.sonson.zettaiexplorer.domain.uniqueName
import java.io.BufferedOutputStream
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private const val BufferBytes = 64 * 1024

/**
 * Makes a zip from files and folders (the originals are never touched). Folders are added with their content, each item under its own name at
 * the top of the archive, with its modified date. The zip is written under a hidden `.name.part` name and renamed when complete (to a free name,
 * "name (1).zip", never over another file), so a stop or a full disk leaves nothing behind. Links to folders are skipped, a file that cannot
 * be read is listed in the result and the others go on.
 */
class ZipWriter {
    private data class Item(val file: File, val entryName: String, val isDirectory: Boolean)

    fun create(
        sources: List<File>,
        destinationParent: File,
        name: String,
        isCancelled: () -> Boolean = { false },
        onProgress: (Progress) -> Unit = {},
    ): ArchiveResult {
        val items = mutableListOf<Item>()
        sources.forEach { collect(it, it.name, items) }
        val total = items.count { !it.isDirectory }
        val failures = mutableListOf<ArchiveItemFailure>()
        val temp = File(destinationParent, ".$name.part")
        temp.delete()
        var done = 0
        var cancelled = false
        try {
            ZipOutputStream(BufferedOutputStream(temp.outputStream())).use { zip ->
                for (item in items) {
                    if (isCancelled()) {
                        cancelled = true
                        break
                    }
                    if (item.isDirectory) {
                        zip.putNextEntry(ZipEntry(item.entryName + "/").apply { time = item.file.lastModified() })
                        zip.closeEntry()
                        continue
                    }
                    onProgress(Progress(done, total, item.file.name))
                    val input = try {
                        item.file.inputStream()
                    } catch (_: IOException) {
                        failures += ArchiveItemFailure(item.file.path, ArchiveFailure.Unreadable)
                        continue
                    }
                    input.use {
                        zip.putNextEntry(ZipEntry(item.entryName).apply { time = item.file.lastModified() })
                        val buffer = ByteArray(BufferBytes)
                        while (true) {
                            if (isCancelled()) {
                                cancelled = true
                                break
                            }
                            val n = it.read(buffer)
                            if (n < 0) break
                            zip.write(buffer, 0, n)
                        }
                        zip.closeEntry()
                    }
                    if (cancelled) break
                    done++
                }
            }
        } catch (_: IOException) {
            // A full disk, or a file that failed while being read: nothing half-made is kept.
            temp.delete()
            return ended(ArchiveEnd.Failed, done, total, failures)
        }
        onProgress(Progress(done, total, ""))
        if (cancelled) {
            temp.delete()
            return ended(ArchiveEnd.Cancelled, done, total, failures)
        }
        if (total > 0 && done == 0) {
            temp.delete()
            return ended(ArchiveEnd.Failed, 0, total, failures)
        }
        val final = File(destinationParent, uniqueName(name) { File(destinationParent, it).exists() })
        if (!temp.renameTo(final)) {
            temp.delete()
            return ended(ArchiveEnd.Failed, done, total, failures)
        }
        return ArchiveResult(ArchiveKind.Zip, ArchiveEnd.Completed, final.path, done, total, failures)
    }

    private fun collect(file: File, entryName: String, into: MutableList<Item>) {
        if (Files.isSymbolicLink(file.toPath()) && file.isDirectory) return
        if (file.isDirectory) {
            into += Item(file, entryName, true)
            file.listFiles()?.sortedBy { it.name }?.forEach { collect(it, "$entryName/${it.name}", into) }
        } else if (file.isFile) {
            into += Item(file, entryName, false)
        }
    }

    private fun ended(end: ArchiveEnd, done: Int, total: Int, failures: List<ArchiveItemFailure>) =
        ArchiveResult(ArchiveKind.Zip, end, null, done, total, failures)
}
