package com.sonson.zettaiexplorer.ui.viewer.comic

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.comic.ComicBook
import com.sonson.zettaiexplorer.domain.MaxRenderPixels
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface ComicState {
    data object Loading : ComicState
    data class Ready(val pageCount: Int) : ComicState
    data object Empty : ComicState
    data object Failed : ComicState
}

class ComicViewModel(
    private val file: File,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val _state = MutableStateFlow<ComicState>(ComicState.Loading)
    val state: StateFlow<ComicState> = _state.asStateFlow()
    private var book: ComicBook? = null

    init {
        viewModelScope.launch {
            _state.value = try {
                val opened = withContext(dispatcher) { ComicBook.open(file) }
                book = opened
                if (opened.pageCount == 0) ComicState.Empty else ComicState.Ready(opened.pageCount)
            } catch (_: IOException) {
                ComicState.Failed
            }
        }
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

    override fun onCleared() {
        book?.close()
    }
}
