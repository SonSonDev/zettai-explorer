package com.sonson.zettaiexplorer.data.comic

import com.sonson.zettaiexplorer.domain.comicInfoTags
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/** The tags a comic's own file proposes; none when it says nothing or cannot be read. */
suspend fun readComicTags(path: String, dispatcher: CoroutineDispatcher): List<String> = withContext(dispatcher) {
    try {
        val book = ComicBook.open(File(path))
        try {
            book.info()?.let(::comicInfoTags).orEmpty()
        } finally {
            book.close()
        }
    } catch (_: IOException) {
        emptyList()
    }
}
