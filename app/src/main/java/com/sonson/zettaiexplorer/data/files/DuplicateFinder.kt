package com.sonson.zettaiexplorer.data.files

import com.sonson.zettaiexplorer.domain.DuplicateFile
import com.sonson.zettaiexplorer.domain.DuplicateGroup
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.security.MessageDigest

/** What a duplicate search has found so far; the last snapshot has [done] = true. [filesSeen] counts the files walked. */
data class DuplicateScan(val filesSeen: Int, val groups: List<DuplicateGroup>, val done: Boolean)

private const val SnapshotIntervalNanos = 400_000_000L
private const val TrashFolderName = ".trash"
private const val HeadBytes = 64L * 1024
private const val ChunkBytes = 64 * 1024

/**
 * Finds files with identical content under a folder, reading as little as possible: only files of the same size can be equal, then the first
 * 64 KiB tells most of the others apart, and only what still matches is read whole (SHA-256). Read-only. Skips empty files, hidden files and
 * folders, the internal trash, the [excluded] folders and symbolic links to folders, like the other scans.
 */
class DuplicateFinder(private val io: CoroutineDispatcher) {
    fun find(root: File, excluded: Set<String> = emptySet()): Flow<DuplicateScan> = flow {
        val bySize = HashMap<Long, MutableList<File>>()
        var seen = 0
        val pending = ArrayDeque<File>().apply { add(root) }
        while (pending.isNotEmpty()) {
            currentCoroutineContext().ensureActive()
            val children = pending.removeLast().listFiles() ?: continue
            for (child in children) {
                if (child.name.startsWith('.')) continue
                if (child.isDirectory) {
                    if (child.path !in excluded && child.name != TrashFolderName && !Files.isSymbolicLink(child.toPath())) pending.add(child)
                } else {
                    seen++
                    val size = child.length()
                    if (size > 0) bySize.getOrPut(size) { ArrayList() }.add(child)
                }
            }
        }
        emit(DuplicateScan(seen, emptyList(), done = false))
        val found = ArrayList<DuplicateGroup>()
        var lastEmit = System.nanoTime()
        // The biggest first: they free the most space, so the useful part of the list shows early.
        for ((size, files) in bySize.entries.filter { it.value.size > 1 }.sortedByDescending { it.key }) {
            val sameHead = files.groupBy { digest(it, HeadBytes) }.values.filter { it.size > 1 }
            for (candidates in sameHead) {
                val whole = if (size <= HeadBytes) listOf(candidates) else candidates.groupBy { digest(it, size) }.values.filter { it.size > 1 }
                for (same in whole) {
                    found += DuplicateGroup(size, same.map { DuplicateFile(it.path, it.lastModified()) }.sortedBy { it.path })
                }
            }
            val now = System.nanoTime()
            if (now - lastEmit >= SnapshotIntervalNanos) {
                lastEmit = now
                emit(DuplicateScan(seen, found.toList(), done = false))
            }
        }
        emit(DuplicateScan(seen, found.toList(), done = true))
    }.flowOn(io)

    /** SHA-256 of the first [limit] bytes of [file]; an unreadable file gets a digest of its own so it never matches another. */
    private suspend fun digest(file: File, limit: Long): String {
        val sha = MessageDigest.getInstance("SHA-256")
        try {
            file.inputStream().use { input ->
                val buffer = ByteArray(ChunkBytes)
                var left = limit
                while (left > 0) {
                    currentCoroutineContext().ensureActive()
                    val read = input.read(buffer, 0, minOf(buffer.size.toLong(), left).toInt())
                    if (read < 0) break
                    sha.update(buffer, 0, read)
                    left -= read
                }
            }
        } catch (_: IOException) {
            return "unreadable:" + file.path
        }
        return sha.digest().joinToString("") { "%02x".format(it) }
    }
}
