package com.sonson.zettaiexplorer.data.comic

import com.sonson.zettaiexplorer.data.files.FileOperations
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class PageRemovalFailure { Missing, NothingLeft, NoSpace, CouldNotWrite, NotVerified, CouldNotTrash }

sealed interface PageRemoval {
    /** The comic now holds [pageCount] pages. */
    data class Removed(val pageCount: Int) : PageRemoval
    data class Failed(val reason: PageRemovalFailure) : PageRemoval
}

/**
 * Takes pages out of a comic (a zip) without ever writing into the original: the pages that stay are copied into a hidden ".part" zip
 * next to it, which is read back and compared, and only then does the old comic go to the trash (restorable) and the copy take its name
 * and date. A failure before that point leaves the original untouched; a failure after the old file left brings it back. Same rule as the
 * text editor and the song tags.
 */
class ComicPageRemover(
    private val io: CoroutineDispatcher,
    private val files: FileOperations,
    private val changed: suspend (String) -> Unit = {},
) {
    /** Removes the pages [pages] (indexes in reading order) of the comic at [path]; at least one page has to stay. */
    suspend fun remove(path: String, pages: Set<Int>, keepOldInTrash: Boolean = true): PageRemoval {
        val original = File(path)
        if (!original.isFile) return PageRemoval.Failed(PageRemovalFailure.Missing)
        val result = withContext(io) { rewrite(original, pages, keepOldInTrash) }
        if (result is PageRemoval.Removed) changed(path)
        return result
    }

    private suspend fun rewrite(original: File, pages: Set<Int>, keepOldInTrash: Boolean): PageRemoval {
        val part = File(original.parentFile, ".${original.name}.part")
        try {
            val names = try {
                openComicZip(original).use { zip -> removedNames(zip.entries().asSequence().filterNot { it.isDirectory }.map { it.name }.toList(), pages) }
            } catch (_: IOException) {
                return PageRemoval.Failed(PageRemovalFailure.Missing)
            }
            if (names == null) return PageRemoval.Failed(PageRemovalFailure.NothingLeft)
            if (original.parentFile.usableSpace < original.length()) return PageRemoval.Failed(PageRemovalFailure.NoSpace)
            val kept = when (val done = rewriteWithout(original, part, names)) {
                is Rewrite.Done -> done.pageCount
                is Rewrite.Failed -> return PageRemoval.Failed(done.reason)
            }
            return if (keepOldInTrash) swap(original, part, kept) else swapForGood(original, part, kept)
        } finally {
            part.delete()
        }
    }

    private suspend fun swap(original: File, part: File, pageCount: Int): PageRemoval = withContext(NonCancellable) {
        val date = original.lastModified()
        val trashed = files.delete(listOf(original.path))
        if (trashed.isEmpty()) return@withContext PageRemoval.Failed(PageRemovalFailure.CouldNotTrash)
        if (!part.renameTo(original)) {
            files.restore(trashed)
            return@withContext PageRemoval.Failed(PageRemovalFailure.CouldNotWrite)
        }
        // The comic keeps its place in a list ordered by date.
        original.setLastModified(date)
        PageRemoval.Removed(pageCount)
    }

    /**
     * The vault's way: the old version must not reach the Trash, which lies outside the vault, so it is set aside under a hidden name beside
     * the comic, the copy takes its place, and only then is it deleted. A failure before the swap leaves the comic as it was.
     */
    private suspend fun swapForGood(original: File, part: File, pageCount: Int): PageRemoval = withContext(NonCancellable) {
        val date = original.lastModified()
        val aside = File(original.parentFile, ".${original.name}.old")
        aside.delete()
        if (!original.renameTo(aside)) return@withContext PageRemoval.Failed(PageRemovalFailure.CouldNotWrite)
        if (!part.renameTo(original)) {
            aside.renameTo(original)
            return@withContext PageRemoval.Failed(PageRemovalFailure.CouldNotWrite)
        }
        original.setLastModified(date)
        aside.delete()
        PageRemoval.Removed(pageCount)
    }
}

/** The entry names of the pages at [pages] among the pages of [entries]; null when nothing would stay (or nothing is asked). */
internal fun removedNames(entries: List<String>, pages: Set<Int>): Set<String>? {
    val ordered = com.sonson.zettaiexplorer.domain.comicPageNames(entries)
    val names = pages.mapNotNull { ordered.getOrNull(it) }.toSet()
    return names.takeIf { it.isNotEmpty() && it.size < ordered.size }
}

internal sealed interface Rewrite {
    data class Done(val pageCount: Int) : Rewrite
    data class Failed(val reason: PageRemovalFailure) : Rewrite
}

private const val BufferBytes = 64 * 1024

/**
 * Writes into [part] every entry of the zip [source] except [removed] (other files of the archive, such as `ComicInfo.xml`, stay), then
 * reads [part] back: the same entries, each with the size and checksum the original holds. Stored entries stay stored; the pictures are
 * already compressed, so the others are deflated again at the default level.
 */
internal fun rewriteWithout(source: File, part: File, removed: Set<String>): Rewrite {
    try {
        openComicZip(source).use { zip ->
            ZipOutputStream(part.outputStream().buffered()).use { out ->
                for (entry in zip.entries()) {
                    if (entry.name in removed) continue
                    val copy = ZipEntry(entry.name)
                    if (entry.time >= 0) copy.time = entry.time
                    if (!entry.isDirectory && entry.method == ZipEntry.STORED && entry.size >= 0) {
                        copy.method = ZipEntry.STORED
                        copy.size = entry.size
                        copy.compressedSize = entry.size
                        copy.crc = entry.crc
                    }
                    out.putNextEntry(copy)
                    if (!entry.isDirectory) {
                        zip.getInputStream(entry).use { input ->
                            val buffer = ByteArray(BufferBytes)
                            while (true) {
                                val n = input.read(buffer)
                                if (n < 0) break
                                out.write(buffer, 0, n)
                            }
                        }
                    }
                    out.closeEntry()
                }
            }
        }
    } catch (_: IOException) {
        return Rewrite.Failed(PageRemovalFailure.CouldNotWrite)
    }
    return try {
        openComicZip(source).use { old ->
            openComicZip(part).use { new ->
                val expected = old.entries().asSequence().filter { it.name !in removed }.toList()
                val found = new.entries().asSequence().toList()
                val same = expected.size == found.size && expected.zip(found).all { (a, b) ->
                    a.name == b.name && a.isDirectory == b.isDirectory && (a.isDirectory || (a.size == b.size && a.crc == b.crc))
                }
                if (!same) {
                    Rewrite.Failed(PageRemovalFailure.NotVerified)
                } else {
                    Rewrite.Done(com.sonson.zettaiexplorer.domain.comicPageNames(found.filterNot { it.isDirectory }.map { it.name }).size)
                }
            }
        }
    } catch (_: IOException) {
        Rewrite.Failed(PageRemovalFailure.NotVerified)
    }
}
