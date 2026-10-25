package com.sonson.zettaiexplorer.ui.videoeditor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.video.VideoExportJob
import com.sonson.zettaiexplorer.data.video.VideoExportStarter
import com.sonson.zettaiexplorer.domain.MediaDetails
import com.sonson.zettaiexplorer.domain.PixelSize
import com.sonson.zettaiexplorer.domain.ResizeSpec
import com.sonson.zettaiexplorer.domain.VideoEdit
import com.sonson.zettaiexplorer.domain.videoOutputSize
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class VideoEditorState(
    val loading: Boolean = true,
    val failed: Boolean = false,
    val name: String = "",
    val durationMs: Long = 0L,
    /** The picture's size as it is shown (the video's own turn applied). */
    val size: PixelSize? = null,
    val edit: VideoEdit = VideoEdit(),
) {
    /** The size the exported picture will have. */
    val output: PixelSize? get() = size?.let { videoOutputSize(it, edit.resize) }

    val clipLengthMs: Long get() = edit.clipLength(durationMs)

    /** Something would change, so there is something to export. */
    val savable: Boolean get() = !loading && !failed && durationMs > 0L && !edit.isUntouched(durationMs)
}

sealed interface VideoEditorEvent {
    /** The export was handed to the background; [replace] says whether the original will be replaced. */
    data class Started(val replace: Boolean) : VideoEditorEvent
}

/**
 * The video editor's state: what the video is, and the three things that can change (the part kept, the sound, the size). Saving does not
 * run the export here: it hands a job to [starter], which carries on in the background with a notification after the screen is closed.
 */
class VideoEditorViewModel(
    val path: String,
    private val readDetails: suspend (File) -> MediaDetails,
    private val starter: VideoExportStarter,
) : ViewModel() {
    private val _state = MutableStateFlow(VideoEditorState(name = File(path).name))
    val state: StateFlow<VideoEditorState> = _state.asStateFlow()

    private val _events = Channel<VideoEditorEvent>(Channel.BUFFERED)
    val events: Flow<VideoEditorEvent> = _events.receiveAsFlow()

    init {
        viewModelScope.launch {
            val details = readDetails(File(path))
            val duration = details.durationMillis
            if (duration == null || duration <= 0L) {
                _state.update { it.copy(loading = false, failed = true) }
            } else {
                val size = if (details.width != null && details.height != null) PixelSize(details.width, details.height) else null
                _state.update { it.copy(loading = false, durationMs = duration, size = size) }
            }
        }
    }

    /** The two trim handles moved to [startMs] and [endMs] (they are held inside the video and apart). */
    fun setTrim(startMs: Long, endMs: Long) = _state.update { it.copy(edit = it.edit.trimmedTo(startMs, endMs, it.durationMs)) }

    fun setMuted(muted: Boolean) = _state.update { it.copy(edit = it.edit.copy(muted = muted)) }

    fun setResize(resize: ResizeSpec) = _state.update { it.copy(edit = it.edit.copy(resize = resize)) }

    /** Starts the export next to the original under a free name. */
    fun saveCopy() = save(replace = false)

    /** Starts the export; when it is done it takes the original's place and the original goes to the trash. */
    fun replaceOriginal() = save(replace = true)

    private fun save(replace: Boolean) {
        val current = _state.value
        if (!current.savable) return
        val edit = current.edit
        val height = if (edit.resize == ResizeSpec.Original) null else current.output?.height
        starter.start(VideoExportJob(path, edit.startMs, edit.endMs, edit.muted, height, replace))
        _events.trySend(VideoEditorEvent.Started(replace))
    }
}
