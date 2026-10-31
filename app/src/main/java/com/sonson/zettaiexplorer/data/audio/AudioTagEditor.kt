package com.sonson.zettaiexplorer.data.audio

import com.sonson.zettaiexplorer.domain.CoverEdit
import com.sonson.zettaiexplorer.domain.SongTagField
import com.sonson.zettaiexplorer.domain.SongTags
import com.sonson.zettaiexplorer.domain.changedSongFields
import com.sonson.zettaiexplorer.domain.leadingNumber
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.io.files.Path
import org.jaudiotagger.kt.AudioFormat
import org.jaudiotagger.kt.AudioTagger
import org.jaudiotagger.kt.tag.FieldKey
import org.jaudiotagger.kt.tag.Artwork
import org.jaudiotagger.kt.tag.Tag
import org.jaudiotagger.kt.tag.id3.Id3v1Tag
import org.jaudiotagger.kt.tag.id3.Id3v2Tag
import org.jaudiotagger.kt.tag.id3.Id3v2Version
import java.io.File

/** Why the tags of a file could not be read or written. */
enum class SongTagFailure {
    /** The format is not one the editor writes (or the file has no known audio extension). */
    Unsupported,
    /** The file is damaged or the library could not parse it. */
    Unreadable,
    CouldNotWrite,
    /** The file was written but reading it back did not give what was asked: the result is thrown away. */
    NotVerified,
    Missing,
    /** The old file could not go to the trash, so it was not replaced. */
    CouldNotTrash,
}

sealed interface SongTagRead {
    /** [cover] is the picture embedded in the file (as stored: usually JPEG or PNG), null when it has none. */
    class Read(val tags: SongTags, val cover: ByteArray? = null) : SongTagRead
    data class Failed(val reason: SongTagFailure) : SongTagRead
}

/** [Failed] carries the reason; [Done] means the file now holds the new tags. */
sealed interface SongTagWrite {
    data object Done : SongTagWrite
    data class Failed(val reason: SongTagFailure) : SongTagWrite
}

/**
 * Reads and writes the metadata of one audio file. The only thing that knows the tagging library, so replacing the library means
 * writing another implementation of this interface (see DECISIONS.md, 2026-10-31). [write] changes the file it is given in place:
 * callers give it a copy ([SongTagUpdater] does).
 */
interface AudioTagEditor {
    suspend fun read(file: File): SongTagRead

    /**
     * Sets the fields of [after] that differ from [before], does [cover] to the embedded picture, and leaves everything else of the
     * file's metadata (the picture too, when [cover] is [CoverEdit.Keep], and other fields) as it was.
     */
    suspend fun write(file: File, before: SongTags, after: SongTags, cover: CoverEdit = CoverEdit.Keep): SongTagWrite
}

/** [AudioTagEditor] over jaudiotagger-kt. */
class JaudiotaggerTagEditor(private val io: CoroutineDispatcher) : AudioTagEditor {
    override suspend fun read(file: File): SongTagRead = withContext(io) {
        if (writableFormat(file) == null) return@withContext SongTagRead.Failed(SongTagFailure.Unsupported)
        try {
            val tag = AudioTagger.read(Path(file.path)).tag
            SongTagRead.Read(tagsOf(tag), tag.artworks.firstOrNull { it.pictureType == FrontCover }?.data ?: tag.artworks.firstOrNull()?.data)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // The library raises its own exception types for a damaged file; any of them means "cannot read this".
            SongTagRead.Failed(SongTagFailure.Unreadable)
        }
    }

    override suspend fun write(file: File, before: SongTags, after: SongTags, cover: CoverEdit): SongTagWrite = withContext(io) {
        if (writableFormat(file) == null) return@withContext SongTagWrite.Failed(SongTagFailure.Unsupported)
        try {
            val path = Path(file.path)
            val tag = AudioTagger.read(path).tag.let { if (it is Id3v1Tag) id3v2From(it) else it }
            for (field in changedSongFields(before, after)) apply(tag, field, after)
            when (cover) {
                CoverEdit.Keep -> Unit
                CoverEdit.Remove -> tag.clearArtworks()
                // The one front cover replaces whatever pictures the file had.
                is CoverEdit.Replace -> tag.setArtwork(Artwork(data = cover.jpeg, mimeType = "image/jpeg", description = "", pictureType = FrontCover))
            }
            AudioTagger.write(path, tag)
            SongTagWrite.Done
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            SongTagWrite.Failed(SongTagFailure.CouldNotWrite)
        }
    }

    /**
     * An MP3 with no ID3v2 tag reads as its old ID3v1 one, which holds 30 Latin-1 characters per field and no album artist: writing that
     * would cut and garble titles. The fields it has are carried into a new ID3v2 tag, which is what gets written (the reader prefers it).
     */
    private fun id3v2From(old: Id3v1Tag): Id3v2Tag = Id3v2Tag(Id3v2Version.V24).also { tag ->
        for (key in listOf(FieldKey.TITLE, FieldKey.ARTIST, FieldKey.ALBUM, FieldKey.GENRE, FieldKey.YEAR, FieldKey.TRACK)) {
            old.first(key)?.takeIf { it.isNotBlank() }?.let { tag.set(key, it) }
        }
    }

    private fun writableFormat(file: File): AudioFormat? =
        AudioFormat.fromExtension(file.extension)?.takeIf { it != AudioFormat.DFF && it != AudioFormat.REALAUDIO }

    private fun tagsOf(tag: Tag) = SongTags(
        title = tag.first(FieldKey.TITLE).orEmpty().trim(),
        artist = tag.first(FieldKey.ARTIST).orEmpty().trim(),
        album = tag.first(FieldKey.ALBUM).orEmpty().trim(),
        albumArtist = tag.first(FieldKey.ALBUM_ARTIST).orEmpty().trim(),
        track = leadingNumber(tag.first(FieldKey.TRACK)),
        year = leadingNumber(tag.first(FieldKey.YEAR)),
        genre = tag.first(FieldKey.GENRE).orEmpty().trim(),
    )

    private fun apply(tag: Tag, field: SongTagField, to: SongTags) {
        when (field) {
            SongTagField.Title -> put(tag, FieldKey.TITLE, to.title)
            SongTagField.Artist -> put(tag, FieldKey.ARTIST, to.artist)
            SongTagField.Album -> put(tag, FieldKey.ALBUM, to.album)
            SongTagField.AlbumArtist -> put(tag, FieldKey.ALBUM_ARTIST, to.albumArtist)
            SongTagField.Track -> put(tag, FieldKey.TRACK, to.track?.toString().orEmpty())
            SongTagField.Year -> put(tag, FieldKey.YEAR, to.year?.toString().orEmpty())
            SongTagField.Genre -> put(tag, FieldKey.GENRE, to.genre)
        }
    }

    private fun put(tag: Tag, key: FieldKey, value: String) {
        if (value.isEmpty()) tag.remove(key) else tag.set(key, value)
    }

    private companion object {
        /** The ID3 picture type for the front cover, which the other formats use too. */
        const val FrontCover = 3
    }
}
