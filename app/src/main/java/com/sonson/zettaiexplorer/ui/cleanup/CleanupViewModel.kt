package com.sonson.zettaiexplorer.ui.cleanup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.exclusions.ExclusionStore
import com.sonson.zettaiexplorer.data.files.FileOperations
import com.sonson.zettaiexplorer.data.files.FileSource
import com.sonson.zettaiexplorer.data.files.VolumeSource
import com.sonson.zettaiexplorer.domain.CleanupKind
import com.sonson.zettaiexplorer.domain.DefaultLargeFileMb
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.TypeFilter
import com.sonson.zettaiexplorer.domain.exclusionsFor
import com.sonson.zettaiexplorer.domain.isScreenshotFile
import com.sonson.zettaiexplorer.domain.largeFileBytes
import com.sonson.zettaiexplorer.domain.sortedForCleanup
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** What one list has found so far. */
data class CleanupList(val entries: List<FileEntry> = emptyList(), val scanning: Boolean = true)

data class CleanupState(
    val kind: CleanupKind = CleanupKind.Large,
    /** The size, in MB, above which a file is listed as large. */
    val largeMb: Int = DefaultLargeFileMb,
    /** The lists already started; a list is scanned the first time its chip is chosen. */
    val lists: Map<CleanupKind, CleanupList> = emptyMap(),
    /** Paths picked in the list shown; emptied when another chip is chosen. */
    val selected: Set<String> = emptySet(),
    val confirm: Boolean = false,
    /** Something went to the trash: the explorer and the Gallery are out of date and must be read again when the screen closes. */
    val changed: Boolean = false,
) {
    val shown: CleanupList get() = lists[kind] ?: CleanupList()

    /** The space the trash would free. */
    val freeable: Long get() = shown.entries.filter { it.path in selected }.sumOf { it.sizeBytes }
}

sealed interface CleanupEvent {
    data class Deleted(val count: Int) : CleanupEvent
    data class DeleteFailed(val count: Int) : CleanupEvent
}

/**
 * The storage clean-up page: three lists (large files, APKs, screenshots) read by walking every mounted volume (the excluded folders are skipped).
 * Nothing is picked for the user; what is picked goes to the trash (restorable from the Trash screen) on the application scope, so it finishes
 * if the page is closed. A list is scanned when its chip is first chosen, and a change of the large-file size scans that list again.
 */
class CleanupViewModel(
    private val source: FileSource,
    private val operations: FileOperations,
    private val volumes: VolumeSource,
    private val exclusions: ExclusionStore,
    private val operationScope: CoroutineScope,
    private val io: CoroutineDispatcher,
    /** The size chosen for the large files, kept across launches. */
    private val savedLargeMb: Flow<Int> = flowOf(DefaultLargeFileMb),
    private val saveLargeMb: suspend (Int) -> Unit = {},
) : ViewModel() {
    private val _state = MutableStateFlow(CleanupState())
    val state: StateFlow<CleanupState> = _state.asStateFlow()

    private val _events = Channel<CleanupEvent>(Channel.BUFFERED)
    val events: Flow<CleanupEvent> = _events.receiveAsFlow()

    private val jobs = HashMap<CleanupKind, Job>()

    /** What went to the trash during this visit: a later snapshot of a scan that read the disk earlier must not bring it back. */
    private val trashed = HashSet<String>()

    init {
        viewModelScope.launch {
            val saved = savedLargeMb.first()
            _state.update { it.copy(largeMb = saved) }
            scan(CleanupKind.Large)
        }
    }

    fun select(kind: CleanupKind) {
        _state.update { it.copy(kind = kind, selected = emptySet()) }
        if (kind !in jobs) scan(kind)
    }

    fun setLargeMb(megabytes: Int) {
        if (megabytes == _state.value.largeMb) return
        _state.update { it.copy(largeMb = megabytes, selected = if (it.kind == CleanupKind.Large) emptySet() else it.selected) }
        viewModelScope.launch { saveLargeMb(megabytes) }
        scan(CleanupKind.Large)
    }

    private fun scan(kind: CleanupKind) {
        jobs[kind]?.cancel()
        _state.update { it.copy(lists = it.lists + (kind to CleanupList())) }
        jobs[kind] = viewModelScope.launch {
            val roots = withContext(io) { volumes.roots() }.map { it.dir }
            val skipped = exclusionsFor(roots, exclusions.paths.first())
            val flow = when (kind) {
                CleanupKind.Large -> source.scan(roots, null, showHidden = false, excluded = skipped, minSizeBytes = largeFileBytes(_state.value.largeMb))
                CleanupKind.Apk -> source.scan(roots, TypeFilter.Apk, showHidden = false, excluded = skipped)
                CleanupKind.Screenshots -> source.scan(roots, TypeFilter.Images, showHidden = false, excluded = skipped, accept = ::isScreenshotFile)
            }
            flow.collect { snapshot ->
                val entries = snapshot.entries.filter { it.path !in trashed }.sortedForCleanup(kind)
                _state.update { it.copy(lists = it.lists + (kind to CleanupList(entries, scanning = !snapshot.done))) }
            }
        }
    }

    fun toggle(path: String) = _state.update { it.copy(selected = if (path in it.selected) it.selected - path else it.selected + path) }

    fun selectAll() = _state.update { it.copy(selected = it.shown.entries.mapTo(LinkedHashSet()) { entry -> entry.path }) }

    fun clearSelection() = _state.update { it.copy(selected = emptySet()) }

    fun requestDelete() = _state.update { if (it.selected.isEmpty()) it else it.copy(confirm = true) }

    fun dismissDelete() = _state.update { it.copy(confirm = false) }

    fun confirmDelete() {
        val picked = _state.value.selected.toList()
        _state.update { it.copy(confirm = false) }
        if (picked.isEmpty()) return
        operationScope.launch {
            operations.delete(picked)
            val gone = picked.filterTo(HashSet()) { !File(it).exists() }
            trashed += gone
            _state.update { state ->
                state.copy(
                    lists = state.lists.mapValues { (_, list) -> list.copy(entries = list.entries.filter { it.path !in gone }) },
                    selected = state.selected - gone,
                    changed = state.changed || gone.isNotEmpty(),
                )
            }
            _events.send(if (gone.size == picked.size) CleanupEvent.Deleted(gone.size) else CleanupEvent.DeleteFailed(picked.size - gone.size))
        }
    }
}
