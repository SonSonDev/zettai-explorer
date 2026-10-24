package com.sonson.zettaiexplorer.data.files

import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.fileTypeOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File

sealed interface ListResult {
    data class Success(val entries: List<FileEntry>) : ListResult
    data object NotADirectory : ListResult
    data object Unreadable : ListResult
}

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
