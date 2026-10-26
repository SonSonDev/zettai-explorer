package com.sonson.zettaiexplorer.ui.audio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.audio.AudioFolderStore
import com.sonson.zettaiexplorer.data.audio.AudioIndex
import com.sonson.zettaiexplorer.data.exclusions.ExclusionStore
import com.sonson.zettaiexplorer.domain.AudioAlbum
import com.sonson.zettaiexplorer.domain.AudioArtist
import com.sonson.zettaiexplorer.domain.AudioFolder
import com.sonson.zettaiexplorer.domain.IndexedAudio
import com.sonson.zettaiexplorer.domain.audioAlbums
import com.sonson.zettaiexplorer.domain.audioArtists
import com.sonson.zettaiexplorer.domain.audioFolders
import com.sonson.zettaiexplorer.domain.audioLibrary
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import kotlin.coroutines.cancellation.CancellationException

/** The four ways the library lists its songs. */
enum class AudioTab { Songs, Albums, Artists, Folders }

/** A group opened from one of the lists, by its identity (not by the songs, which are read again at every refresh). */
sealed interface AudioDetail {
    data class Album(val name: String, val artist: String) : AudioDetail
    data class Artist(val name: String) : AudioDetail
    data class Folder(val path: String) : AudioDetail
}

/** What the library screen shows. [detail] is null when no group is open; [detailSongs] are the songs of the open group, in its order. */
data class AudioLibraryState(
    val loading: Boolean = true,
    val failed: Boolean = false,
    val tab: AudioTab = AudioTab.Songs,
    val songs: List<IndexedAudio> = emptyList(),
    val albums: List<AudioAlbum> = emptyList(),
    val artists: List<AudioArtist> = emptyList(),
    val folders: List<AudioFolder> = emptyList(),
    val detail: AudioDetail? = null,
    val detailSongs: List<IndexedAudio> = emptyList(),
)

/**
 * The audio library: every song of the media index that passes the player folders and the exclusions of the settings, listed by song,
 * album, artist and folder. The index is read once and again on [refresh]; changing the folders in the settings only filters what was
 * read, so the lists follow it at once. An open group that no longer holds anything closes by itself.
 */
class AudioLibraryViewModel(
    private val index: AudioIndex,
    folders: AudioFolderStore,
    exclusions: ExclusionStore,
    private val io: CoroutineDispatcher,
    private val exists: (String) -> Boolean = { File(it).exists() },
) : ViewModel() {
    private val indexed = MutableStateFlow<List<IndexedAudio>?>(null)
    private val failed = MutableStateFlow(false)
    private val tab = MutableStateFlow(AudioTab.Songs)
    private val detail = MutableStateFlow<AudioDetail?>(null)

    private val songs: StateFlow<List<IndexedAudio>?> = combine(indexed, folders.paths, exclusions.paths) { all, included, excluded ->
        all?.let { audioLibrary(it, included, excluded, exists) }
    }.flowOn(io).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val state: StateFlow<AudioLibraryState> = combine(songs, failed, tab, detail) { songs, failed, tab, detail ->
        if (songs == null) return@combine AudioLibraryState(loading = !failed, failed = failed, tab = tab)
        val albums = audioAlbums(songs)
        val artists = audioArtists(songs)
        val folderList = audioFolders(songs)
        val opened = detail?.let { detailSongsOf(it, albums, artists, folderList) }?.takeIf { it.isNotEmpty() }
        AudioLibraryState(
            loading = false, failed = failed, tab = tab, songs = songs, albums = albums, artists = artists, folders = folderList,
            detail = detail.takeIf { opened != null }, detailSongs = opened.orEmpty(),
        )
    }.flowOn(io).stateIn(viewModelScope, SharingStarted.Eagerly, AudioLibraryState())

    init {
        refresh()
    }

    /** Reads the media index again (files copied, moved or deleted since). What is shown stays until the new list is there. */
    fun refresh() {
        viewModelScope.launch {
            try {
                indexed.value = index.all()
                failed.value = false
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // A permission or a provider that is not ready: say so (with a retry) unless a list is already on screen.
                failed.value = true
            }
        }
    }

    fun selectTab(choice: AudioTab) {
        detail.value = null
        tab.value = choice
    }

    fun open(group: AudioDetail) = detail.update { group }

    fun closeDetail() = detail.update { null }

    private fun detailSongsOf(
        group: AudioDetail,
        albums: List<AudioAlbum>,
        artists: List<AudioArtist>,
        folders: List<AudioFolder>,
    ): List<IndexedAudio>? = when (group) {
        is AudioDetail.Album -> albums.firstOrNull { it.name == group.name && it.artist == group.artist }?.songs
        is AudioDetail.Artist -> artists.firstOrNull { it.name == group.name }?.songs
        is AudioDetail.Folder -> folders.firstOrNull { it.path == group.path }?.songs
    }
}
