package com.sonson.zettaiexplorer.data.audio

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import android.util.Size
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.key.Keyer
import coil3.request.Options
import java.io.IOException

/**
 * The picture of an album, asked for by the media index ids of some of its songs: the first song that has a picture gives it (a song
 * may carry none while the others do). Only the first few ids are tried, so a long album with no picture costs little.
 */
data class AudioArt(val songIds: List<Long>) {
    constructor(ids: Collection<Long>, limit: Int) : this(ids.filter { it > 0 }.take(limit))
}

/** The cache key of an [AudioArt]: the ids it asks for. */
class AudioArtKeyer : Keyer<AudioArt> {
    override fun key(data: AudioArt, options: Options): String = "audioart:" + data.songIds.joinToString(",")
}

/**
 * Loads an [AudioArt] with `ContentResolver.loadThumbnail`: the picture embedded in the file or, failing that, the cover file the system
 * finds in its folder. A song with no picture throws, which moves on to the next id; with none left the load fails and the screen keeps
 * its placeholder.
 */
class AudioArtFetcher(private val context: Context, private val data: AudioArt) : Fetcher {
    override suspend fun fetch(): FetchResult? {
        for (id in data.songIds) {
            val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
            val bitmap = try {
                context.contentResolver.loadThumbnail(uri, Size(ThumbnailPixels, ThumbnailPixels), null)
            } catch (_: IOException) {
                continue // no picture for this song: try the next one
            } catch (_: SecurityException) {
                continue
            }
            return ImageFetchResult(bitmap.asImage(), isSampled = true, dataSource = DataSource.DISK)
        }
        throw IOException("No picture for ${data.songIds}")
    }

    class Factory(private val context: Context) : Fetcher.Factory<AudioArt> {
        override fun create(data: AudioArt, options: Options, imageLoader: ImageLoader): Fetcher = AudioArtFetcher(context, data)
    }

    private companion object {
        /** Big enough for a list row on a dense screen and a small card; one size so one bitmap is cached per album. */
        const val ThumbnailPixels = 256
    }
}
