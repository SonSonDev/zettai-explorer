package com.sonson.zettaiexplorer.data.files

import com.sonson.zettaiexplorer.domain.uniqueName
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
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

/**
 * The only code that mutates user files. Rules, in order of importance:
 * - never lose data: a cross-volume move copies, verifies, and only then deletes the source;
 * - never overwrite silently: a name clash asks the caller, and "Replace" sends the old file to the trash first;
 * - never leave a truncated file under its final name (see [copyTree]).
 */
class FileOperations(
    private val io: CoroutineDispatcher,
    private val trash: TrashStore,
) {
    /** Pastes [clipboard] into [destination]. [askConflict] is called at most once per clash unless "apply to all". */
    suspend fun paste(
        clipboard: Clipboard,
        destination: File,
        askConflict: suspend (name: String) -> ConflictDecision,
        onProgress: (Progress) -> Unit = {},
    ): PasteResult = withContext(io) {
        var done = 0
        var skipped = 0
        val failures = mutableListOf<OperationFailure>()
        val trashed = mutableListOf<TrashedItem>()
        var remembered: ConflictDecision? = null
        val destinationPath = destination.canonicalFile

        clipboard.paths.forEachIndexed { index, path ->
            coroutineContext.ensureActive()
            val source = File(path)
            onProgress(Progress(index, clipboard.paths.size, source.name))

            fun fail(reason: FailureReason) { failures += OperationFailure(source.name, reason) }

            if (!source.exists()) return@forEachIndexed fail(FailureReason.SourceMissing)
            val sourcePath = source.canonicalFile
            if (source.isDirectory && (destinationPath == sourcePath || destinationPath.startsWith(sourcePath))) {
                return@forEachIndexed fail(FailureReason.DestinationInsideSource)
            }
            val sameFolder = sourcePath.parentFile == destinationPath
            if (sameFolder && clipboard.mode == ClipboardMode.Cut) {
                skipped++ // moving a file where it already is: nothing to do
                return@forEachIndexed
            }

            var target = File(destination, source.name)
            if (target.exists()) {
                // Copying into the same folder is "duplicate": keep both without asking.
                val decision = if (sameFolder) {
                    ConflictDecision(ConflictChoice.KeepBoth)
                } else {
                    remembered ?: askConflict(source.name).also { if (it.applyToAll) remembered = it }
                }
                when (decision.choice) {
                    ConflictChoice.Skip -> {
                        skipped++
                        return@forEachIndexed
                    }
                    ConflictChoice.KeepBoth ->
                        target = File(destination, uniqueName(source.name) { File(destination, it).exists() })
                    ConflictChoice.Replace -> {
                        // Replacing a folder that contains the source would trash the source itself.
                        if (sourcePath.startsWith(target.canonicalFile)) return@forEachIndexed fail(FailureReason.ReplaceFailed)
                        val moved = trash.trash(listOf(target))
                        if (moved.isEmpty()) return@forEachIndexed fail(FailureReason.ReplaceFailed)
                        trashed += moved
                    }
                }
            }

            when (clipboard.mode) {
                ClipboardMode.Copy ->
                    if (copyTree(source, target)) done++ else fail(FailureReason.CopyFailed)
                ClipboardMode.Cut -> when (moveTree(source, target)) {
                    MoveOutcome.Moved -> done++
                    MoveOutcome.CopyFailed -> fail(FailureReason.CopyFailed)
                    MoveOutcome.CopiedButSourceKept -> {
                        done++
                        fail(FailureReason.SourceNotDeleted)
                    }
                }
            }
        }
        onProgress(Progress(clipboard.paths.size, clipboard.paths.size, ""))
        PasteResult(done, skipped, failures, trashed)
    }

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
