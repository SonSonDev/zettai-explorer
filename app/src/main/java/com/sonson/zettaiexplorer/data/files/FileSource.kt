package com.sonson.zettaiexplorer.data.files

import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.fileTypeOf
import com.sonson.zettaiexplorer.domain.SearchQuery
import com.sonson.zettaiexplorer.domain.TypeFilter
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files

sealed interface ListResult {
    data class Success(val entries: List<FileEntry>) : ListResult
    data object NotADirectory : ListResult
    data object Unreadable : ListResult
}

/** The size of a file or of a whole folder tree: bytes, then how many files and sub-folders it holds (a file holds none). */
data class TreeSize(val sizeBytes: Long, val files: Int, val folders: Int)

/** What a scan has found so far; the last snapshot has [done] = true. */
data class ScanSnapshot(val entries: List<FileEntry>, val done: Boolean)

private const val SnapshotIntervalNanos = 400_000_000L
private const val TrashFolderName = ".trash"

/** Read-only view of the file system. All mutations will live in a separate `FileOperations`. */
class FileSource(private val io: CoroutineDispatcher) {

    suspend fun list(dir: File, showHidden: Boolean): ListResult = withContext(io) {
        if (!dir.isDirectory) return@withContext ListResult.NotADirectory
        // listFiles() returns null when the folder cannot be read (permission, I/O error).
        val children = dir.listFiles() ?: return@withContext ListResult.Unreadable
        ListResult.Success(
            children
                // Dot-prefix rule (Android/Unix); File.isHidden would also depend on the host OS in unit tests.
                .filter { showHidden || !it.name.startsWith('.') }
                .map { it.toEntry() },
        )
    }

    /**
     * The real size of [root] and what it holds: a file is itself; a folder is its whole tree (hidden files and the trash
     * included, since they take room). Symbolic links are not followed or counted, so a loop cannot trap the walk.
     * Unreadable folders count as empty. Cancelling the caller stops the walk.
     */
    suspend fun measure(root: File): TreeSize = withContext(io) {
        if (!root.isDirectory) return@withContext TreeSize(root.length(), files = 1, folders = 0)
        var bytes = 0L
        var files = 0
        var folders = 0
        val pending = ArrayDeque<File>().apply { add(root) }
        while (pending.isNotEmpty()) {
            currentCoroutineContext().ensureActive()
            for (child in pending.removeLast().listFiles().orEmpty()) {
                if (Files.isSymbolicLink(child.toPath())) continue
                if (child.isDirectory) {
                    folders++
                    pending.add(child)
                } else {
                    files++
                    bytes += child.length()
                }
            }
        }
        TreeSize(bytes, files, folders)
    }

    /** The entries for [paths], in the same order. A path that no longer exists comes back as a [FileEntry.missing] one. */
    suspend fun entriesOf(paths: List<String>): List<FileEntry> = withContext(io) {
        paths.map { path ->
            val file = File(path)
            if (file.exists()) file.toEntry() else FileEntry(path, file.name, fileTypeOf(file.name, false), 0L, 0L, missing = true)
        }
    }

    /**
     * What a walk of [roots] finds, by type, by name, or both (at least one of [filter] and [query] must be given):
     * with only a [filter], the files of its types; with only a [query], every file and folder whose name matches; with
     * both, the files of those types whose name matches. There is no index: the file system is the truth, so the result
     * is right after any move or delete. Emits growing snapshots about every 400 ms so a big tree shows results while it
     * is still being walked. [minSizeBytes] keeps only the files of at least that size (it is enough on its own to scan every file) and [accept]
     * keeps only the files it approves (the clean-up page's screenshots). Skips the [excluded] folders (full paths, see `exclusionsFor`), symbolic links to folders (loops), unreadable folders, the internal trash, and hidden
     * files and folders unless [showHidden]. Cancelling the collector stops the walk.
     */
    fun scan(
        roots: List<File>,
        filter: TypeFilter?,
        showHidden: Boolean,
        query: SearchQuery? = null,
        excluded: Set<String> = emptySet(),
        minSizeBytes: Long = 0,
        accept: (File) -> Boolean = { true },
    ): Flow<ScanSnapshot> = flow {
        require(filter != null || query != null || minSizeBytes > 0) { "a scan needs a type filter, a query, or a minimum size" }
        val found = ArrayList<FileEntry>()
        val pending = ArrayDeque<File>().apply { addAll(roots) }
        var lastEmit = System.nanoTime()
        while (pending.isNotEmpty()) {
            currentCoroutineContext().ensureActive()
            val children = pending.removeLast().listFiles() ?: continue
            for (child in children) {
                if (!showHidden && child.name.startsWith('.')) continue
                if (child.isDirectory) {
                    if (child.path in excluded) continue // an excluded folder is neither walked nor listed
                    if (child.name != TrashFolderName && !Files.isSymbolicLink(child.toPath())) pending.add(child)
                    // A folder is a result only of a name search, never of a type filter.
                    if (filter == null && query != null && query.matches(child.name)) found += child.toEntry()
                } else if ((filter == null || filter.matches(fileTypeOf(child.name, false))) &&
                    (query == null || query.matches(child.name)) &&
                    (minSizeBytes <= 0 || child.length() >= minSizeBytes) && accept(child)
                ) {
                    found += child.toEntry()
                }
            }
            val now = System.nanoTime()
            if (now - lastEmit >= SnapshotIntervalNanos) {
                lastEmit = now
                emit(ScanSnapshot(found.toList(), done = false))
            }
        }
        emit(ScanSnapshot(found.toList(), done = true))
    }.flowOn(io)

    private fun File.toEntry(): FileEntry {
        val directory = isDirectory
        return FileEntry(
            path = path,
            name = name,
            type = fileTypeOf(name, directory),
            sizeBytes = if (directory) 0L else length(),
            modifiedMillis = lastModified(),
        )
    }
}
