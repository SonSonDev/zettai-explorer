package com.sonson.zettaiexplorer.ui.editor

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.files.FileOperations
import com.sonson.zettaiexplorer.data.files.TrashedItem
import com.sonson.zettaiexplorer.data.gallery.MediaIndex
import com.sonson.zettaiexplorer.data.images.ImageEditing
import com.sonson.zettaiexplorer.data.images.SaveFailure
import com.sonson.zettaiexplorer.data.images.SaveOutcome
import com.sonson.zettaiexplorer.domain.ColorAdjust
import com.sonson.zettaiexplorer.domain.CropAspect
import com.sonson.zettaiexplorer.domain.CropHandle
import com.sonson.zettaiexplorer.domain.CropRect
import com.sonson.zettaiexplorer.domain.EditHistory
import com.sonson.zettaiexplorer.domain.HideStyle
import com.sonson.zettaiexplorer.domain.HiddenZone
import com.sonson.zettaiexplorer.domain.ImageEdit
import com.sonson.zettaiexplorer.domain.PhotoFilter
import com.sonson.zettaiexplorer.domain.PixelSize
import com.sonson.zettaiexplorer.domain.SaveFormat
import com.sonson.zettaiexplorer.domain.ResizeSpec
import com.sonson.zettaiexplorer.domain.aspectValue
import com.sonson.zettaiexplorer.domain.cropForAspect
import com.sonson.zettaiexplorer.domain.draggedCrop
import com.sonson.zettaiexplorer.domain.editedFileName
import com.sonson.zettaiexplorer.domain.imageNameTags
import com.sonson.zettaiexplorer.domain.outputSize
import com.sonson.zettaiexplorer.domain.saveFormatFor
import com.sonson.zettaiexplorer.domain.taggedFileName
import com.sonson.zettaiexplorer.domain.uniqueName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

/** The tools the editor offers; more come with the next slices. */
enum class EditorTool { Crop, Resize, Light, Filters, Hide }

/** How an edit ended, for the viewer to say so. */
sealed interface EditOutcome {
    /** A copy [name] was written next to the original. */
    data class Copy(val name: String) : EditOutcome

    /** [originalPath] now holds the edit as [name] at [path]; the old file is in the trash as [originalItems], to bring back with an undo. */
    data class Replaced(val originalPath: String, val path: String, val name: String, val originalItems: List<TrashedItem>) : EditOutcome
}

sealed interface EditorEvent {
    data class Done(val outcome: EditOutcome) : EditorEvent
    data class Failed(val reason: SaveFailure) : EditorEvent
}

data class EditorState(
    val loading: Boolean = true,
    val failed: Boolean = false,
    val name: String = "",
    /** The picture's real size as it is shown, before any edit. */
    val size: PixelSize? = null,
    /** The preview as it was decoded, for "compare"; and the same with the turn and flip applied, which the crop frame is drawn over. */
    val original: Bitmap? = null,
    val turned: Bitmap? = null,
    val history: EditHistory = EditHistory(),
    /** The crop while a finger drags it; it joins the history when the finger lifts. */
    val draft: CropRect? = null,
    /** The sliders while a finger drags one; they join the history when it lifts. */
    val draftAdjust: ColorAdjust? = null,
    val tool: EditorTool = EditorTool.Crop,
    /** How the next zone drawn is hidden. */
    val hideStyle: HideStyle = HideStyle.Pixelate,
    val aspect: CropAspect = CropAspect.Free,
    val comparing: Boolean = false,
    val saving: Boolean = false,
    /** The picture carries a place and the saved format can leave it out: the switch is offered. */
    val canDropLocation: Boolean = false,
    val withoutLocation: Boolean = false,
) {
    /** Something would be written: a step was taken, or the place is to be left out of a plain copy. */
    val savable: Boolean get() = !edit.isUntouched || (canDropLocation && withoutLocation)

    val edit: ImageEdit get() = history.present

    /** The edit as drawn right now, with the crop being dragged. */
    val shownEdit: ImageEdit get() = edit.copy(crop = draft ?: edit.crop, adjust = draftAdjust ?: edit.adjust)

    /** The size of the picture that saving would write. */
    val output: PixelSize? get() = size?.let { outputSize(it, shownEdit) }

    /** The picture as the crop frame sees it. */
    val turnedSize: PixelSize? get() = turned?.let { PixelSize(it.width, it.height) }
}

/**
 * The image editor's state: the picture, the steps taken (with undo and redo), the tool shown, and the saving. Saving runs on the
 * application scope so it finishes if the screen is closed, and never overwrites: a copy gets a free name, and a replacement sends the old
 * file to the trash first.
 */
class ImageEditorViewModel(
    private val path: String,
    private val editor: ImageEditing,
    private val operations: FileOperations,
    private val index: MediaIndex,
    private val operationScope: CoroutineScope,
    /** Told when a picture was rewritten in place, so cached copies of it are dropped. */
    private val onPictureRewritten: () -> Unit = {},
    private val previewSide: Int = PreviewSide,
) : ViewModel() {
    private val _state = MutableStateFlow(EditorState(name = File(path).name))
    val state: StateFlow<EditorState> = _state.asStateFlow()

    private val _events = Channel<EditorEvent>(Channel.BUFFERED)
    val events: Flow<EditorEvent> = _events.receiveAsFlow()

    init {
        viewModelScope.launch {
            val opened = editor.open(File(path), previewSide)
            if (opened == null) {
                _state.update { it.copy(loading = false, failed = true) }
            } else {
                val jpeg = saveFormatFor(File(path).name) == SaveFormat.Jpeg
                _state.update {
                    it.copy(loading = false, size = opened.size, original = opened.preview, turned = opened.preview, canDropLocation = opened.hasLocation && jpeg)
                }
            }
        }
    }

    fun setTool(tool: EditorTool) = _state.update { it.copy(tool = tool) }

    fun setWithoutLocation(without: Boolean) = _state.update { it.copy(withoutLocation = without) }

    fun setComparing(comparing: Boolean) = _state.update { it.copy(comparing = comparing) }

    /** The editor has closed: lets go of the pictures it held (the view model itself stays until the activity ends). */
    fun release() = _state.update { it.copy(original = null, turned = null) }

    // The steps ---------------------------------------------------------------------------------------------------------

    fun rotateRight() = step { it.rotatedRight() }

    fun rotateLeft() = step { it.rotatedLeft() }

    fun flipHorizontally() = step { it.flippedHorizontally() }

    fun flipVertically() = step { it.flippedVertically() }

    fun setResize(resize: ResizeSpec) = step { it.copy(resize = resize) }

    fun setFilter(filter: PhotoFilter) = step { it.copy(filter = filter) }

    fun setHideStyle(style: HideStyle) = _state.update { it.copy(hideStyle = style) }

    /** A zone was drawn on the picture: it is hidden in the style chosen, as one step (undo takes it off). */
    fun hideZone(rect: CropRect) {
        val style = _state.value.hideStyle
        step { it.copy(zones = it.zones + HiddenZone(rect, style)) }
    }

    /** A slider moved: the picture follows at once, and one step is recorded when the finger lifts. */
    fun dragAdjust(adjust: ColorAdjust) = _state.update { it.copy(draftAdjust = adjust) }

    fun endAdjust() {
        val draft = _state.value.draftAdjust ?: return
        _state.update { it.copy(draftAdjust = null, history = it.history.push(it.edit.copy(adjust = draft))) }
    }

    /** Puts the three sliders back to zero, as one step. */
    fun resetAdjust() = step { it.copy(adjust = ColorAdjust()) }

    /** Holds the crop to [aspect]: the frame takes the biggest such shape around where it was. */
    fun setAspect(aspect: CropAspect) {
        val current = _state.value
        val shown = current.turnedSize
        _state.update { it.copy(aspect = aspect) }
        val ratio = shown?.let { aspectValue(aspect, it) } ?: return
        step { it.copy(crop = cropForAspect(it.crop, ratio, shown)) }
    }

    fun undo() = history { it.undo() }

    fun redo() = history { it.redo() }

    private fun step(change: (ImageEdit) -> ImageEdit) = history { it.push(change(it.present)) }

    private fun history(change: (EditHistory) -> EditHistory) {
        val before = _state.value
        val next = change(before.history)
        if (next == before.history) return
        _state.update { it.copy(history = next, draft = null, draftAdjust = null) }
        val shapeChanged = before.edit.quarterTurns != next.present.quarterTurns || before.edit.mirrored != next.present.mirrored
        if (shapeChanged || before.edit.zones != next.present.zones) turnPreview(next.present)
    }

    /** Redraws the turned preview when the turn or the flip changed (the crop and the resize do not touch the pixels shown). */
    private fun turnPreview(edit: ImageEdit) {
        val base = _state.value.original ?: return
        viewModelScope.launch {
            val turned = editor.turned(base, edit.copy(crop = CropRect.Full, resize = ResizeSpec.Original, adjust = ColorAdjust(), filter = PhotoFilter.None))
            val shown = editor.hidden(turned, edit.zones)
            _state.update { if (it.edit == edit) it.copy(turned = shown) else it }
        }
    }

    // The crop being dragged --------------------------------------------------------------------------------------------

    fun dragCrop(handle: CropHandle, dx: Float, dy: Float) {
        val current = _state.value
        val shown = current.turnedSize ?: return
        val from = current.draft ?: current.edit.crop
        _state.update { it.copy(draft = draggedCrop(from, handle, dx, dy, aspectValue(current.aspect, shown), shown)) }
    }

    fun endCrop() {
        val draft = _state.value.draft ?: return
        _state.update { it.copy(draft = null, history = it.history.push(it.edit.copy(crop = draft))) }
    }

    // Saving ------------------------------------------------------------------------------------------------------------

    /** Writes the edited picture next to the original under a free name. */
    fun saveCopy() = save(replace = false)

    /** Writes the edited picture in place of the original, which goes to the trash (the viewer offers the undo). */
    fun replaceOriginal() = save(replace = true)

    private fun save(replace: Boolean) {
        val current = _state.value
        if (current.saving || !current.savable) return
        _state.update { it.copy(saving = true) }
        val edit = current.edit
        operationScope.launch {
            val source = File(path)
            val format = saveFormatFor(source.name)
            val folder = source.parentFile
            val fitting = editedFileName(source.name, format)
            // A replacement written in the original's own format keeps its path; otherwise the new extension goes with it.
            // A copy says what it changed ("photo-crop-rotate.jpg"); a replacement keeps the name, or the one its new format needs.
            val wanted = if (replace) fitting else taggedFileName(fitting, imageNameTags(edit, current.canDropLocation && current.withoutLocation))
            val finalName = if (replace && fitting == source.name) source.name else uniqueName(wanted) { File(folder, it).exists() }
            val finalFile = File(folder, finalName)
            val written = if (replace) File(folder, ".$finalName.edit") else finalFile
            val withLocation = !(current.canDropLocation && current.withoutLocation)
            when (val outcome = editor.save(source, edit, format, written, keepDate = !replace, withLocation = withLocation)) {
                is SaveOutcome.Failed -> fail(outcome.reason)
                SaveOutcome.Saved -> if (replace) finishReplace(source, written, finalFile) else finishCopy(finalFile)
            }
        }
    }

    private suspend fun finishCopy(copy: File) {
        index.rescan(listOf(copy.path))
        _events.send(EditorEvent.Done(EditOutcome.Copy(copy.name)))
    }

    private suspend fun finishReplace(original: File, written: File, finalFile: File) {
        val trashed = operations.delete(listOf(original.path))
        if (trashed.isEmpty()) {
            written.delete()
            return fail(SaveFailure.CouldNotWrite)
        }
        if (!written.renameTo(finalFile)) {
            operations.restore(trashed)
            written.delete()
            return fail(SaveFailure.CouldNotWrite)
        }
        onPictureRewritten()
        index.rescan(listOf(original.path, finalFile.path))
        _events.send(EditorEvent.Done(EditOutcome.Replaced(original.path, finalFile.path, finalFile.name, trashed)))
    }

    private suspend fun fail(reason: SaveFailure) {
        _state.update { it.copy(saving = false) }
        _events.send(EditorEvent.Failed(reason))
    }

    private companion object {
        /** The longer side of the preview the screen works on; saving always reads the picture again at full size. */
        const val PreviewSide = 1600
    }
}
