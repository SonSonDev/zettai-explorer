package com.sonson.zettaiexplorer.ui.browser

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.files.Clipboard
import com.sonson.zettaiexplorer.data.files.ClipboardMode
import com.sonson.zettaiexplorer.data.files.ConflictChoice
import com.sonson.zettaiexplorer.data.files.ConflictDecision
import com.sonson.zettaiexplorer.data.files.FileOperations
import com.sonson.zettaiexplorer.data.files.FileSource
import com.sonson.zettaiexplorer.data.files.ListResult
import com.sonson.zettaiexplorer.data.files.OperationStatus
import com.sonson.zettaiexplorer.data.files.OperationTracker
import com.sonson.zettaiexplorer.data.files.PasteJob
import com.sonson.zettaiexplorer.data.files.PasteOutcome
import com.sonson.zettaiexplorer.data.files.PasteRunner
import com.sonson.zettaiexplorer.data.files.RenameResult
import com.sonson.zettaiexplorer.data.files.TrashedItem
import com.sonson.zettaiexplorer.data.files.VolumeSource
import com.sonson.zettaiexplorer.domain.NameProblem
import com.sonson.zettaiexplorer.domain.SortOrder
import com.sonson.zettaiexplorer.domain.StorageRoot
import com.sonson.zettaiexplorer.domain.TypeFilter
import com.sonson.zettaiexplorer.domain.canPasteInto
import com.sonson.zettaiexplorer.domain.checkName
import com.sonson.zettaiexplorer.domain.pathToExpand
import com.sonson.zettaiexplorer.domain.sortedWith
import com.sonson.zettaiexplorer.domain.volumeOf
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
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
import kotlinx.coroutines.withContext

/**
 * Explorer state: listing, selection, clipboard. Quick operations (delete, rename) run on [operationScope] (the
 * application scope). A paste is handed to [runner] (WorkManager) once its name clashes are settled here; progress and
 * results come back through [tracker], so the paste keeps going if the screen is destroyed.
 */
class BrowserViewModel(
    private val source: FileSource,
    private val operations: FileOperations,
    private val operationScope: CoroutineScope,
    /** Where browsing starts: the root of the internal storage, also the fallback when a volume goes away. */
    private val startRoot: File,
    private val runner: PasteRunner,
    private val tracker: OperationTracker,
    private val volumes: VolumeSource,
    private val io: CoroutineDispatcher,
) : ViewModel() {

    private val _state = MutableStateFlow(
        BrowserState(
            dir = startRoot,
            atRoot = true,
            root = startRoot,
            roots = listOf(StorageRoot(startRoot.path, null, primary = true)),
            treeExpanded = setOf(startRoot.path),
        ),
    )
    val state: StateFlow<BrowserState> = _state.asStateFlow()

    private val _events = Channel<BrowserEvent>(Channel.BUFFERED)
    val events: Flow<BrowserEvent> = _events.receiveAsFlow()

    private var loadJob: Job? = null
    private var pasteStart: Job? = null
    private var treeJob: Job? = null

    init {
        load()
        refreshVolumes()
        viewModelScope.launch {
            tracker.status.collect { status ->
                _state.update { it.copy(progress = (status as? OperationStatus.Running)?.progress) }
            }
        }
        viewModelScope.launch { tracker.outcomes.collect(::onPasteOutcome) }
    }

    fun open(dir: File) {
        _state.update {
            // Browsing a folder of another volume makes that volume the current root (path bar, Back, tree).
            val root = volumeOf(it.roots, dir)?.dir ?: it.root
            it.copy(
                dir = dir,
                root = root,
                atRoot = dir == root,
                selection = emptySet(),
                typeFilter = null,
                // The tree follows the folder being browsed: it opens the steps down to it.
                treeExpanded = it.treeExpanded + pathToExpand(root, dir),
            )
        }
        load()
    }

    /**
     * Re-reads the mounted volumes (at start, on resume, on refresh). If the volume being browsed is gone, browsing
     * falls back to the internal storage rather than showing a folder that no longer exists.
     */
    fun refreshVolumes() {
        viewModelScope.launch {
            val mounted = withContext(io) { volumes.roots() }.ifEmpty { listOf(StorageRoot(startRoot.path, null, true)) }
            val before = _state.value
            if (mounted == before.roots) return@launch
            _state.update { it.copy(roots = mounted) }
            when {
                mounted.none { it.path == before.root.path } -> open(startRoot)
                before.inTypeView -> load() // a card came or went: scan again
                else -> refreshTree()
            }
        }
    }

    /** Opens or closes a folder of the tree (a chevron tap) without leaving the folder being browsed. */
    fun toggleTreeNode(path: String) {
        _state.update {
            it.copy(treeExpanded = if (path in it.treeExpanded) it.treeExpanded - path else it.treeExpanded + path)
        }
        refreshTree()
    }

    /** Lists every file of [filter] on every mounted volume (a scan; see `FileSource.scan`). */
    fun openType(filter: TypeFilter) {
        _state.update { it.copy(typeFilter = filter, selection = emptySet()) }
        load()
    }

    /** Back: leaves selection mode first, then goes to the parent folder. False when there is nothing left to do. */
    fun up(): Boolean {
        val current = _state.value
        if (current.selecting) {
            clearSelection()
            return true
        }
        if (current.inTypeView) {
            _state.update { it.copy(typeFilter = null) }
            load()
            return true
        }
        if (current.atRoot) return false
        open(current.dir.parentFile?.takeIf { it.path.startsWith(current.root.path) } ?: current.root)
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

    fun toggleViewMode() = _state.update {
        it.copy(viewMode = if (it.viewMode == ViewMode.List) ViewMode.Grid else ViewMode.List)
    }

    fun refresh() {
        refreshVolumes()
        load()
    }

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
        if (state.inTypeView) return false // a scan result is not a folder
        return canPasteInto(state.dir, clipboard.paths.map(::File), clipboard.mode == ClipboardMode.Cut)
    }

    /**
     * "Paste here": settles every name clash with the user first (a background paste cannot ask), then hands the job
     * to the runner. Nothing starts if the screen goes away while a question is open.
     */
    fun paste() {
        val current = _state.value
        val clipboard = current.clipboard ?: return
        if (tracker.busy || pasteStart?.isActive == true || !canPaste(current)) return
        pasteStart = viewModelScope.launch {
            val decisions = linkedMapOf<String, ConflictChoice>()
            var forAll: ConflictChoice? = null
            for (name in operations.findConflicts(clipboard, current.dir)) {
                val choice = forAll ?: askConflict(name).let { decision ->
                    if (decision.applyToAll) forAll = decision.choice
                    decision.choice
                }
                decisions[name] = choice
            }
            runner.start(PasteJob(UUID.randomUUID().toString(), clipboard.mode, current.dir.path, clipboard.paths, decisions))
        }
    }

    fun cancelOperation() = runner.cancel()

    private suspend fun onPasteOutcome(outcome: PasteOutcome) {
        // After a move the files are gone from their old place, so the clipboard is spent; after a copy it stays.
        if (outcome.mode == ClipboardMode.Cut) _state.update { it.copy(clipboard = null) }
        _events.send(
            when (outcome) {
                is PasteOutcome.Finished -> BrowserEvent.Pasted(outcome.mode, outcome.result)
                is PasteOutcome.Cancelled -> BrowserEvent.PasteCancelled(outcome.done, outcome.total)
            },
        )
        load()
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
        refreshTree()
        loadJob?.cancel()
        val request = _state.value
        _state.update { it.copy(listing = Listing.Loading, scanning = false) }
        loadJob = viewModelScope.launch {
            val filter = request.typeFilter
            if (filter != null) {
                _state.update { it.copy(scanning = true) }
                source.scan(request.roots.map { it.dir }, filter, request.showHidden).collect { snapshot ->
                    val listing = when {
                        snapshot.entries.isNotEmpty() -> Listing.Content(snapshot.entries.sortedWith(request.sort))
                        snapshot.done -> Listing.Empty
                        else -> Listing.Loading
                    }
                    publish(listing, scanning = !snapshot.done)
                }
                return@launch
            }
            val listing = when (val result = source.list(request.dir, request.showHidden)) {
                is ListResult.Success ->
                    if (result.entries.isEmpty()) Listing.Empty
                    else Listing.Content(result.entries.sortedWith(request.sort))
                ListResult.NotADirectory -> Listing.NotADirectory
                ListResult.Unreadable -> Listing.Unreadable
            }
            publish(listing, scanning = false)
        }
    }

    /** Lists the sub-folders of every open tree folder, publishing each result as soon as it is known. */
    private fun refreshTree() {
        treeJob?.cancel()
        val request = _state.value
        treeJob = viewModelScope.launch {
            for (path in request.treeExpanded) {
                val folders = (source.list(File(path), request.showHidden) as? ListResult.Success)?.entries.orEmpty()
                    .filter { it.isDirectory }
                    .sortedBy { it.name.lowercase() }
                    .map { File(it.path) }
                _state.update { it.copy(treeChildren = it.treeChildren + (path to folders)) }
            }
        }
    }

    /** Shows [listing]; drops selected paths that no longer exist in it (deleted, moved away, or another folder). */
    private fun publish(listing: Listing, scanning: Boolean) = _state.update { state ->
        val visible = (listing as? Listing.Content)?.entries?.mapTo(HashSet()) { it.path }.orEmpty()
        state.copy(
            listing = listing,
            scanning = scanning,
            selection = state.selection.filterTo(LinkedHashSet()) { it in visible },
        )
    }
}
