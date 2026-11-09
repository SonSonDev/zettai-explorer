package com.sonson.zettaiexplorer.ui.archive

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.archive.ArchiveJob
import com.sonson.zettaiexplorer.data.archive.ArchiveKind
import com.sonson.zettaiexplorer.data.archive.ArchiveResult
import com.sonson.zettaiexplorer.data.archive.ArchiveRunner
import com.sonson.zettaiexplorer.data.archive.ArchiveStatus
import com.sonson.zettaiexplorer.data.archive.ArchiveTracker
import com.sonson.zettaiexplorer.data.archive.archiveFormatOf
import com.sonson.zettaiexplorer.data.archive.list
import com.sonson.zettaiexplorer.data.files.Progress
import com.sonson.zettaiexplorer.domain.ArchiveEntry
import com.sonson.zettaiexplorer.domain.ArchiveRow
import com.sonson.zettaiexplorer.domain.archiveChildren
import com.sonson.zettaiexplorer.domain.extractionFolderName
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

data class ArchiveState(
    val loading: Boolean = true,
    val unreadable: Boolean = false,
    /** The folder being browsed inside the archive ("" = its root). */
    val dir: String = "",
    val rows: List<ArchiveRow> = emptyList(),
    val entryCount: Int = 0,
    val selection: Set<String> = emptySet(),
    val progress: Progress? = null,
    val working: Boolean = false,
) {
    val selecting: Boolean get() = selection.isNotEmpty()
}

sealed interface ArchiveEvent {
    /** An extraction ended while the screen was open. */
    data class Finished(val result: ArchiveResult) : ArchiveEvent
}

/**
 * An archive browsed like a read-only folder. The archive is read once; opening a folder only recomputes the lines to show. Extraction is a
 * background job (WorkManager) that goes on when the screen is closed; its progress and end come back through the [ArchiveTracker].
 */
class ArchiveViewModel(
    private val archive: File,
    private val runner: ArchiveRunner,
    private val tracker: ArchiveTracker,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val _state = MutableStateFlow(ArchiveState())
    val state: StateFlow<ArchiveState> = _state.asStateFlow()

    private val _events = Channel<ArchiveEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var entries: List<ArchiveEntry> = emptyList()

    init {
        viewModelScope.launch { load() }
        viewModelScope.launch {
            tracker.status.collect { status ->
                _state.update { it.copy(progress = (status as? ArchiveStatus.Running)?.progress, working = status is ArchiveStatus.Running) }
            }
        }
        viewModelScope.launch {
            tracker.finished.collect { result -> if (result.kind == ArchiveKind.Extract) _events.send(ArchiveEvent.Finished(result)) }
        }
    }

    private suspend fun load() {
        val read = withContext(dispatcher) {
            val format = archiveFormatOf(archive) ?: return@withContext null
            try {
                format.list(archive)
            } catch (_: IOException) {
                null
            } catch (_: RuntimeException) {
                null
            }
        }
        if (read == null) {
            _state.update { it.copy(loading = false, unreadable = true) }
            return
        }
        entries = read
        _state.update { it.copy(loading = false, entryCount = read.count { e -> !e.unsafe }, rows = archiveChildren(read, "")) }
    }

    fun open(row: ArchiveRow) {
        if (!row.isDirectory) return
        show(row.path)
    }

    private fun show(dir: String) {
        _state.update { it.copy(dir = dir, rows = archiveChildren(entries, dir), selection = emptySet()) }
    }

    /** Back: leaves selection, then climbs one folder. False when there is nothing left to undo (the screen closes). */
    fun back(): Boolean {
        val current = _state.value
        return when {
            current.selecting -> {
                clearSelection()
                true
            }
            current.dir.isNotEmpty() -> {
                show(current.dir.substringBeforeLast('/', missingDelimiterValue = ""))
                true
            }
            else -> false
        }
    }

    fun toggleSelection(path: String) = _state.update { it.copy(selection = it.selection.toggled(path)) }

    fun clearSelection() = _state.update { it.copy(selection = emptySet()) }

    fun selectAll() = _state.update { it.copy(selection = it.rows.map { row -> row.path }.toSet()) }

    /** Starts the extraction of the selection (or of everything) into a new folder next to the archive. Does nothing while another job runs. */
    fun extract(all: Boolean) {
        if (tracker.busy) return
        val picked = if (all) emptyList() else _state.value.selection.toList()
        val parent = archive.parentFile ?: return
        runner.start(ArchiveJob(UUID.randomUUID().toString(), ArchiveKind.Extract, parent.path, extractionFolderName(archive.name), picked, archive.path))
        clearSelection()
    }

    fun cancel() = runner.cancel()

    private fun Set<String>.toggled(path: String) = if (path in this) this - path else this + path
}
