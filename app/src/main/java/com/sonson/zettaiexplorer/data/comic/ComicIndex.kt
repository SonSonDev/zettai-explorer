package com.sonson.zettaiexplorer.data.comic

import android.content.Context
import android.provider.MediaStore
import com.sonson.zettaiexplorer.domain.IndexedComic
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/** The comic archives of every mounted volume. It can lag behind the disk. */
interface ComicIndex {
    suspend fun all(): List<IndexedComic>
}

/** [ComicIndex] read from `MediaStore.Files`: the files whose name ends in ".cbz" (the match ignores the case). */
class MediaStoreComicIndex(private val context: Context, private val dispatcher: CoroutineDispatcher) : ComicIndex {
    override suspend fun all(): List<IndexedComic> = withContext(dispatcher) {
        val result = ArrayList<IndexedComic>()
        val uri = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val columns = arrayOf(MediaStore.Files.FileColumns.DATA, MediaStore.Files.FileColumns.SIZE, MediaStore.Files.FileColumns.DATE_MODIFIED)
        context.contentResolver.query(uri, columns, "${MediaStore.Files.FileColumns.DATA} LIKE ?", arrayOf("%.cbz"), null)?.use { cursor ->
            val data = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATA)
            val size = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
            val modified = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED)
            while (cursor.moveToNext()) {
                val path = cursor.getString(data) ?: continue
                result += IndexedComic(path, cursor.getLong(size), cursor.getLong(modified) * 1000)
            }
        }
        result
    }
}
