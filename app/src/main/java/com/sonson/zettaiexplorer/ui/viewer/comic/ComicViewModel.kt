package com.sonson.zettaiexplorer.ui.viewer.comic

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.comic.ComicBook
import com.sonson.zettaiexplorer.data.comic.ComicProgressLog
import com.sonson.zettaiexplorer.data.settings.ComicMemory
import com.sonson.zettaiexplorer.domain.ComicLandscape
import com.sonson.zettaiexplorer.domain.ComicScroll
import com.sonson.zettaiexplorer.domain.MaxRenderPixels
import com.sonson.zettaiexplorer.domain.ReadingDirection
import com.sonson.zettaiexplorer.domain.progressAfter
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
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

    /** Width over height of each page, filled as the headers are read, so the vertical strip keeps its place. */
    private val _aspects = MutableStateFlow<Map<Int, Float>>(emptyMap())
    val aspects: StateFlow<Map<Int, Float>> = _aspects.asStateFlow()

    private var aspectsAsked = false

    init {
        viewModelScope.launch {
            _state.value = try {
                val opened = withContext(dispatcher) { ComicBook.open(file) }
                book = opened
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

    fun toggleLandscape() {
        val next = if (landscape.value == ComicLandscape.SameAsPortrait) ComicLandscape.Strip else ComicLandscape.SameAsPortrait
        viewModelScope.launch { memory.setComicLandscape(next) }
    }

    fun toggleScroll() {
        val next = if (scroll.value == ComicScroll.Paged) ComicScroll.Vertical else ComicScroll.Paged
        viewModelScope.launch { memory.setComicScroll(next) }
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

    fun toggleDirection() {
        val next = if (direction.value == ReadingDirection.LeftToRight) ReadingDirection.RightToLeft else ReadingDirection.LeftToRight
        viewModelScope.launch { memory.setComicDirection(next) }
    }

    /** Page [index] decoded, at most [MaxRenderPixels] large, or null when it cannot be read. */
    suspend fun page(index: Int): Bitmap? = withContext(dispatcher) {
        val bytes = book?.page(index) ?: return@withContext null
        try {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(bytes))) { decoder, info, _ ->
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
}
