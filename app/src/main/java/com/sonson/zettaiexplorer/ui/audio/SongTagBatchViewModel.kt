package com.sonson.zettaiexplorer.ui.audio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.audio.BatchFailure
import com.sonson.zettaiexplorer.data.audio.BatchLoad
import com.sonson.zettaiexplorer.data.audio.SongTagBatch
import com.sonson.zettaiexplorer.domain.BatchField
import com.sonson.zettaiexplorer.domain.BatchForm
import com.sonson.zettaiexplorer.domain.BatchParse
import com.sonson.zettaiexplorer.domain.BatchStart
import com.sonson.zettaiexplorer.domain.CoverEdit
import com.sonson.zettaiexplorer.domain.SongTags
import com.sonson.zettaiexplorer.domain.applyPatch
import com.sonson.zettaiexplorer.domain.batchStart
import com.sonson.zettaiexplorer.domain.parseBatchForm
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

sealed interface SongTagBatchState {
    /** Reading the songs' tags, to know what they share. */
    data class Loading(val done: Int, val total: Int) : SongTagBatchState

    /** None of the songs could be read (or the list of songs is gone): nothing to edit. */
    data object NoSongs : SongTagBatchState

    /**
     * [count] songs will be edited; [unreadable] others were left out. [start] is what the form began with (shared values filled, others
     * [BatchStart.mixed]). [cover] is the picture to show: the one every song shares, the chosen one, or none; [coverMixed] says the songs
     * hold different pictures (or some none) and nothing was chosen yet.
     */
    class Editing(
        val count: Int,
        val unreadable: Int,
        val start: BatchStart,
        val form: BatchForm,
        val cover: ByteArray?,
        val coverMixed: Boolean,
        val coverUnreadable: Boolean = false,
        val preparingCover: Boolean = false,
        val changed: Boolean = false,
        val invalid: Set<BatchField> = emptySet(),
    ) : SongTagBatchState {
        fun copy(
            form: BatchForm = this.form,
            cover: ByteArray? = this.cover,
            coverMixed: Boolean = this.coverMixed,
            coverUnreadable: Boolean = this.coverUnreadable,
            preparingCover: Boolean = this.preparingCover,
            changed: Boolean = this.changed,
            invalid: Set<BatchField> = this.invalid,
        ) = Editing(count, unreadable, start, form, cover, coverMixed, coverUnreadable, preparingCover, changed, invalid)
    }

    /** Writing song after song; [stopping] once Stop was pressed (the song in hand is finished first). */
    data class Running(val done: Int, val total: Int, val current: String, val stopping: Boolean = false) : SongTagBatchState

    /**
     * The batch is over. [saved] hold the new tags (by path, as written); [failures] are the songs left as they were, those that could not
     * be read included; [stopped] and [notReached] say it was cut short.
     */
    class Done(val saved: Map<String, SongTags>, val failures: List<BatchFailure>, val stopped: Boolean, val notReached: Int) : SongTagBatchState
}

/**
 * Edits the same fields (album, album artist, year, genre) and the cover of several songs. Reads them first to show what they share, then
 * writes them one at a time through [SongTagBatch]; a song that fails is left as it was and does not stop the rest.
 */
class SongTagBatchViewModel(
    private val paths: List<String>,
    private val batch: SongTagBatch,
    private val prepareCover: suspend (address: String) -> ByteArray?,
) : ViewModel() {
    private val mutableState = MutableStateFlow<SongTagBatchState>(SongTagBatchState.Loading(0, paths.size))
    val state: StateFlow<SongTagBatchState> = mutableState.asStateFlow()

    private var loaded: BatchLoad? = null
    private var coverEdit: CoverEdit = CoverEdit.Keep

    @Volatile
    private var stopRequested = false

    init {
        viewModelScope.launch {
            val load = batch.load(paths) { done, total -> mutableState.value = SongTagBatchState.Loading(done, total) }
            loaded = load
            mutableState.value = if (load.songs.isEmpty()) {
                SongTagBatchState.NoSongs
            } else {
                val start = batchStart(load.songs.values.toList())
                SongTagBatchState.Editing(load.songs.size, load.unreadable.size, start, start.form, load.cover, load.coverMixed)
            }
        }
    }

    fun edit(form: BatchForm) = mutableState.update { state ->
        if (state !is SongTagBatchState.Editing) state else state.copy(form = form, changed = changed(state, form), invalid = emptySet())
    }

    private fun changed(state: SongTagBatchState.Editing, form: BatchForm) = form != state.start.form || coverEdit != CoverEdit.Keep

    /** Uses the picture at [address] as the cover of every song; it is only written when the batch is applied. */
    fun pickCover(address: String) {
        val editing = mutableState.value as? SongTagBatchState.Editing ?: return
        if (editing.preparingCover) return
        mutableState.value = editing.copy(preparingCover = true, coverUnreadable = false)
        viewModelScope.launch {
            val jpeg = prepareCover(address)
            mutableState.update { state ->
                if (state !is SongTagBatchState.Editing) return@update state
                if (jpeg == null) return@update state.copy(preparingCover = false, coverUnreadable = true)
                coverEdit = CoverEdit.Replace(jpeg)
                state.copy(cover = jpeg, coverMixed = false, preparingCover = false, changed = true)
            }
        }
    }

    /** Takes the cover out of every song (when applied); a picture chosen but not applied yet is simply forgotten. */
    fun removeCover() = mutableState.update { state ->
        if (state !is SongTagBatchState.Editing) return@update state
        val anyCover = loaded?.let { it.cover != null || it.coverMixed } == true
        coverEdit = if (anyCover) CoverEdit.Remove else CoverEdit.Keep
        state.copy(cover = null, coverMixed = false, coverUnreadable = false, changed = changed(state, state.form))
    }

    fun apply() {
        val editing = mutableState.value as? SongTagBatchState.Editing ?: return
        val load = loaded ?: return
        if (!editing.changed || editing.preparingCover) return
        val patch = when (val parsed = parseBatchForm(editing.start, editing.form)) {
            is BatchParse.Invalid -> {
                mutableState.value = editing.copy(invalid = parsed.fields)
                return
            }
            is BatchParse.Valid -> parsed.patch
        }
        stopRequested = false
        mutableState.value = SongTagBatchState.Running(0, load.songs.size, "")
        viewModelScope.launch {
            val report = batch.apply(load.songs, patch, coverEdit, stop = { stopRequested }) { done, total, path ->
                mutableState.update { state ->
                    val stopping = (state as? SongTagBatchState.Running)?.stopping == true
                    SongTagBatchState.Running(done, total, if (path.isEmpty()) "" else File(path).name, stopping)
                }
            }
            val saved = report.saved.associateWith { applyPatch(load.songs.getValue(it), patch) }
            mutableState.value = SongTagBatchState.Done(
                saved = saved,
                failures = load.unreadable + report.failures,
                stopped = report.stopped,
                notReached = load.songs.size - report.saved.size - report.failures.size,
            )
        }
    }

    /** Asks the running batch to stop after the song it is writing. */
    fun stop() {
        stopRequested = true
        mutableState.update { state -> if (state is SongTagBatchState.Running) state.copy(stopping = true) else state }
    }
}
