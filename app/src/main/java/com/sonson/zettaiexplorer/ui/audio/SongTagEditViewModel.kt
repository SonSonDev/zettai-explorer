package com.sonson.zettaiexplorer.ui.audio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.audio.SongTagFailure
import com.sonson.zettaiexplorer.data.audio.SongTagRead
import com.sonson.zettaiexplorer.data.audio.SongTagSave
import com.sonson.zettaiexplorer.data.audio.SongTagUpdater
import com.sonson.zettaiexplorer.domain.CoverEdit
import com.sonson.zettaiexplorer.domain.SongTagField
import com.sonson.zettaiexplorer.domain.SongTags
import com.sonson.zettaiexplorer.domain.SongTagsForm
import com.sonson.zettaiexplorer.domain.SongTagsParse
import com.sonson.zettaiexplorer.domain.parseSongTagsForm
import com.sonson.zettaiexplorer.domain.toForm
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

sealed interface SongTagEditState {
    data object Loading : SongTagEditState

    /** The tags could not be read: nothing to edit. */
    data class Unavailable(val reason: SongTagFailure) : SongTagEditState

    /**
     * [invalid] marks the number fields that failed the last save; [saveFailure] is why the last save did not go through (the file is then
     * exactly as it was). [changed] says whether the form or the picture differs from what the file holds, which is what enables Save.
     * [cover] is the picture to show (the file's own, the chosen one, or none once removed); [coverUnreadable] says the last chosen
     * image could not be used.
     */
    class Editing(
        val fileName: String,
        val form: SongTagsForm,
        val cover: ByteArray? = null,
        val coverUnreadable: Boolean = false,
        val preparingCover: Boolean = false,
        val changed: Boolean = false,
        val invalid: Set<SongTagField> = emptySet(),
        val saving: Boolean = false,
        val saveFailure: SongTagFailure? = null,
    ) : SongTagEditState {
        fun copy(
            form: SongTagsForm = this.form,
            cover: ByteArray? = this.cover,
            coverUnreadable: Boolean = this.coverUnreadable,
            preparingCover: Boolean = this.preparingCover,
            changed: Boolean = this.changed,
            invalid: Set<SongTagField> = this.invalid,
            saving: Boolean = this.saving,
            saveFailure: SongTagFailure? = this.saveFailure,
        ) = Editing(fileName, form, cover, coverUnreadable, preparingCover, changed, invalid, saving, saveFailure)
    }

    /** The file holds [tags] now; the screen closes and tells the others. */
    data class Saved(val path: String, val tags: SongTags) : SongTagEditState
}

/**
 * Edits the metadata of one song: loads the tags of the file, validates the form and saves through [SongTagUpdater]. [prepareCover]
 * turns the address of a picture the user chose into the bytes of a cover (reduced, JPEG), null when it is not a usable picture.
 */
class SongTagEditViewModel(
    private val path: String,
    private val updater: SongTagUpdater,
    private val prepareCover: suspend (address: String) -> ByteArray?,
) : ViewModel() {
    private val mutableState = MutableStateFlow<SongTagEditState>(SongTagEditState.Loading)
    val state: StateFlow<SongTagEditState> = mutableState.asStateFlow()

    /** What the file held when it was read: the baseline for "changed" and for the fields the writer touches. */
    private var original = SongTags()
    private var originalCover: ByteArray? = null
    private var coverEdit: CoverEdit = CoverEdit.Keep

    init {
        viewModelScope.launch {
            mutableState.value = when (val read = updater.load(path)) {
                is SongTagRead.Failed -> SongTagEditState.Unavailable(read.reason)
                is SongTagRead.Read -> {
                    original = read.tags
                    originalCover = read.cover
                    SongTagEditState.Editing(File(path).name, read.tags.toForm(), cover = read.cover)
                }
            }
        }
    }

    fun edit(form: SongTagsForm) = mutableState.update { state ->
        if (state !is SongTagEditState.Editing || state.saving) state
        else state.copy(form = form, changed = changed(form), invalid = emptySet(), saveFailure = null)
    }

    private fun changed(form: SongTagsForm) = form != original.toForm() || coverEdit != CoverEdit.Keep

    /** Uses the picture at [address] (from the system picker) as the song's cover; it is only written to the file on Save. */
    fun pickCover(address: String) {
        val editing = mutableState.value as? SongTagEditState.Editing ?: return
        if (editing.saving || editing.preparingCover) return
        mutableState.value = editing.copy(preparingCover = true, coverUnreadable = false)
        viewModelScope.launch {
            val jpeg = prepareCover(address)
            mutableState.update { state ->
                if (state !is SongTagEditState.Editing) return@update state
                if (jpeg == null) return@update state.copy(preparingCover = false, coverUnreadable = true)
                coverEdit = CoverEdit.Replace(jpeg)
                state.copy(cover = jpeg, preparingCover = false, changed = true, saveFailure = null)
            }
        }
    }

    /** Takes the cover out of the song (on Save); a cover chosen but not saved yet is simply forgotten. */
    fun removeCover() = mutableState.update { state ->
        if (state !is SongTagEditState.Editing || state.saving) return@update state
        coverEdit = if (originalCover == null) CoverEdit.Keep else CoverEdit.Remove
        state.copy(cover = null, coverUnreadable = false, changed = changed(state.form), saveFailure = null)
    }

    fun save() {
        val editing = mutableState.value as? SongTagEditState.Editing ?: return
        if (editing.saving || !editing.changed) return
        val after = when (val parsed = parseSongTagsForm(editing.form)) {
            is SongTagsParse.Invalid -> {
                mutableState.value = editing.copy(invalid = parsed.fields)
                return
            }
            is SongTagsParse.Valid -> parsed.tags
        }
        mutableState.value = editing.copy(saving = true, invalid = emptySet(), saveFailure = null)
        viewModelScope.launch {
            mutableState.value = when (val saved = updater.save(path, original, after, coverEdit)) {
                SongTagSave.Saved -> SongTagEditState.Saved(path, after)
                is SongTagSave.Failed -> editing.copy(saving = false, saveFailure = saved.reason)
            }
        }
    }
}
