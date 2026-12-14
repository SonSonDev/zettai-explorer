package com.sonson.zettaiexplorer.data.files

import com.sonson.zettaiexplorer.domain.NameProblem
import com.sonson.zettaiexplorer.domain.checkName
import com.sonson.zettaiexplorer.domain.uniqueName
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files
import kotlin.coroutines.coroutineContext

enum class ClipboardMode { Cut, Copy }

/** Files picked for a later paste. Paths, not objects: the files may have changed by the time we paste. */
data class Clipboard(val paths: List<String>, val mode: ClipboardMode)

enum class ConflictChoice { Replace, KeepBoth, Skip }

data class ConflictDecision(val choice: ConflictChoice, val applyToAll: Boolean = false)

enum class FailureReason { SourceMissing, DestinationInsideSource, CopyFailed, SourceNotDeleted, ReplaceFailed }

data class OperationFailure(val name: String, val reason: FailureReason)

data class Progress(val done: Int, val total: Int, val current: String)

/** [trashed] holds what "Replace" moved to the trash, so the caller can offer an undo. */
data class PasteResult(
    val done: Int,
    val skipped: Int,
    val failures: List<OperationFailure>,
    val trashed: List<TrashedItem>,
)

sealed interface RenameResult {
    data class Renamed(val newPath: String) : RenameResult
    data class Invalid(val problem: NameProblem) : RenameResult
    data object SourceMissing : RenameResult
    data object Failed : RenameResult
}

/** What a name-clash question shows about a file: its size (a folder has none worth showing) and its date. */
data class FileFacts(val sizeBytes: Long, val modifiedMillis: Long, val isDirectory: Boolean)

sealed interface CreateFolderResult {
    data class Created(val path: String) : CreateFolderResult
    data class Invalid(val problem: NameProblem) : CreateFolderResult
    data object Failed : CreateFolderResult
}

/**
 * The only code that mutates user files. Rules, in order of importance:
 * - never lose data: a cross-volume move copies, verifies, and only then deletes the source;
 * - never overwrite silently: a name clash asks the caller, and "Replace" sends the old file to the trash first;
 * - never leave a truncated file under its final name (see [copyTree]).
 */
class FileOperations(
    private val io: CoroutineDispatcher,
    private val trash: VolumeTrash,
    /** Same-volume move attempt; tests replace it with one that fails, which forces the cross-volume path. */
    private val renameFile: (File, File) -> Boolean = { from, to -> from.renameTo(to) },
    /** Told after a successful move or rename, so favourites follow the file. Runs even if the job is being cancelled. */
    private val onMoved: suspend (from: String, to: String) -> Unit = { _, _ -> },
) {
    /**
     * Names in [clipboard] that would clash with something already in [destination], in clipboard order. Copying into
     * the folder the files come from is not a clash (it duplicates), nor is moving them where they already are.
     */
    suspend fun findConflicts(clipboard: Clipboard, destination: File): List<String> = withContext(io) {
        val destinationPath = destination.canonicalFile
        clipboard.paths.map(::File).filter { source ->
            source.exists() &&
                source.canonicalFile.parentFile != destinationPath &&
                File(destination, source.name).exists()
        }.map { it.name }
    }

    /**
     * Pastes [clipboard] into [destination]. A name clash is settled by [decisions] (keyed by source name); with no
     * decision the safe default applies: keep both, never overwrite. Runs on a background worker, so it cannot ask
     * anything: the caller asks first (see [findConflicts]). Cancelling the coroutine stops between items and inside
     * big files; what was already pasted stays, and an item cut short leaves nothing behind. [resuming] says a killed
     * run may already have pasted the first item: an identical copy there counts as done instead of "keep both".
     */
    suspend fun paste(
        clipboard: Clipboard,
        destination: File,
        decisions: Map<String, ConflictChoice> = emptyMap(),
        resuming: Boolean = false,
        into: Map<String, File> = emptyMap(),
        onProgress: (Progress) -> Unit = {},
    ): PasteResult = withContext(io) {
        var done = 0
        var skipped = 0
        val failures = mutableListOf<OperationFailure>()
        val trashed = mutableListOf<TrashedItem>()
        val job = coroutineContext[Job]
        val isCancelled = { job?.isActive == false }

        suspend fun pasteItem(index: Int, path: String) {
            coroutineContext.ensureActive()
            val source = File(path)
            // Where this item goes; most pastes send everything to [destination].
            val folder = into[path] ?: destination
            val destinationPath = folder.canonicalFile
            onProgress(Progress(index, clipboard.paths.size, source.name))

            fun fail(reason: FailureReason) { failures += OperationFailure(source.name, reason) }

            if (!source.exists()) return fail(FailureReason.SourceMissing)
            val sourcePath = source.canonicalFile
            if (source.isDirectory && (destinationPath == sourcePath || destinationPath.startsWith(sourcePath))) {
                return fail(FailureReason.DestinationInsideSource)
            }
            val sameFolder = sourcePath.parentFile == destinationPath
            if (sameFolder && clipboard.mode == ClipboardMode.Cut) {
                skipped++ // moving a file where it already is: nothing to do
                return
            }

            var target = File(folder, source.name)
            // After a restart the first item may already be copied (the process died before it was recorded):
            // an identical copy is that item, not a clash to "keep both".
            if (resuming && index == 0 && clipboard.mode == ClipboardMode.Copy && !sameFolder &&
                target.exists() && target.treeStats() == source.treeStats()
            ) {
                done++
                return
            }
            var trashedHere = emptyList<TrashedItem>()
            if (target.exists()) {
                // Copying into the same folder is "duplicate": keep both. Otherwise the caller's decision, else keep both.
                val choice = if (sameFolder) ConflictChoice.KeepBoth else decisions[source.name] ?: ConflictChoice.KeepBoth
                when (choice) {
                    ConflictChoice.Skip -> {
                        skipped++
                        return
                    }
                    ConflictChoice.KeepBoth ->
                        target = File(folder, uniqueName(source.name) { File(folder, it).exists() })
                    ConflictChoice.Replace -> {
                        // Replacing a folder that contains the source would trash the source itself.
                        if (sourcePath.startsWith(target.canonicalFile)) return fail(FailureReason.ReplaceFailed)
                        trashedHere = trash.trash(listOf(target))
                        if (trashedHere.isEmpty()) return fail(FailureReason.ReplaceFailed)
                    }
                }
            }

            /** A cancelled item failed for no real reason: put a replaced file back, then stop. */
            suspend fun stopIfCancelled() {
                if (!isCancelled()) return
                if (trashedHere.isNotEmpty()) withContext(NonCancellable) { trash.restore(trashedHere) }
                coroutineContext.ensureActive()
            }

            stopIfCancelled() // a same-volume move is one atomic rename: decide before it, not during
            var copyFailed = false
            suspend fun copyDidFail() {
                stopIfCancelled()
                copyFailed = true
                fail(FailureReason.CopyFailed)
            }

            when (clipboard.mode) {
                ClipboardMode.Copy -> if (copyTree(source, target, isCancelled)) done++ else copyDidFail()
                ClipboardMode.Cut -> when (moveTree(source, target, isCancelled, renameFile)) {
                    MoveOutcome.Moved -> {
                        done++
                        withContext(NonCancellable) { onMoved(source.path, target.path) }
                    }
                    MoveOutcome.CopyFailed -> copyDidFail()
                    MoveOutcome.CopiedButSourceKept -> {
                        done++
                        fail(FailureReason.SourceNotDeleted)
                    }
                }
            }
            // A failed replacement keeps the old file where it was; otherwise the caller may offer an undo.
            if (copyFailed) withContext(NonCancellable) { trash.restore(trashedHere) } else trashed += trashedHere
        }

        clipboard.paths.forEachIndexed { index, path ->
            pasteItem(index, path)
            // The item is finished (pasted, skipped or failed): record it, so a cancel or a kill right now does not redo it.
            onProgress(Progress(index + 1, clipboard.paths.size, File(path).name))
        }
        onProgress(Progress(clipboard.paths.size, clipboard.paths.size, ""))
        PasteResult(done, skipped, failures, trashed)
    }

    /**
     * Renames [path] inside its own folder. Never overwrites: a taken name is refused as [NameProblem.Taken]. A change
     * of letter case only ("a.jpg" to "A.jpg") is allowed even on a file system that treats both names as the same file.
     */
    suspend fun rename(path: String, newName: String): RenameResult = withContext(io) {
        val source = File(path)
        if (!source.exists()) return@withContext RenameResult.SourceMissing
        checkName(newName, source.name)?.let { return@withContext RenameResult.Invalid(it) }
        val target = File(source.parentFile, newName)
        if (target.exists() && !isSameFile(source, target)) return@withContext RenameResult.Invalid(NameProblem.Taken)
        if (source.renameTo(target)) {
            onMoved(source.path, target.path)
            RenameResult.Renamed(target.path)
        } else {
            RenameResult.Failed
        }
    }

    /** Creates the folder [name] directly inside [parent]. Never touches an existing entry: a taken name is [NameProblem.Taken]. */
    suspend fun createFolder(parent: File, name: String): CreateFolderResult = withContext(io) {
        checkName(name, "")?.let { return@withContext CreateFolderResult.Invalid(it) }
        val target = File(parent, name)
        when {
            target.exists() -> CreateFolderResult.Invalid(NameProblem.Taken)
            target.mkdir() -> CreateFolderResult.Created(target.path)
            else -> CreateFolderResult.Failed
        }
    }

    /**
     * Gives a fully received [part] its name, next to it. A file already there goes to the trash first, and comes back if the
     * swap fails. False (and [part] left to the caller) when nothing could be done.
     */
    suspend fun commitReceived(part: File, target: File): Boolean = withContext(io + NonCancellable) {
        if (target.isDirectory || !part.isFile) return@withContext false
        // An empty file holds nothing worth keeping.
        if (!target.exists() || target.length() == 0L) return@withContext part.renameTo(target)
        val trashed = trash.trash(listOf(target))
        if (trashed.isEmpty()) return@withContext false
        part.renameTo(target).also { if (!it) trash.restore(trashed) }
    }

    /** Moves or renames [path] to [to] on the same volume. Never overwrites, never copies. */
    suspend fun move(path: String, to: String): Boolean = withContext(io) {
        val source = File(path)
        val target = File(to)
        if (!source.exists() || (target.exists() && !isSameFile(source, target))) return@withContext false
        source.renameTo(target).also { if (it) onMoved(source.path, target.path) }
    }

    /** Creates the empty file [name] directly inside [parent], any extension. Never touches an existing entry: a taken name is [NameProblem.Taken]. */
    suspend fun createFile(parent: File, name: String): CreateFolderResult = withContext(io) {
        checkName(name, "")?.let { return@withContext CreateFolderResult.Invalid(it) }
        val target = File(parent, name)
        try {
            // createNewFile is atomic: it fails instead of overwriting when the name appeared meanwhile.
            when {
                target.exists() -> CreateFolderResult.Invalid(NameProblem.Taken)
                target.createNewFile() -> CreateFolderResult.Created(target.path)
                else -> CreateFolderResult.Invalid(NameProblem.Taken)
            }
        } catch (_: java.io.IOException) {
            CreateFolderResult.Failed
        }
    }

    /** The facts of the file or folder at [path], or null when it is gone. */
    suspend fun facts(path: String): FileFacts? = withContext(io) {
        val file = File(path)
        if (file.exists()) FileFacts(file.length(), file.lastModified(), file.isDirectory) else null
    }

    /** Makes sure [dir] exists as a folder (creating it and its parents). False when something else is in the way. */
    suspend fun ensureFolder(dir: File): Boolean = withContext(io) { dir.isDirectory || (!dir.exists() && dir.mkdirs()) }

    private fun isSameFile(a: File, b: File): Boolean =
        try {
            Files.isSameFile(a.toPath(), b.toPath())
        } catch (_: java.io.IOException) {
            false
        }

    /** Deletes [paths] for good, without the trash: only for the vault, whose files must not come to rest anywhere else. */
    suspend fun erase(paths: List<String>): Int = withContext(io) { paths.count { File(it).deleteRecursively() } }

    /** Moves [paths] to the trash. Returns what was trashed (for undo); missing or unmovable files are omitted. */
    suspend fun delete(paths: List<String>): List<TrashedItem> = withContext(io) {
        trash.trash(paths.map(::File))
    }

    /** Puts trashed items back where they came from. */
    suspend fun restore(items: List<TrashedItem>): List<TrashedItem> = withContext(io) { trash.restore(items) }

    suspend fun listTrash(): List<TrashEntry> = withContext(io) { trash.list() }

    /** Permanently deletes trashed items: the only irreversible operation, always preceded by a confirmation. */
    suspend fun deleteForever(ids: Collection<String>): Int = withContext(io) { trash.deleteForever(ids) }

    suspend fun emptyTrash(): Int = withContext(io) { trash.empty() }

    /** Deletes items trashed before [cutoffMillis] (retention) and leftovers of interrupted trashing. */
    suspend fun purgeTrash(cutoffMillis: Long): Int = withContext(io) { trash.purgeOlderThan(cutoffMillis) }
}
