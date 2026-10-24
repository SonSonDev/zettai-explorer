package com.sonson.zettaiexplorer.ui.browser

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.files.Clipboard
import com.sonson.zettaiexplorer.data.files.ClipboardMode
import com.sonson.zettaiexplorer.data.files.ConflictDecision
import com.sonson.zettaiexplorer.data.files.FileOperations
import com.sonson.zettaiexplorer.data.files.FileSource
import com.sonson.zettaiexplorer.data.files.ListResult
import com.sonson.zettaiexplorer.data.files.PasteResult
import com.sonson.zettaiexplorer.data.files.Progress
import com.sonson.zettaiexplorer.data.files.RenameResult
import com.sonson.zettaiexplorer.data.files.TrashedItem
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.NameProblem
import com.sonson.zettaiexplorer.domain.SortOrder
import com.sonson.zettaiexplorer.domain.canPasteInto
import com.sonson.zettaiexplorer.domain.checkName
import com.sonson.zettaiexplorer.domain.sortedWith
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

sealed interface Listing {
    data object Loading : Listing
    data object Empty : Listing
    data object NotADirectory : Listing
    data object Unreadable : Listing
    data class Content(val entries: List<FileEntry>) : Listing
}

/** A name clash waiting for the user; the paste is suspended until [reply] is completed. */
data class ConflictPrompt(val name: String, val reply: CompletableDeferred<ConflictDecision>)

/** The rename dialog: [problem] is shown under the field; null means the typed [name] looks fine. */
data class RenamePrompt(val path: String, val originalName: String, val name: String, val problem: NameProblem? = null)

data class BrowserState(
    val dir: File,
    val atRoot: Boolean,
    val sort: SortOrder = SortOrder(),
    val showHidden: Boolean = false,
    val listing: Listing = Listing.Loading,
    /** Paths selected in this folder; non-empty means "selection mode". */
    val selection: Set<String> = emptySet(),
    val clipboard: Clipboard? = null,
    val progress: Progress? = null,
    val conflict: ConflictPrompt? = null,
    val confirmDelete: Boolean = false,
    val rename: RenamePrompt? = null,
) {
    val selecting: Boolean get() = selection.isNotEmpty()
}

/** One-shot messages for the screen (snackbars). */
sealed interface BrowserEvent {
    data class Deleted(val count: Int, val items: List<TrashedItem>) : BrowserEvent
    data class DeleteFailed(val count: Int) : BrowserEvent
    data object RenameFailed : BrowserEvent
    data class Pasted(val mode: ClipboardMode, val result: PasteResult) : BrowserEvent
}

/**
 * Explorer state: listing, selection, clipboard. File operations run on [operationScope] (the application scope), not
 * on this ViewModel, so a copy keeps going if the screen is destroyed.
 */
class BrowserViewModel(
    private val source: FileSource,
    private val operations: FileOperations,
    private val operationScope: CoroutineScope,
    private val root: File,
) : ViewModel() {

    private val _state = MutableStateFlow(BrowserState(dir = root, atRoot = true))
    val state: StateFlow<BrowserState> = _state.asStateFlow()

    private val _events = Channel<BrowserEvent>(Channel.BUFFERED)
    val events: Flow<BrowserEvent> = _events.receiveAsFlow()

    private var loadJob: Job? = null

    init {
        load()
    }

    fun open(dir: File) {
        _state.update { it.copy(dir = dir, atRoot = dir == root, selection = emptySet()) }
        load()
    }

    /** Back: leaves selection mode first, then goes to the parent folder. False when there is nothing left to do. */
    fun up(): Boolean {
        val current = _state.value
        if (current.selecting) {
            clearSelection()
            return true
        }
        if (current.atRoot) return false
        open(current.dir.parentFile?.takeIf { it.path.startsWith(root.path) } ?: root)
        return true
    }

    fun setSort(order: SortOrder) {
        _state.update { it.copy(sort = order) }
        load()
    }

    fun toggleHidden() {
        _state.update { it.copy(showHidden = !it.showHidden) }
        load()
    }

    fun refresh() = load()

    // --- selection ---

    fun toggleSelection(path: String) = _state.update {
        it.copy(selection = if (path in it.selection) it.selection - path else it.selection + path)
    }

    fun clearSelection() = _state.update { it.copy(selection = emptySet()) }

    fun selectAll() = _state.update { state ->
        val entries = (state.listing as? Listing.Content)?.entries.orEmpty()
        state.copy(selection = entries.mapTo(LinkedHashSet()) { it.path })
    }

    // --- clipboard ---

    fun cut() = putOnClipboard(ClipboardMode.Cut)

    fun copy() = putOnClipboard(ClipboardMode.Copy)

    fun cancelClipboard() = _state.update { it.copy(clipboard = null) }

    private fun putOnClipboard(mode: ClipboardMode) = _state.update {
        if (it.selection.isEmpty()) it else it.copy(clipboard = Clipboard(it.selection.toList(), mode), selection = emptySet())
    }

    /** Whether "Paste here" does anything in the current folder (see [canPasteInto]). */
    fun canPaste(state: BrowserState = _state.value): Boolean {
        val clipboard = state.clipboard ?: return false
        return canPasteInto(state.dir, clipboard.paths.map(::File), clipboard.mode == ClipboardMode.Cut)
    }

    fun paste() {
        val current = _state.value
        val clipboard = current.clipboard ?: return
        if (current.progress != null || !canPaste(current)) return
        _state.update { it.copy(progress = Progress(0, clipboard.paths.size, "")) }
        operationScope.launch {
            val result = operations.paste(
                clipboard = clipboard,
                destination = current.dir,
                askConflict = ::askConflict,
                onProgress = { progress -> _state.update { it.copy(progress = progress) } },
            )
            // After a move the files are gone from their old place, so the clipboard is spent; after a copy it stays.
            _state.update {
                it.copy(
                    progress = null,
                    clipboard = if (clipboard.mode == ClipboardMode.Cut) null else clipboard,
                )
            }
            _events.send(BrowserEvent.Pasted(clipboard.mode, result))
            load()
        }
    }

    private suspend fun askConflict(name: String): ConflictDecision {
        val reply = CompletableDeferred<ConflictDecision>()
        _state.update { it.copy(conflict = ConflictPrompt(name, reply)) }
        return try {
            reply.await()
        } finally {
            _state.update { it.copy(conflict = null) }
        }
    }

    fun resolveConflict(decision: ConflictDecision) {
        _state.value.conflict?.reply?.complete(decision)
    }

    // --- delete (to the trash, with undo) ---

    /** Folders are confirmed first (they may hold many files); plain files go straight to the trash with an undo. */
    fun requestDelete() {
        val current = _state.value
        if (current.selection.isEmpty()) return
        if (current.selection.any { File(it).isDirectory }) {
            _state.update { it.copy(confirmDelete = true) }
        } else {
            deleteSelection()
        }
    }

    fun dismissDelete() = _state.update { it.copy(confirmDelete = false) }

    fun deleteSelection() {
        val paths = _state.value.selection.toList()
        if (paths.isEmpty()) return
        _state.update { it.copy(confirmDelete = false, selection = emptySet()) }
        operationScope.launch {
            val items = operations.delete(paths)
            _events.send(
                if (items.isEmpty()) BrowserEvent.DeleteFailed(paths.size) else BrowserEvent.Deleted(paths.size, items),
            )
            load()
        }
    }

    fun undoDelete(items: List<TrashedItem>) {
        operationScope.launch {
            operations.restore(items)
            load()
        }
    }

    // --- rename (one file at a time) ---

    fun requestRename() {
        val path = _state.value.selection.singleOrNull() ?: return
        val name = File(path).name
        _state.update { it.copy(rename = RenamePrompt(path, name, name)) }
    }

    fun setRenameText(text: String) = _state.update { state ->
        val prompt = state.rename ?: return@update state
        val problem = checkName(text.trim(), prompt.originalName)
        // "Unchanged" needs no message: the confirm button is simply disabled.
        state.copy(rename = prompt.copy(name = text, problem = problem.takeUnless { it == NameProblem.Unchanged }))
    }

    fun dismissRename() = _state.update { it.copy(rename = null) }

    fun confirmRename() {
        val prompt = _state.value.rename ?: return
        val newName = prompt.name.trim()
        if (checkName(newName, prompt.originalName) != null) return
        operationScope.launch {
            when (val result = operations.rename(prompt.path, newName)) {
                is RenameResult.Renamed -> {
                    _state.update { it.copy(rename = null, selection = emptySet()) }
                    load()
                }
                is RenameResult.Invalid ->
                    _state.update { state -> state.copy(rename = state.rename?.copy(problem = result.problem)) }
                RenameResult.SourceMissing, RenameResult.Failed -> {
                    _state.update { it.copy(rename = null) }
                    _events.send(BrowserEvent.RenameFailed)
                    load()
                }
            }
        }
    }

    private fun load() {
        loadJob?.cancel()
        val request = _state.value
        _state.update { it.copy(listing = Listing.Loading) }
        loadJob = viewModelScope.launch {
            val listing = when (val result = source.list(request.dir, request.showHidden)) {
                is ListResult.Success ->
                    if (result.entries.isEmpty()) Listing.Empty
                    else Listing.Content(result.entries.sortedWith(request.sort))
                ListResult.NotADirectory -> Listing.NotADirectory
                ListResult.Unreadable -> Listing.Unreadable
            }
            // Drop selected paths that no longer exist in this listing (deleted, moved away, or another folder).
            _state.update { state ->
                val visible = (listing as? Listing.Content)?.entries?.mapTo(HashSet()) { it.path }.orEmpty()
                state.copy(listing = listing, selection = state.selection.filterTo(LinkedHashSet()) { it in visible })
            }
        }
    }
}
