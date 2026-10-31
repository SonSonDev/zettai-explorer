package com.sonson.zettaiexplorer.ui.audio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.audio.SongTagFailure
import com.sonson.zettaiexplorer.data.audio.SongTagRead
import com.sonson.zettaiexplorer.data.audio.SongTagSave
import com.sonson.zettaiexplorer.data.audio.SongTagUpdater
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
     * exactly as it was). [changed] says whether the form differs from what the file holds, which is what enables Save.
     */
    data class Editing(
        val fileName: String,
        val form: SongTagsForm,
        val changed: Boolean = false,
        val invalid: Set<SongTagField> = emptySet(),
        val saving: Boolean = false,
        val saveFailure: SongTagFailure? = null,
    ) : SongTagEditState

    /** The file holds [tags] now; the screen closes and tells the others. */
    data class Saved(val path: String, val tags: SongTags) : SongTagEditState
}

/** Edits the metadata of one song: loads the tags of the file, validates the form and saves through [SongTagUpdater]. */
class SongTagEditViewModel(private val path: String, private val updater: SongTagUpdater) : ViewModel() {
    private val mutableState = MutableStateFlow<SongTagEditState>(SongTagEditState.Loading)
    val state: StateFlow<SongTagEditState> = mutableState.asStateFlow()

    /** What the file held when it was read: the baseline for "changed" and for the fields the writer touches. */
    private var original = SongTags()

    init {
        viewModelScope.launch {
            mutableState.value = when (val read = updater.load(path)) {
                is SongTagRead.Failed -> SongTagEditState.Unavailable(read.reason)
                is SongTagRead.Read -> {
                    original = read.tags
                    SongTagEditState.Editing(File(path).name, read.tags.toForm())
                }
            }
        }
    }

    fun edit(form: SongTagsForm) = mutableState.update { state ->
        if (state !is SongTagEditState.Editing || state.saving) state
        else state.copy(form = form, changed = form != original.toForm(), invalid = emptySet(), saveFailure = null)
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
            mutableState.value = when (val saved = updater.save(path, original, after)) {
                SongTagSave.Saved -> SongTagEditState.Saved(path, after)
                is SongTagSave.Failed -> editing.copy(saving = false, saveFailure = saved.reason)
            }
        }
    }
}
