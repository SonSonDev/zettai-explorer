package com.sonson.zettaiexplorer.ui.viewer.media

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.favourites.FavouriteStore
import com.sonson.zettaiexplorer.data.files.FileOperations
import com.sonson.zettaiexplorer.data.files.RenameResult
import com.sonson.zettaiexplorer.data.files.TrashedItem
import com.sonson.zettaiexplorer.data.gallery.MediaIndex
import com.sonson.zettaiexplorer.data.images.MediaDetailsReader
import com.sonson.zettaiexplorer.data.video.FrameGrabbing
import com.sonson.zettaiexplorer.data.settings.SettingsStore
import com.sonson.zettaiexplorer.data.tags.TagStore
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.domain.MediaDetails
import com.sonson.zettaiexplorer.domain.NameProblem
import com.sonson.zettaiexplorer.domain.checkName
import com.sonson.zettaiexplorer.domain.frameFileName
import com.sonson.zettaiexplorer.domain.resumePointFor
import com.sonson.zettaiexplorer.domain.resumeStartMs
import com.sonson.zettaiexplorer.domain.fileTypeOf
import com.sonson.zettaiexplorer.domain.uniqueName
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
    /** The path about to go to the trash: the dialog asks first. */
    val confirmDelete: String? = null,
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
    data object DeleteFailed : MediaEvent
    data object RenameFailed : MediaEvent

    /** A picture taken from a video was saved as [name] next to it. */
    data class FrameSaved(val name: String) : MediaEvent

    data object FrameFailed : MediaEvent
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
    private val frames: FrameGrabbing,
    private val index: MediaIndex,
    /** Told when a picture was rewritten in place (an edit undone), so cached copies of it are dropped. */
    private val onPictureRewritten: () -> Unit = {},
    private val detailsReader: MediaDetailsReader = MediaDetailsReader(Dispatchers.IO),
    /** Where long videos were left; null (tests) remembers nothing. */
    private val settings: SettingsStore? = null,
) : ViewModel() {
    private val _state = MutableStateFlow(MediaViewerState())
    val state: StateFlow<MediaViewerState> = _state.asStateFlow()

    private val _events = Channel<MediaEvent>(Channel.BUFFERED)
    val events: Flow<MediaEvent> = _events.receiveAsFlow()

    private val watching = listOf(
        viewModelScope.launch { favourites.paths.collect { paths -> _state.update { it.copy(favourites = paths.toSet()) } } },
        viewModelScope.launch { tags.tagsByPath.collect { map -> _state.update { it.copy(tags = map) } } },
    )

    /** The viewer is closed for good (not turned): stops following the stars and the tags, since nothing will read them again. */
    fun release() = watching.forEach { it.cancel() }

    /** Takes the media among [entries] (the explorer's listing in its order). Does nothing the second time: the list is then ours. */
    fun open(entries: List<FileEntry>) {
        if (_state.value.opened) return
        _state.update { it.copy(opened = true, entries = entries.filter { entry -> !entry.missing && entry.type.isMedia() }) }
    }

    // --- frame capture

    /**
     * Saves the picture of [video] at [positionMs] as a JPEG next to it ("clip-frame-1m05s.jpg", a free name if taken), with the video's date so it
     * sits beside it in the Gallery. Written under a hidden ".part" name and renamed when complete, on the application scope so it finishes if the
     * screen is closed.
     */
    /** Where the video at [path] restarts: a few seconds before where it was left, or 0 for a short, new or finished one. */
    suspend fun resumeStart(path: String): Long = settings?.videoResume(path)?.let(::resumeStartMs) ?: 0L

    /** Remembers where the video at [path] was left (or forgets it if it is short, barely started or finished); on the application scope so it lands when the screen closes. */
    fun rememberPosition(path: String, positionMs: Long, durationMs: Long) {
        val store = settings ?: return
        val point = resumePointFor(positionMs, durationMs)
        // A video that never loaded (duration 0) says nothing about where it was left.
        if (durationMs <= 0L) return
        operationScope.launch { store.setVideoResume(path, point) }
    }

    fun captureFrame(video: String, positionMs: Long) {
        operationScope.launch {
            val source = File(video)
            val folder = source.parentFile
            if (folder == null) {
                _events.send(MediaEvent.FrameFailed)
                return@launch
            }
            val name = uniqueName(frameFileName(source.name, positionMs)) { File(folder, it).exists() }
            val target = File(folder, name)
            val part = File(folder, ".$name.part")
            if (!frames.grab(source, positionMs, part) || !part.renameTo(target)) {
                part.delete()
                _events.send(MediaEvent.FrameFailed)
                return@launch
            }
            target.setLastModified(source.lastModified())
            index.rescan(listOf(target.path))
            _events.send(MediaEvent.FrameSaved(name))
        }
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

    // --- delete (asks first, then to the trash)

    fun requestDelete(path: String) {
        if (_state.value.entries.none { it.path == path }) return
        _state.update { it.copy(confirmDelete = path) }
    }

    fun dismissDelete() = _state.update { it.copy(confirmDelete = null) }

    /** The file the dialog asked about goes to the trash and leaves the list (the viewer then shows the next one). */
    fun confirmDelete() {
        val path = _state.value.confirmDelete ?: return
        _state.update { it.copy(confirmDelete = null) }
        operationScope.launch {
            val items = operations.delete(listOf(path))
            if (items.isEmpty()) {
                _events.send(MediaEvent.DeleteFailed)
            } else {
                _state.update { state -> state.copy(entries = state.entries.filterNot { it.path == path }, changed = true) }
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
