package com.sonson.zettaiexplorer.ui.viewer.comic

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.comic.ComicBook
import com.sonson.zettaiexplorer.data.comic.ComicProgressLog
import com.sonson.zettaiexplorer.data.settings.ComicMemory
import com.sonson.zettaiexplorer.domain.ComicFill
import com.sonson.zettaiexplorer.domain.ComicFilling
import com.sonson.zettaiexplorer.domain.ComicLandscape
import com.sonson.zettaiexplorer.domain.ComicLayout
import com.sonson.zettaiexplorer.domain.ComicPages
import com.sonson.zettaiexplorer.domain.ComicTurn
import com.sonson.zettaiexplorer.domain.ComicReading
import com.sonson.zettaiexplorer.domain.ComicScroll
import com.sonson.zettaiexplorer.domain.ComicSide
import com.sonson.zettaiexplorer.domain.MaxRenderPixels
import com.sonson.zettaiexplorer.domain.ReadingDirection
import com.sonson.zettaiexplorer.domain.progressAfter
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface ComicState {
    data object Loading : ComicState
    data class Ready(val pageCount: Int, val startPage: Int) : ComicState
    data object Empty : ComicState
    data object Failed : ComicState
}

class ComicViewModel(
    private val file: File,
    private val memory: ComicMemory,
    private val progress: ComicProgressLog,
    private val clock: () -> Long = System::currentTimeMillis,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val _state = MutableStateFlow<ComicState>(ComicState.Loading)
    val state: StateFlow<ComicState> = _state.asStateFlow()
    private var book: ComicBook? = null

    val direction: StateFlow<ReadingDirection> =
        memory.comicDirection.stateIn(viewModelScope, SharingStarted.Eagerly, ReadingDirection.LeftToRight)

    val scroll: StateFlow<ComicScroll> = memory.comicScroll.stateIn(viewModelScope, SharingStarted.Eagerly, ComicScroll.Paged)

    val landscape: StateFlow<ComicLandscape> =
        memory.comicLandscape.stateIn(viewModelScope, SharingStarted.Eagerly, ComicLandscape.SameAsPortrait)

    val pages: StateFlow<ComicPages> = memory.comicPages.stateIn(viewModelScope, SharingStarted.Eagerly, ComicPages.Single)

    val turn: StateFlow<ComicTurn> = memory.comicTurn.stateIn(viewModelScope, SharingStarted.Eagerly, ComicTurn.Slide)

    fun setTurn(turn: ComicTurn) {
        viewModelScope.launch { memory.setComicTurn(turn) }
    }

    val firstAlone: StateFlow<Boolean> = memory.comicFirstAlone.stateIn(viewModelScope, SharingStarted.Eagerly, true)

    /** The pages of this comic that stand alone in the double layout (the reader's own correction of the pairing). */
    private val _lone = MutableStateFlow<Set<Int>>(emptySet())
    val lone: StateFlow<Set<Int>> = _lone.asStateFlow()

    fun setPages(pages: ComicPages) {
        viewModelScope.launch { memory.setComicPages(pages) }
    }

    fun setFirstAlone(alone: Boolean) {
        viewModelScope.launch { memory.setComicFirstAlone(alone) }
    }

    /** Page [page] stands alone (or pairs again) from now on, and the choice is kept for this comic. */
    fun setLone(page: Int, alone: Boolean) {
        val next = if (alone) _lone.value + page else _lone.value - page
        _lone.value = next
        viewModelScope.launch { memory.setComicLonePages(file.path, next) }
    }

    /** The colour of the plain page beside a page alone, for every comic that does not choose its own. */
    val fillDefault: StateFlow<ComicFill> = memory.comicFill.stateIn(viewModelScope, SharingStarted.Eagerly, ComicFill.White)

    fun setFillDefault(fill: ComicFill) {
        viewModelScope.launch { memory.setComicFill(fill) }
    }

    /** This comic's own side and colour for its pages alone. */
    private val _filling = MutableStateFlow(ComicFilling())
    val filling: StateFlow<ComicFilling> = _filling.asStateFlow()

    fun setSide(side: ComicSide) = keepFilling(_filling.value.copy(side = side))

    /** [page], when alone, lies on [side] (Natural follows the comic's side). */
    fun setPageSide(page: Int, side: ComicSide) = keepFilling(_filling.value.withPageSide(page, side))

    /** The colour of this comic's plain pages; null goes back to the default. */
    fun setFill(fill: ComicFill?) = keepFilling(_filling.value.copy(fill = fill))

    private fun keepFilling(next: ComicFilling) {
        _filling.value = next
        viewModelScope.launch { memory.setComicFilling(file.path, next) }
    }

    /** Width over height of each page, filled as the headers are read, so the vertical strip keeps its place. */
    private val _aspects = MutableStateFlow<Map<Int, Float>>(emptyMap())
    val aspects: StateFlow<Map<Int, Float>> = _aspects.asStateFlow()

    private var aspectsAsked = false

    init {
        viewModelScope.launch {
            _state.value = try {
                val opened = withContext(dispatcher) { ComicBook.open(file) }
                book = opened
                _lone.value = memory.comicLonePages(file.path)
                _filling.value = memory.comicFilling(file.path)
                if (opened.pageCount == 0) {
                    ComicState.Empty
                } else {
                    val start = progress.get(file.path)?.resumePage?.coerceIn(0, opened.pageCount - 1) ?: 0
                    ComicState.Ready(opened.pageCount, start)
                }
            } catch (_: IOException) {
                ComicState.Failed
            }
        }
    }

    /** The reader settled on page [index]: remembered for the next opening. */
    fun onPage(index: Int) {
        val count = (state.value as? ComicState.Ready)?.pageCount ?: return
        viewModelScope.launch {
            val before = progress.get(file.path)
            val after = progressAfter(before, index, count, clock())
            if (after != before) progress.put(file.path, after)
        }
    }

    fun setLandscape(choice: ComicLandscape) {
        viewModelScope.launch { memory.setComicLandscape(choice) }
    }

    /**
     * Top to bottom is the vertical scroll; a sideways direction is the other scroll, with that direction. On a screen showing
     * the horizontal strip the portrait choice stays as it is: only the direction applies there.
     */
    fun chooseReading(reading: ComicReading, layout: ComicLayout) {
        viewModelScope.launch {
            when (reading) {
                ComicReading.TopToBottom -> memory.setComicScroll(ComicScroll.Vertical)
                ComicReading.LeftToRight, ComicReading.RightToLeft -> {
                    memory.setComicDirection(
                        if (reading == ComicReading.RightToLeft) ReadingDirection.RightToLeft else ReadingDirection.LeftToRight,
                    )
                    if (layout != ComicLayout.Sideways) memory.setComicScroll(ComicScroll.Paged)
                }
            }
        }
    }

    /** Reads every page's size once, the first time the strip is shown. */
    fun loadAspects() {
        val count = (state.value as? ComicState.Ready)?.pageCount ?: return
        if (aspectsAsked) return
        aspectsAsked = true
        viewModelScope.launch {
            for (index in 0 until count) {
                val aspect = withContext(dispatcher) { book?.readPage(index, ::aspectOf) } ?: continue
                _aspects.update { it + (index to aspect) }
            }
        }
    }

    private fun aspectOf(input: InputStream): Float? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeStream(input, null, options)
        return if (options.outWidth > 0 && options.outHeight > 0) options.outWidth.toFloat() / options.outHeight else null
    }

    /** The pages decoded last, newest last: a page seen by two parts of the screen (the halves of a spread) is decoded once. */
    private val decoded = LinkedHashMap<Int, Deferred<Bitmap?>>()

    /** Page [index] decoded, at most [MaxRenderPixels] large, or null when it cannot be read. */
    suspend fun page(index: Int): Bitmap? {
        val shared = decoded.remove(index) ?: viewModelScope.async(dispatcher) { decode(index) }
        decoded[index] = shared
        while (decoded.size > KeptPages) decoded.remove(decoded.keys.first())
        return shared.await()
    }

    private fun decode(index: Int): Bitmap? {
        val bytes = book?.page(index) ?: return null
        return try {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(bytes))) { decoder, info, _ ->
                // The shape of a page is known as soon as it is read, without waiting for the headers of all the others.
                if (info.size.width > 0 && info.size.height > 0) {
                    val aspect = info.size.width.toFloat() / info.size.height
                    _aspects.update { if (index in it) it else it + (index to aspect) }
                }
                val pixels = info.size.width.toLong() * info.size.height
                if (pixels > MaxRenderPixels) {
                    val factor = sqrt(MaxRenderPixels.toDouble() / pixels)
                    decoder.setTargetSize(
                        (info.size.width * factor).toInt().coerceAtLeast(1),
                        (info.size.height * factor).toInt().coerceAtLeast(1),
                    )
                }
            }
        } catch (_: IOException) {
            null
        }
    }

    /** The reader is left for good: the ViewModel outlives the screen, the open zip must not. */
    fun close() {
        book?.close()
    }

    override fun onCleared() = close()

    private companion object {
        /** A pair, and the half of the next screen that a turn lands with. */
        const val KeptPages = 4
    }
}
