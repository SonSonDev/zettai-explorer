package com.sonson.zettaiexplorer.data.gallery

import android.content.ContentResolver
import android.provider.MediaStore
import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.domain.IndexedMedia
import com.sonson.zettaiexplorer.domain.fileTypeOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/** The system's list of photos, GIFs and videos, on every mounted volume. It can lag behind the disk. */
interface MediaIndex {
    suspend fun all(): List<IndexedMedia>
}

/** [MediaIndex] read from `MediaStore.Files`: one query for images and videos of all external volumes. */
class MediaStoreIndex(private val resolver: ContentResolver, private val dispatcher: CoroutineDispatcher) : MediaIndex {
    override suspend fun all(): List<IndexedMedia> = withContext(dispatcher) {
        val columns = arrayOf(
            MediaStore.MediaColumns.DATA,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_TAKEN,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.Files.FileColumns.MEDIA_TYPE,
        )
        val selection = "${MediaStore.Files.FileColumns.MEDIA_TYPE} IN (?, ?)"
        val args = arrayOf(
            MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),
            MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString(),
        )
        val result = ArrayList<IndexedMedia>()
        resolver.query(MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL), columns, selection, args, null)?.use { cursor ->
            val data = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATA)
            val name = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            val size = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
            val taken = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_TAKEN)
            val modified = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
            val mediaType = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE)
            while (cursor.moveToNext()) {
                val path = cursor.getString(data) ?: continue
                val displayName = cursor.getString(name) ?: path.substringAfterLast('/')
                // The extension says GIF; the index only says image or video, which is the fallback for an unusual extension.
                val byName = fileTypeOf(displayName, isDirectory = false)
                val type = when {
                    byName == FileType.Image || byName == FileType.Gif || byName == FileType.Video -> byName
                    cursor.getInt(mediaType) == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO -> FileType.Video
                    else -> FileType.Image
                }
                // Date taken is in milliseconds, date modified in seconds, and either can be missing (0 or null).
                val takenMillis = cursor.getLong(taken).takeIf { it > 0 } ?: (cursor.getLong(modified) * 1000)
                result += IndexedMedia(path, displayName, type, cursor.getLong(size), takenMillis)
            }
        }
        result
    }
}
