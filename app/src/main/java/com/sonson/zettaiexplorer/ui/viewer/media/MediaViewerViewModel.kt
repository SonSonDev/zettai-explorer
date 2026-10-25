package com.sonson.zettaiexplorer.ui.viewer.media

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.favourites.FavouriteStore
import com.sonson.zettaiexplorer.data.files.FileOperations
import com.sonson.zettaiexplorer.data.files.RenameResult
import com.sonson.zettaiexplorer.data.files.TrashedItem
import com.sonson.zettaiexplorer.data.images.MediaDetailsReader
import com.sonson.zettaiexplorer.data.tags.TagStore
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.domain.MediaDetails
import com.sonson.zettaiexplorer.domain.NameProblem
import com.sonson.zettaiexplorer.domain.checkName
import com.sonson.zettaiexplorer.domain.fileTypeOf
import com.sonson.zettaiexplorer.ui.browser.RenamePrompt
import com.sonson.zettaiexplorer.ui.editor.EditOutcome
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

/** What the media viewer shows and edits. [entries] are the images, GIFs and videos of the folder or view it was opened from. */
data class MediaViewerState(
    /** False until [MediaViewerViewModel.open] has been called; an empty list after that means there is nothing left to show. */
    val opened: Boolean = false,
    val entries: List<FileEntry> = emptyList(),
    val favourites: Set<String> = emptySet(),
    val tags: Map<String, List<String>> = emptyMap(),
    /** The path whose tags are being edited in the tag dialog. */
    val tagging: String? = null,
    val rename: RenamePrompt? = null,
    /** What the details panel shows; null while it is closed. */
    val details: MediaDetails? = null,
    /** Something was deleted or renamed: the explorer's listing is out of date and must be reloaded when the viewer closes. */
    val changed: Boolean = false,
) {
    /** Every tag in use, sorted ignoring case. */
    val allTags: List<String> get() = tags.values.flatten().distinct().sortedBy { it.lowercase() }
}

sealed interface MediaEvent {
    /** [entry] went to the trash from position [index]; [items] undo it. */
    data class Deleted(val entry: FileEntry, val index: Int, val items: List<TrashedItem>) : MediaEvent
    data object DeleteFailed : MediaEvent
    data object RenameFailed : MediaEvent
}

/**
 * The media viewer's state and its edits of the file on screen: favourite, tags, rename, delete (to the trash, with undo). Writes run
 * on the application scope so they finish if the screen is closed. The explorer's own state is untouched: it reloads when the viewer
 * closes if [MediaViewerState.changed].
 */
class MediaViewerViewModel(
    private val operations: FileOperations,
    private val favourites: FavouriteStore,
    private val tags: TagStore,
    private val operationScope: CoroutineScope,
    /** Told when a picture was rewritten in place (an edit undone), so cached copies of it are dropped. */
    private val onPictureRewritten: () -> Unit = {},
    private val detailsReader: MediaDetailsReader = MediaDetailsReader(Dispatchers.IO),
) : ViewModel() {
    private val _state = MutableStateFlow(MediaViewerState())
    val state: StateFlow<MediaViewerState> = _state.asStateFlow()

    private val _events = Channel<MediaEvent>(Channel.BUFFERED)
    val events: Flow<MediaEvent> = _events.receiveAsFlow()

    init {
        viewModelScope.launch { favourites.paths.collect { paths -> _state.update { it.copy(favourites = paths.toSet()) } } }
        viewModelScope.launch { tags.tagsByPath.collect { map -> _state.update { it.copy(tags = map) } } }
    }

    /** Takes the media among [entries] (the explorer's listing in its order). Does nothing the second time: the list is then ours. */
    fun open(entries: List<FileEntry>) {
        if (_state.value.opened) return
        _state.update { it.copy(opened = true, entries = entries.filter { entry -> !entry.missing && entry.type.isMedia() }) }
    }

    // --- details

    /** Reads [entry]'s details off the main thread and opens the panel when they are ready. */
    fun openDetails(entry: FileEntry) {
        viewModelScope.launch { _state.update { it.copy(details = detailsReader.read(File(entry.path), entry.type)) } }
    }

    fun closeDetails() = _state.update { it.copy(details = null) }

    // --- favourite and tags

    fun toggleFavourite(path: String) {
        val starred = path in _state.value.favourites
        operationScope.launch { if (starred) favourites.remove(listOf(path)) else favourites.add(listOf(path)) }
    }

    fun openTags(path: String) = _state.update { it.copy(tagging = path) }

    fun closeTags() = _state.update { it.copy(tagging = null) }

    fun toggleTag(name: String) {
        val current = _state.value
        val path = current.tagging ?: return
        val has = name in current.tags[path].orEmpty()
        operationScope.launch { if (has) tags.remove(listOf(path), name) else tags.add(listOf(path), name) }
    }

    fun createTag(typed: String) {
        val path = _state.value.tagging ?: return
        operationScope.launch { tags.add(listOf(path), typed) }
    }

    // --- delete, with undo

    fun delete(path: String) {
        val entries = _state.value.entries
        val index = entries.indexOfFirst { it.path == path }
        if (index < 0) return
        val entry = entries[index]
        operationScope.launch {
            val items = operations.delete(listOf(path))
            if (items.isEmpty()) {
                _events.send(MediaEvent.DeleteFailed)
            } else {
                _state.update { state -> state.copy(entries = state.entries.filterNot { it.path == path }, changed = true) }
                _events.send(MediaEvent.Deleted(entry, index, items))
            }
        }
    }

    /** Brings a deleted file back from the trash and puts it where it was in the list. */
    fun undoDelete(deleted: MediaEvent.Deleted) {
        operationScope.launch {
            operations.restore(deleted.items)
            _state.update { state ->
                val at = deleted.index.coerceIn(0, state.entries.size)
                state.copy(entries = state.entries.toMutableList().apply { add(at, deleted.entry) }, changed = true)
            }
        }
    }

    // --- edit

    /** The picture at [EditOutcome.Replaced.originalPath] now holds the edit (possibly under a new name): the list shows it, thumbnails and all. */
    fun replaced(outcome: EditOutcome.Replaced) {
        _state.update { state -> state.copy(entries = reassigned(state.entries, outcome.originalPath, outcome.path), changed = true) }
    }

    /** Brings the original back: the edit goes to the trash and the old file returns from it. */
    fun undoReplace(outcome: EditOutcome.Replaced) {
        operationScope.launch {
            operations.delete(listOf(outcome.path))
            operations.restore(outcome.originalItems)
            onPictureRewritten()
            _state.update { state -> state.copy(entries = reassigned(state.entries, outcome.path, outcome.originalPath), changed = true) }
        }
    }

    /** The entry at [from] now lies at [to], with the name, size and date that file has now (a changed date makes the picture load again). */
    private fun reassigned(entries: List<FileEntry>, from: String, to: String): List<FileEntry> {
        val file = File(to)
        return entries.map { entry ->
            if (entry.path != from) entry else entry.copy(path = to, name = file.name, sizeBytes = file.length(), modifiedMillis = file.lastModified())
        }
    }

    // --- rename

    fun requestRename(path: String) {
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
                is RenameResult.Renamed -> _state.update { state -> state.copy(rename = null, entries = renamed(state.entries, prompt.path, result.newPath), changed = true) }
                is RenameResult.Invalid -> _state.update { state -> state.copy(rename = state.rename?.copy(problem = result.problem)) }
                RenameResult.SourceMissing, RenameResult.Failed -> {
                    _state.update { it.copy(rename = null) }
                    _events.send(MediaEvent.RenameFailed)
                }
            }
        }
    }

    /** The list with [oldPath] under its new name; it leaves the list if the new extension is no longer an image or a video. */
    private fun renamed(entries: List<FileEntry>, oldPath: String, newPath: String): List<FileEntry> {
        val name = File(newPath).name
        val type = fileTypeOf(name, false)
        return entries.mapNotNull { entry ->
            when {
                entry.path != oldPath -> entry
                type.isMedia() -> entry.copy(path = newPath, name = name, type = type)
                else -> null
            }
        }
    }
}

/** Images, GIFs and videos: what the viewer pages through. */
fun FileType.isMedia(): Boolean = this == FileType.Image || this == FileType.Gif || this == FileType.Video
