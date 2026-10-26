package com.sonson.zettaiexplorer.data.audio

import android.content.Context
import android.provider.MediaStore
import com.sonson.zettaiexplorer.domain.IndexedAudio
import com.sonson.zettaiexplorer.domain.indexedAudioOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/** The system list of songs on every mounted volume. It can lag behind the disk (a fresh copy, a card just inserted). */
interface AudioIndex {
    suspend fun all(): List<IndexedAudio>
}

/**
 * [AudioIndex] read from `MediaStore.Audio`: one query for the whole library. Ringtones, notification sounds and alarms are left out
 * (they are not music and would fill the lists); recordings, podcasts and audiobooks stay.
 */
class MediaStoreAudioIndex(private val context: Context, private val dispatcher: CoroutineDispatcher) : AudioIndex {
    override suspend fun all(): List<IndexedAudio> = withContext(dispatcher) {
        val columns = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ARTIST,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATE_ADDED,
        )
        val selection = "${MediaStore.Audio.Media.IS_RINGTONE} = 0 AND ${MediaStore.Audio.Media.IS_NOTIFICATION} = 0 AND " +
            "${MediaStore.Audio.Media.IS_ALARM} = 0"
        val result = ArrayList<IndexedAudio>()
        context.contentResolver.query(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL), columns, selection, null, null)?.use { cursor ->
            val rowId = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val data = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
            val name = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val title = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artist = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val album = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumArtist = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ARTIST)
            val duration = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val track = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
            val size = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val added = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            while (cursor.moveToNext()) {
                val path = cursor.getString(data) ?: continue
                result += indexedAudioOf(
                    path = path,
                    displayName = cursor.getString(name),
                    title = cursor.getString(title),
                    artist = cursor.getString(artist),
                    album = cursor.getString(album),
                    albumArtist = cursor.getString(albumArtist),
                    durationMs = cursor.getLong(duration),
                    track = cursor.getInt(track),
                    sizeBytes = cursor.getLong(size),
                    addedSeconds = cursor.getLong(added),
                    id = cursor.getLong(rowId),
                )
            }
        }
        result
    }
}
