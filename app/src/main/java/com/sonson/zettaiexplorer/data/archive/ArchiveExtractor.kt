package com.sonson.zettaiexplorer.data.archive

import com.sonson.zettaiexplorer.data.files.Progress
import com.sonson.zettaiexplorer.domain.ArchiveEntry
import com.sonson.zettaiexplorer.domain.isSelectedOrInside
import com.sonson.zettaiexplorer.domain.relativeToSelection
import com.sonson.zettaiexplorer.domain.safeDestination
import com.sonson.zettaiexplorer.domain.uniqueName
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipException

private const val BufferBytes = 64 * 1024

/**
 * Extracts an archive of any [ArchiveFormat] into a new folder. The rules, once for every format: nothing is written outside the folder (an
 * entry that would is refused and reported), the free space is checked first, nothing is ever overwritten (the folder gets a free name, "name (1)"),
 * and the result is built in a hidden `.name.part` folder renamed only when complete, so a stop or a crash leaves no half-extracted folder under
 * its real name. One bad entry does not stop the others; it is listed in the result.
 */
class ArchiveExtractor(
    private val format: ArchiveFormat,
    private val freeSpace: (File) -> Long = { it.usableSpace },
) {
    /**
     * Extracts [selected] (paths inside the archive; empty = everything) into a new folder called [folderName] in [destinationParent]. A picked item
     * lands at the top of the folder under its own name.
     */
    fun extract(
        archive: File,
        selected: Set<String>,
        destinationParent: File,
        folderName: String,
        isCancelled: () -> Boolean = { false },
        onProgress: (Progress) -> Unit = {},
    ): ArchiveResult {
        val entries = try {
            format.list(archive)
        } catch (_: IOException) {
            return ended(ArchiveEnd.Unreadable, 0, 0, emptyList())
        } catch (_: RuntimeException) {
            return ended(ArchiveEnd.Unreadable, 0, 0, emptyList())
        }
        val failures = mutableListOf<ArchiveItemFailure>()
        val wanted = HashMap<String, ArchiveEntry>()
        for (entry in entries) {
            if (entry.unsafe) {
                if (selected.isEmpty()) failures += ArchiveItemFailure(entry.path, ArchiveFailure.Unsafe)
            } else if (selected.isEmpty() || isSelectedOrInside(entry.path, selected)) {
                wanted[entry.path] = entry
            }
        }
        val total = wanted.values.count { !it.isDirectory }
        if (wanted.isEmpty()) return ended(ArchiveEnd.Failed, 0, 0, failures)
        if (wanted.values.sumOf { it.sizeBytes } > freeSpace(destinationParent)) return ended(ArchiveEnd.NoSpace, 0, total, failures)

        val temp = File(destinationParent, ".$folderName.part")
        temp.deleteRecursively()
        if (!temp.mkdirs()) return ended(ArchiveEnd.Failed, 0, total, failures)

        var done = 0
        var cancelled = false
        val written = HashSet<String>()
        try {
            format.read(archive) { entry, open ->
                if (isCancelled()) {
                    cancelled = true
                    return@read false
                }
                if (entry.unsafe || wanted[entry.path] == null || !written.add(entry.path)) return@read true
                val relative = if (selected.isEmpty()) entry.path else relativeToSelection(entry.path, selected) ?: return@read true
                val target = safeDestination(temp, relative)
                if (target == null) {
                    failures += ArchiveItemFailure(entry.path, ArchiveFailure.Unsafe)
                    return@read true
                }
                if (entry.isDirectory) {
                    target.mkdirs()
                    return@read true
                }
                onProgress(Progress(done, total, target.name))
                target.parentFile?.mkdirs()
                when (val outcome = write(open, target, entry.modifiedMillis, isCancelled)) {
                    WriteOutcome.Written -> done++
                    WriteOutcome.Stopped -> {
                        cancelled = true
                        return@read false
                    }
                    is WriteOutcome.Failed -> failures += ArchiveItemFailure(entry.path, outcome.reason)
                }
                true
            }
        } catch (_: IOException) {
            temp.deleteRecursively()
            return ended(ArchiveEnd.Unreadable, done, total, failures)
        } catch (_: RuntimeException) {
            temp.deleteRecursively()
            return ended(ArchiveEnd.Unreadable, done, total, failures)
        }
        onProgress(Progress(done, total, ""))
        if (cancelled) {
            temp.deleteRecursively()
            return ended(ArchiveEnd.Cancelled, done, total, failures)
        }
        if (done == 0 && total > 0) {
            temp.deleteRecursively()
            return ended(ArchiveEnd.Failed, 0, total, failures)
        }
        val finalDir = File(destinationParent, uniqueName(folderName) { File(destinationParent, it).exists() })
        if (!temp.renameTo(finalDir)) {
            temp.deleteRecursively()
            return ended(ArchiveEnd.Failed, done, total, failures)
        }
        return ArchiveResult(ArchiveKind.Extract, ArchiveEnd.Completed, finalDir.path, done, total, failures)
    }

    private sealed interface WriteOutcome {
        data object Written : WriteOutcome
        data object Stopped : WriteOutcome
        data class Failed(val reason: ArchiveFailure) : WriteOutcome
    }

    private fun write(open: () -> InputStream, target: File, modified: Long, isCancelled: () -> Boolean): WriteOutcome {
        var stopped = false
        try {
            open().use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(BufferBytes)
                    while (true) {
                        if (isCancelled()) {
                            stopped = true
                            break
                        }
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                    }
                }
            }
        } catch (_: ZipException) {
            target.delete()
            return WriteOutcome.Failed(ArchiveFailure.Damaged)
        } catch (_: IOException) {
            target.delete()
            return WriteOutcome.Failed(ArchiveFailure.WriteFailed)
        }
        if (stopped) {
            target.delete()
            return WriteOutcome.Stopped
        }
        if (modified > 0) target.setLastModified(modified)
        return WriteOutcome.Written
    }

    private fun ended(end: ArchiveEnd, done: Int, total: Int, failures: List<ArchiveItemFailure>) =
        ArchiveResult(ArchiveKind.Extract, end, null, done, total, failures)
}
