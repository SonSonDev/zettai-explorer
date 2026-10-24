package com.sonson.zettaiexplorer.data.files

import java.io.File
import java.io.IOException

/** Total size and number of files under a path (a file counts as itself). Used to verify copies. */
internal data class TreeStats(val bytes: Long, val files: Int)

internal fun File.treeStats(): TreeStats {
    if (isFile) return TreeStats(length(), 1)
    var bytes = 0L
    var files = 0
    listFiles()?.forEach { child ->
        val stats = child.treeStats()
        bytes += stats.bytes
        files += stats.files
    }
    return TreeStats(bytes, files)
}

/** Thrown inside a copy when [isCancelled] turns true; handled in [copyTree], never seen by callers. */
private class CopyCancelled : IOException("copy cancelled")

private const val CopyBufferSize = 256 * 1024

/**
 * Copies [source] to a path that must not exist yet. Files are written to a hidden ".part" sibling and renamed once
 * their size matches, so an interrupted copy never leaves a truncated file under the final name. On any failure the
 * partial result is removed and false is returned; the source is never touched. [isCancelled] is polled between
 * chunks so a huge file can be stopped; a cancelled copy is a failed copy (nothing is left behind).
 */
internal fun copyTree(source: File, target: File, isCancelled: () -> Boolean = { false }): Boolean {
    val ok = try {
        if (source.isDirectory) {
            val children = source.listFiles()
            children != null && target.mkdirs() && children.all { copyTree(it, File(target, it.name), isCancelled) }
        } else {
            copyFile(source, target, isCancelled)
        }
    } catch (_: IOException) {
        false
    } catch (_: SecurityException) {
        false
    }
    if (!ok) target.deleteRecursively()
    return ok
}

private fun copyFile(source: File, target: File, isCancelled: () -> Boolean): Boolean {
    val partial = File(target.parentFile, ".${target.name}.part")
    partial.delete()
    try {
        source.inputStream().use { input ->
            partial.outputStream().use { output ->
                val buffer = ByteArray(CopyBufferSize)
                while (true) {
                    if (isCancelled()) throw CopyCancelled()
                    val read = input.read(buffer)
                    if (read < 0) break
                    output.write(buffer, 0, read)
                }
            }
        }
    } catch (e: IOException) {
        partial.delete()
        throw e
    }
    if (partial.length() != source.length() || !partial.renameTo(target)) {
        partial.delete()
        return false
    }
    target.setLastModified(source.lastModified())
    return true
}

/**
 * Moves [source] to a path that must not exist yet. Same-volume moves are an atomic rename. Across volumes the data
 * is copied, verified (same size and file count), and only then is the source deleted: a failure at any point leaves
 * the source intact. [rename] is the same-volume attempt; tests pass one that fails to exercise the cross-volume path.
 */
internal fun moveTree(
    source: File,
    target: File,
    isCancelled: () -> Boolean = { false },
    rename: (File, File) -> Boolean = { from, to -> from.renameTo(to) },
): MoveOutcome {
    target.parentFile?.mkdirs()
    if (rename(source, target)) return MoveOutcome.Moved
    val expected = source.treeStats()
    if (!copyTree(source, target, isCancelled)) return MoveOutcome.CopyFailed
    if (target.treeStats() != expected) {
        target.deleteRecursively()
        return MoveOutcome.CopyFailed
    }
    // The copy is verified; if the source cannot be deleted the user still has both and is told about it.
    return if (source.deleteRecursively()) MoveOutcome.Moved else MoveOutcome.CopiedButSourceKept
}

internal enum class MoveOutcome { Moved, CopyFailed, CopiedButSourceKept }
