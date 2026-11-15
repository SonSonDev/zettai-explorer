package com.sonson.zettaiexplorer.data.archive

import com.sonson.zettaiexplorer.domain.ArchiveEntry
import java.io.File
import java.io.InputStream

/**
 * One archive format. The only thing a format does is walk its entries, so the safety rules (where a file may land, free space, never a
 * half-written result) live once, in [ArchiveExtractor], for every format.
 */
interface ArchiveFormat {
    /**
     * Walks the entries in the archive's order. [visit] receives each entry and a function that opens its content (valid only during that call);
     * it returns false to stop the walk. Throws [java.io.IOException] when the archive cannot be read at all.
     */
    fun read(archive: File, visit: (entry: ArchiveEntry, open: () -> InputStream) -> Boolean)
}

/** The entries of [archive], without reading their content. */
fun ArchiveFormat.list(archive: File): List<ArchiveEntry> {
    val entries = mutableListOf<ArchiveEntry>()
    read(archive) { entry, _ ->
        entries += entry
        true
    }
    return entries
}

/** How a finished or stopped archive job ended. */
enum class ArchiveEnd { Completed, Cancelled, NoSpace, Unreadable, Failed }

/** The job kinds sharing the background runner, its notification and its banner: an extraction, a zip, and a batch of picture copies. */
enum class ArchiveKind { Extract, Zip, Images }

/** Why one item was left out. */
enum class ArchiveFailure { Unsafe, Damaged, Unreadable, WriteFailed }

data class ArchiveItemFailure(val path: String, val reason: ArchiveFailure)

/** [output] is the folder or file made (null when nothing was). [done] counts files written or added out of [total]. */
data class ArchiveResult(
    val kind: ArchiveKind,
    val end: ArchiveEnd,
    val output: String?,
    val done: Int,
    val total: Int,
    val failures: List<ArchiveItemFailure>,
)
