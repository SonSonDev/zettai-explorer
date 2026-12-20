package com.sonson.zettaiexplorer.ui.viewer.comic

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.util.LruCache
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.comic.ComicBook
import com.sonson.zettaiexplorer.data.comic.ComicPageRemover
import com.sonson.zettaiexplorer.data.comic.ComicProgressLog
import com.sonson.zettaiexplorer.data.comic.PageRemoval
import com.sonson.zettaiexplorer.data.comic.PageRemovalFailure
import com.sonson.zettaiexplorer.data.settings.ComicMemory
import com.sonson.zettaiexplorer.domain.ComicFill
import com.sonson.zettaiexplorer.domain.ComicOverrides
import com.sonson.zettaiexplorer.domain.ComicLandscape
import com.sonson.zettaiexplorer.domain.ComicPages
import com.sonson.zettaiexplorer.domain.ComicTurn
import com.sonson.zettaiexplorer.domain.ComicReading
import com.sonson.zettaiexplorer.domain.ComicScroll
import com.sonson.zettaiexplorer.domain.ComicSide
import com.sonson.zettaiexplorer.domain.MaxRenderPixels
import com.sonson.zettaiexplorer.domain.ReadingDirection
import com.sonson.zettaiexplorer.domain.afterRemoval
import com.sonson.zettaiexplorer.domain.pageToShowAfterRemoval
import com.sonson.zettaiexplorer.domain.progressAfter
import com.sonson.zettaiexplorer.domain.thumbnailSize
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface ComicState {
    data object Loading : ComicState
    data class Ready(val pageCount: Int, val startPage: Int) : ComicState
    data object Empty : ComicState
    data object Failed : ComicState

    /** The file is gone (deleted or moved while a list still showed it). */
    data object Missing : ComicState
}

class ComicViewModel(
    private val file: File,
    private val memory: ComicMemory,
    private val progress: ComicProgressLog,
    private val clock: () -> Long = System::currentTimeMillis,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    /** Takes pages out of the file; null when this comic cannot be changed. */
    private val remover: ComicPageRemover? = null,
    /** The comic lies in the vault: removed pages are gone for good (the Trash lies outside the vault), which the dialogs say. */
    val removalIsFinal: Boolean = false,
) : ViewModel() {
    private val _state = MutableStateFlow<ComicState>(ComicState.Loading)
    val state: StateFlow<ComicState> = _state.asStateFlow()
    private var book: ComicBook? = null

    /** What this comic sets apart from the defaults of the Settings: its reading choices and how its pages alone lie. */
    private val _overrides = MutableStateFlow(ComicOverrides())
    val overrides: StateFlow<ComicOverrides> = _overrides.asStateFlow()

    // Each reading choice is the comic's own when it has one, else the default kept in the Settings.
    val direction: StateFlow<ReadingDirection> = combine(memory.comicDirection, _overrides) { default, own ->
        when (own.reading) {
            ComicReading.RightToLeft -> ReadingDirection.RightToLeft
            ComicReading.LeftToRight -> ReadingDirection.LeftToRight
            else -> default
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ReadingDirection.LeftToRight)

    val scroll: StateFlow<ComicScroll> = combine(memory.comicScroll, _overrides) { default, own ->
        when (own.reading) {
            ComicReading.TopToBottom -> ComicScroll.Vertical
            null -> default
            else -> ComicScroll.Paged
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ComicScroll.Paged)

    val landscape: StateFlow<ComicLandscape> = combine(memory.comicLandscape, _overrides) { default, own -> own.landscape ?: default }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ComicLandscape.SameAsPortrait)

    val pages: StateFlow<ComicPages> = combine(memory.comicPages, _overrides) { default, own -> own.pages ?: default }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ComicPages.Single)

    val turn: StateFlow<ComicTurn> = combine(memory.comicTurn, _overrides) { default, own -> own.turn ?: default }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ComicTurn.Slide)

    fun setTurn(turn: ComicTurn) = keepOverrides(_overrides.value.copy(turn = turn))

    val firstAlone: StateFlow<Boolean> = combine(memory.comicFirstAlone, _overrides) { default, own -> own.firstAlone ?: default }
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    /** The pages of this comic that stand alone in the double layout (the reader's own correction of the pairing). */
    private val _lone = MutableStateFlow<Set<Int>>(emptySet())
    val lone: StateFlow<Set<Int>> = _lone.asStateFlow()

    fun setPages(pages: ComicPages) = keepOverrides(_overrides.value.copy(pages = pages))

    fun setFirstAlone(alone: Boolean) = keepOverrides(_overrides.value.copy(firstAlone = alone))

    /** Page [page] stands alone (or pairs again) from now on, and the choice is kept for this comic. */
    fun setLone(page: Int, alone: Boolean) {
        val next = if (alone) _lone.value + page else _lone.value - page
        _lone.value = next
        viewModelScope.launch { memory.setComicLonePages(file.path, next) }
    }

    /** This comic's reading choices go back to the defaults of the Settings. */
    fun useDefaultReading() = keepOverrides(_overrides.value.withDefaultReading())

    fun setSide(side: ComicSide) = keepOverrides(_overrides.value.copy(side = side))

    /** [page], when alone, lies on [side] (Natural follows the comic's side). */
    fun setPageSide(page: Int, side: ComicSide) = keepOverrides(_overrides.value.withPageSide(page, side))

    /** The colour of this comic's plain pages; null follows the default colour of the Settings. */
    fun setFill(fill: ComicFill?) = keepOverrides(_overrides.value.copy(fill = fill))

    /** The default colour of the plain page beside a page alone, set in the Settings. */
    val fillDefault: StateFlow<ComicFill> = memory.comicFill.stateIn(viewModelScope, SharingStarted.Eagerly, ComicFill.White)

    private fun keepOverrides(next: ComicOverrides) {
        _overrides.value = next
        viewModelScope.launch { memory.setComicOverrides(file.path, next) }
    }

    /** Width over height of each page, filled as the headers are read, so the vertical strip keeps its place. */
    private val _aspects = MutableStateFlow<Map<Int, Float>>(emptyMap())
    val aspects: StateFlow<Map<Int, Float>> = _aspects.asStateFlow()

    private var aspectsAsked = false

    init {
        viewModelScope.launch {
            _lone.value = memory.comicLonePages(file.path)
            _overrides.value = memory.comicOverrides(file.path)
            open(start = null)
        }
    }

    /** Opens the archive and shows it on [start], or where it was left. */
    private suspend fun open(start: Int?) {
        _state.value = try {
            val opened = withContext(dispatcher) { ComicBook.open(file) }
            book = opened
            if (opened.pageCount == 0) {
                ComicState.Empty
            } else {
                val page = start ?: progress.get(file.path)?.resumePage ?: 0
                ComicState.Ready(opened.pageCount, page.coerceIn(0, opened.pageCount - 1))
            }
        } catch (_: IOException) {
            if (withContext(dispatcher) { file.exists() }) ComicState.Failed else ComicState.Missing
        }
    }

    /** The page the reader last settled on, to come back to it after the file is rewritten. */
    private var currentPage = 0

    private val _removalFailure = MutableStateFlow<PageRemovalFailure?>(null)

    /** Why the last removal of pages did not happen (the comic is then as it was); null once the message is dismissed. */
    val removalFailure: StateFlow<PageRemovalFailure?> = _removalFailure.asStateFlow()

    fun dismissRemovalFailure() {
        _removalFailure.value = null
    }

    private var removing = false

    /**
     * Takes the pages [pages] out of the comic: the file is rewritten without them (the old one goes to the trash) and opened again on
     * the page that now lies where the reader was. What the comic keeps per page follows its page. A failure leaves the comic as it was.
     */
    fun removePages(pages: Set<Int>) {
        val rewrite = remover ?: return
        val count = (state.value as? ComicState.Ready)?.pageCount ?: return
        val chosen = pages.filter { it in 0 until count }.toSet()
        if (removing || chosen.isEmpty() || chosen.size >= count) return
        removing = true
        viewModelScope.launch {
            val before = currentPage
            // The file is replaced under the reader: nothing may hold it meanwhile.
            _state.value = ComicState.Loading
            book?.close()
            book = null
            val result = rewrite.remove(file.path, chosen, keepOldInTrash = !removalIsFinal)
            when (result) {
                is PageRemoval.Removed -> {
                    _lone.value = _lone.value.afterRemoval(chosen)
                    memory.setComicLonePages(file.path, _lone.value)
                    keepOverrides(_overrides.value.afterRemoval(chosen))
                    forgetPages()
                    open(start = pageToShowAfterRemoval(before, chosen, result.pageCount))
                }
                is PageRemoval.Failed -> {
                    _removalFailure.value = result.reason
                    open(start = before)
                }
            }
            removing = false
        }
    }

    private fun forgetPages() {
        _aspects.value = emptyMap()
        aspectsAsked = false
        decoded.clear()
        thumbnails.evictAll()
    }

    /** The reader settled on page [index]: remembered for the next opening. */
    fun onPage(index: Int) {
        currentPage = index
        val count = (state.value as? ComicState.Ready)?.pageCount ?: return
        viewModelScope.launch {
            val before = progress.get(file.path)
            val after = progressAfter(before, index, count, clock())
            if (after != before) progress.put(file.path, after)
        }
    }

    fun setLandscape(choice: ComicLandscape) = keepOverrides(_overrides.value.copy(landscape = choice))

    /** The reading direction of this comic: top to bottom is the vertical scroll, a sideways one the paged scroll with that direction. */
    fun chooseReading(reading: ComicReading) = keepOverrides(_overrides.value.copy(reading = reading))

    /**
     * Reads every page's size once, the first time a layout needs them. A few readers, each on its own handle of the archive (one
     * handle reads one entry at a time), take the pages in turn, so a long comic is known in a fraction of the time.
     */
    fun loadAspects() {
        val count = (state.value as? ComicState.Ready)?.pageCount ?: return
        if (aspectsAsked) return
        aspectsAsked = true
        viewModelScope.launch {
            val readers = minOf(AspectReaders, count)
            val extra = withContext(dispatcher) { List(readers - 1) { runCatching { ComicBook.open(file) }.getOrNull() } }
            val books = listOf(book) + extra
            try {
                coroutineScope {
                    books.forEachIndexed { reader, handle ->
                        launch(dispatcher) {
                            for (index in reader until count step books.size) {
                                val aspect = handle?.readPage(index, ::aspectOf) ?: continue
                                _aspects.update { it + (index to aspect) }
                            }
                        }
                    }
                }
            } finally {
                extra.forEach { it?.close() }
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

    private val thumbnails = object : LruCache<Int, Bitmap>(ThumbnailCacheBytes) {
        override fun sizeOf(key: Int, value: Bitmap) = value.byteCount
    }

    /** A small picture of page [index] for the page grid, or null when it cannot be read. Kept for a while: scrolling back is free. */
    suspend fun thumbnail(index: Int): Bitmap? {
        thumbnails.get(index)?.let { return it }
        val made = withContext(dispatcher) { decodeThumbnail(index) } ?: return null
        thumbnails.put(index, made)
        return made
    }

    private fun decodeThumbnail(index: Int): Bitmap? {
        val bytes = book?.page(index) ?: return null
        return try {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(bytes))) { decoder, info, _ ->
                val (width, height) = thumbnailSize(info.size.width, info.size.height, ThumbnailSide)
                if (width > 0 && height > 0) decoder.setTargetSize(width, height)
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

        /** Handles of the archive that read page shapes at the same time. */
        const val AspectReaders = 4

        /** The longest side of a thumbnail, and how much memory the ones kept may take. */
        const val ThumbnailSide = 400
        const val ThumbnailCacheBytes = 24 * 1024 * 1024
    }
}
