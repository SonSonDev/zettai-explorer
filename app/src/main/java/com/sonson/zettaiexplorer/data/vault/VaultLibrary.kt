package com.sonson.zettaiexplorer.data.vault

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import android.media.MediaMetadataRetriever
import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.domain.FolderSection
import com.sonson.zettaiexplorer.domain.IndexedAudio
import com.sonson.zettaiexplorer.domain.fileTypeOf
import com.sonson.zettaiexplorer.domain.indexedAudioOf
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/**
 * What the libraries see of the vault: the files under the folders chosen for each of them, and only while the vault is open.
 * The media index never sees the vault, so the folders are walked, again each time a background job ends ([changed]).
 */
class VaultLibrary(
    private val session: VaultSession,
    private val chosen: Flow<Map<FolderSection, List<String>>>,
    private val changed: Flow<Int>,
    private val io: CoroutineDispatcher,
    private val readSong: (File) -> IndexedAudio = ::readVaultSong,
) {
    /** Bumped when files of the vault were deleted or changed outside a background job, so the lists read the folders again. */
    private val touched = MutableStateFlow(0)

    fun touch() = touched.update { it + 1 }

    fun files(section: FolderSection): Flow<List<File>> = combine(session.open, chosen, changed, touched) { open, folders, _, _ ->
        if (!open) emptyList() else folders[section].orEmpty().filter(session::holds)
    }.map { folders ->
        folders.flatMap { folder -> File(folder).walkTopDown().onEnter { !it.name.startsWith(".") }.filter { it.isFile && !it.name.startsWith(".") }.toList() }.distinct()
    }.flowOn(io)

    /** Whether the vault is open: the libraries offer "vault only" only then. */
    val isOpen: Flow<Boolean> get() = session.open

    /** Every file of the vault, whichever folders the libraries were given in the settings; none while it is closed. */
    fun everything(): Flow<List<File>> = combine(session.open, changed, touched) { open, _, _ -> open }.map { open ->
        if (!open) emptyList() else session.root.walkTopDown().onEnter { !it.name.startsWith(".") }.filter { it.isFile && !it.name.startsWith(".") }.toList()
    }.flowOn(io)

    fun allSongs(): Flow<List<IndexedAudio>> = everything()
        .map { files -> files.filter { fileTypeOf(it.name, false) == FileType.Audio }.map(readSong) }
        .flowOn(io)

    fun songs(): Flow<List<IndexedAudio>> = files(FolderSection.Music)
        .map { files -> files.filter { fileTypeOf(it.name, false) == FileType.Audio }.map(readSong) }
        .flowOn(io)
}

/** The tags of a song of the vault, read from the file itself. It has no media index row, so no album picture. */
private fun readVaultSong(file: File): IndexedAudio {
    val retriever = MediaMetadataRetriever()
    val tags = HashMap<Int, String>()
    try {
        retriever.setDataSource(file.path)
        listOf(
            MediaMetadataRetriever.METADATA_KEY_TITLE,
            MediaMetadataRetriever.METADATA_KEY_ARTIST,
            MediaMetadataRetriever.METADATA_KEY_ALBUM,
            MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST,
            MediaMetadataRetriever.METADATA_KEY_DURATION,
            MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER,
        ).forEach { key -> retriever.extractMetadata(key)?.let { tags[key] = it } }
    } catch (_: RuntimeException) {
        // Not readable as audio: listed by its name.
    } finally {
        retriever.release()
    }
    return indexedAudioOf(
        path = file.path,
        displayName = file.name,
        title = tags[MediaMetadataRetriever.METADATA_KEY_TITLE],
        artist = tags[MediaMetadataRetriever.METADATA_KEY_ARTIST],
        album = tags[MediaMetadataRetriever.METADATA_KEY_ALBUM],
        albumArtist = tags[MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST],
        durationMs = tags[MediaMetadataRetriever.METADATA_KEY_DURATION]?.toLongOrNull() ?: 0L,
        track = tags[MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER]?.substringBefore('/')?.toIntOrNull() ?: 0,
        sizeBytes = file.length(),
        addedSeconds = file.lastModified() / 1000,
        id = 0L,
    )
}
