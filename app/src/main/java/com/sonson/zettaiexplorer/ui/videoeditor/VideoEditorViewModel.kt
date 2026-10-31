package com.sonson.zettaiexplorer.ui.videoeditor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.graphics.Bitmap
import com.sonson.zettaiexplorer.data.video.VideoExportJob
import com.sonson.zettaiexplorer.data.video.VideoStrip
import com.sonson.zettaiexplorer.data.video.VideoExportStarter
import com.sonson.zettaiexplorer.domain.CropAspect
import com.sonson.zettaiexplorer.domain.CropHandle
import com.sonson.zettaiexplorer.domain.CropRect
import com.sonson.zettaiexplorer.domain.DefaultGifFps
import com.sonson.zettaiexplorer.domain.DefaultGifSide
import com.sonson.zettaiexplorer.domain.MediaDetails
import com.sonson.zettaiexplorer.domain.PixelSize
import com.sonson.zettaiexplorer.domain.ResizeSpec
import com.sonson.zettaiexplorer.domain.VideoEdit
import com.sonson.zettaiexplorer.domain.aspectValue
import com.sonson.zettaiexplorer.domain.cropForAspect
import com.sonson.zettaiexplorer.domain.draggedCrop
import com.sonson.zettaiexplorer.domain.gifFits
import com.sonson.zettaiexplorer.domain.gifFrameCount
import com.sonson.zettaiexplorer.domain.gifOutputSize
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

/** How many pictures the trim strip is made of. */
const val StripFrames = 10

data class VideoEditorState(
    val loading: Boolean = true,
    val failed: Boolean = false,
    val name: String = "",
    val durationMs: Long = 0L,
    /** The picture's size as it is shown (the video's own turn applied). */
    val size: PixelSize? = null,
    val edit: VideoEdit = VideoEdit(),
    /** Making a GIF of the part kept instead of a video. */
    val gifMode: Boolean = false,
    val gifFps: Int = DefaultGifFps,
    val gifSide: Int = DefaultGifSide,
    /** The crop tool is shown: the frame can be dragged over the picture. */
    val cropping: Boolean = false,
    val cropAspect: CropAspect = CropAspect.Free,
    /** The crop while a finger drags it; it becomes the edit's when the finger lifts. */
    val cropDraft: CropRect? = null,
) {
    /** The crop as drawn right now, with the frame being dragged. */
    val shownCrop: CropRect get() = cropDraft ?: edit.crop

    /** The size the exported picture will have. */
    val output: PixelSize? get() = size?.let { if (gifMode) gifOutputSize(it, gifSide) else videoOutputSize(it, edit.resize, shownCrop) }

    /** How many pictures the GIF would hold. */
    val gifFrames: Int get() = gifFrameCount(clipLengthMs, gifFps)

    /** The part kept is too long for a GIF at this rate. */
    val gifTooLong: Boolean get() = gifMode && !gifFits(clipLengthMs, gifFps)

    val clipLengthMs: Long get() = edit.clipLength(durationMs)

    /** How long the exported video lasts, the speed counted. */
    val outputLengthMs: Long get() = edit.outputLength(durationMs)

    /** Something would change, so there is something to export. */
    val savable: Boolean get() = !loading && !failed && durationMs > 0L && if (gifMode) !gifTooLong else !edit.isUntouched(durationMs)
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
    /** Where the pictures of the trim strip come from; null (tests) leaves the strip empty. */
    private val strip: VideoStrip? = null,
) : ViewModel() {
    private val _state = MutableStateFlow(VideoEditorState(name = File(path).name))
    val state: StateFlow<VideoEditorState> = _state.asStateFlow()

    private val _thumbnails = MutableStateFlow<List<Bitmap?>>(List(StripFrames) { null })

    /** The pictures of the trim strip, one per equal slice of the video; null for a slice not ready yet (or unreadable). */
    val thumbnails: StateFlow<List<Bitmap?>> = _thumbnails.asStateFlow()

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
                strip?.frames(File(path), duration, StripFrames)?.collect { (index, picture) ->
                    _thumbnails.update { list -> list.toMutableList().also { it[index] = picture } }
                }
            }
        }
    }

    /** The two trim handles moved to [startMs] and [endMs] (they are held inside the video and apart). */
    fun setTrim(startMs: Long, endMs: Long) = _state.update { it.copy(edit = it.edit.trimmedTo(startMs, endMs, it.durationMs)) }

    fun setGifMode(on: Boolean) = _state.update { it.copy(gifMode = on, cropping = if (on) false else it.cropping) }

    /** Shows or hides the crop tool (the crop made stays). */
    fun setCropping(on: Boolean) = _state.update { it.copy(cropping = on, gifMode = if (on) false else it.gifMode) }

    /** Holds the crop to [aspect]: the frame takes the biggest such shape around where it was. */
    fun setCropAspect(aspect: CropAspect) {
        val size = _state.value.size ?: return
        _state.update { it.copy(cropAspect = aspect) }
        val ratio = aspectValue(aspect, size) ?: return
        _state.update { it.copy(edit = it.edit.copy(crop = cropForAspect(it.edit.crop, ratio, size)), cropDraft = null) }
    }

    fun dragCrop(handle: CropHandle, dx: Float, dy: Float) {
        val current = _state.value
        val size = current.size ?: return
        val from = current.cropDraft ?: current.edit.crop
        _state.update { it.copy(cropDraft = draggedCrop(from, handle, dx, dy, aspectValue(it.cropAspect, size), size)) }
    }

    fun endCrop() {
        val draft = _state.value.cropDraft ?: return
        _state.update { it.copy(cropDraft = null, edit = it.edit.copy(crop = draft)) }
    }

    fun resetCrop() = _state.update { it.copy(edit = it.edit.copy(crop = CropRect.Full), cropDraft = null, cropAspect = CropAspect.Free) }

    fun setGifFps(fps: Int) = _state.update { it.copy(gifFps = fps) }

    fun setGifSide(side: Int) = _state.update { it.copy(gifSide = side) }

    fun setMuted(muted: Boolean) = _state.update { it.copy(edit = it.edit.copy(muted = muted)) }

    fun setSpeed(speed: Float) = _state.update { it.copy(edit = it.edit.copy(speed = speed)) }

    fun setResize(resize: ResizeSpec) = _state.update { it.copy(edit = it.edit.copy(resize = resize)) }

    /** Starts the export next to the original under a free name. */
    fun saveCopy() = save(replace = false)

    /** Starts the export; when it is done it takes the original's place and the original goes to the trash. */
    fun replaceOriginal() = save(replace = true)

    private fun save(replace: Boolean) {
        val current = _state.value
        if (!current.savable) return
        val edit = current.edit
        if (current.gifMode) {
            // A GIF is always a new file: it never takes a video's place.
            starter.start(VideoExportJob(path, edit.startMs, edit.endMs, muted = true, height = null, replace = false, gifFps = current.gifFps, gifSide = current.gifSide))
            _events.trySend(VideoEditorEvent.Started(replace = false))
            return
        }
        // A resize or a crop fixes the exported picture's size (even sides); without either, the encoder keeps the source's.
        val sized = edit.resize != ResizeSpec.Original || edit.crop != CropRect.Full
        val output = current.output
        starter.start(
            VideoExportJob(
                path, edit.startMs, edit.endMs, edit.muted, if (sized) output?.height else null, replace,
                speed = edit.speed, width = if (sized) output?.width else null, crop = edit.crop,
            ),
        )
        _events.trySend(VideoEditorEvent.Started(replace))
    }
}
