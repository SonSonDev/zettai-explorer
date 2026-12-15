package com.sonson.zettaiexplorer.ui.audio

import com.sonson.zettaiexplorer.domain.withVaultSongs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.sections.SectionFolderStore
import com.sonson.zettaiexplorer.data.audio.AudioIndex
import com.sonson.zettaiexplorer.data.exclusions.ExclusionStore
import com.sonson.zettaiexplorer.domain.AudioAlbum
import com.sonson.zettaiexplorer.domain.AudioArtist
import com.sonson.zettaiexplorer.domain.AudioFolder
import com.sonson.zettaiexplorer.domain.FolderSection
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
    /** The paths of the songs picked for a batch edit; empty when no selection is going on. */
    val selection: Set<String> = emptySet(),
    /** The vault is open (the panel offers "vault only"), and only its songs are listed. */
    val vaultOpen: Boolean = false,
    val vaultOnly: Boolean = false,
) {
    val selecting: Boolean get() = selection.isNotEmpty()
}

/**
 * The audio library: every song of the media index that passes the player folders and the exclusions of the settings, listed by song,
 * album, artist and folder. The index is read once and again on [refresh]; changing the folders in the settings only filters what was
 * read, so the lists follow it at once. An open group that no longer holds anything closes by itself.
 */
class AudioLibraryViewModel(
    private val index: AudioIndex,
    folders: SectionFolderStore,
    exclusions: ExclusionStore,
    private val io: CoroutineDispatcher,
    private val exists: (String) -> Boolean = { File(it).exists() },
    /** The vault's songs for the library, none while it is closed. */
    vaultSongs: Flow<List<IndexedAudio>> = flowOf(emptyList()),
    /** Whether the vault is open, and all its songs (for "vault only"). */
    private val vaultOpen: Flow<Boolean> = flowOf(false),
    vaultAllSongs: Flow<List<IndexedAudio>> = flowOf(emptyList()),
) : ViewModel() {
    private val indexed = MutableStateFlow<List<IndexedAudio>?>(null)
    private val failed = MutableStateFlow(false)
    private val tab = MutableStateFlow(AudioTab.Songs)
    private val detail = MutableStateFlow<AudioDetail?>(null)
    private val selection = MutableStateFlow<Set<String>>(emptySet())

    /** The songs a batch edit was opened for, by the number the screen was given: only the number travels in the navigation. */
    private val batches = HashMap<Long, List<String>>()

    // "Vault only" is a choice of the moment: it ends with the vault, which leaves nothing behind.
    private val onlyChosen = MutableStateFlow(false)
    private val vaultOnly = combine(vaultOpen, onlyChosen) { open, chosen -> open && chosen }

    init {
        viewModelScope.launch { vaultOpen.collect { if (!it) onlyChosen.value = false } }
    }

    fun setVaultOnly(only: Boolean) {
        selection.value = emptySet()
        detail.value = null
        onlyChosen.value = only
    }

    private val vaultList = combine(vaultOnly, vaultSongs, vaultAllSongs) { only, chosen, everything -> if (only) everything else chosen }

    private val songs: StateFlow<List<IndexedAudio>?> = combine(indexed, folders.folders, exclusions.paths, vaultList, vaultOnly) { all, sections, excluded, hidden, only ->
        val scope = sections.scope(FolderSection.Music, excluded)
        all?.let { withVaultSongs(if (only) emptyList() else audioLibrary(it, scope.included, scope.excluded, exists), hidden) }
    }.flowOn(io).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val state: StateFlow<AudioLibraryState> = combine(songs, failed, tab, detail, combine(selection, vaultOpen, vaultOnly) { picked, open, only -> Triple(picked, open, only) }) { songs, failed, tab, detail, extra ->
        val (picked, open, only) = extra
        if (songs == null) return@combine AudioLibraryState(loading = !failed, failed = failed, tab = tab, vaultOpen = open, vaultOnly = only)
        val albums = audioAlbums(songs)
        val artists = audioArtists(songs)
        val folderList = audioFolders(songs)
        val opened = detail?.let { detailSongsOf(it, albums, artists, folderList) }?.takeIf { it.isNotEmpty() }
        AudioLibraryState(
            loading = false, failed = failed, tab = tab, songs = songs, albums = albums, artists = artists, folders = folderList,
            detail = detail.takeIf { opened != null }, detailSongs = opened.orEmpty(),
            // A picked song that left the library (deleted, renamed) is no longer picked.
            selection = if (picked.isEmpty()) picked else picked.intersect(songs.mapTo(HashSet()) { it.path }),
            vaultOpen = open, vaultOnly = only,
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
        selection.value = emptySet()
        detail.value = null
        tab.value = choice
    }

    fun open(group: AudioDetail) = detail.update { group }

    fun closeDetail() {
        selection.value = emptySet()
        detail.update { null }
    }

    /** Picks or drops one song: the first pick starts the selection, dropping the last one ends it. */
    fun toggleSelection(path: String) = selection.update { if (path in it) it - path else it + path }

    /** Picks every song of the list on screen (the open group's, or all of them). */
    fun selectAll() {
        val shown = state.value.let { if (it.detail != null) it.detailSongs else it.songs }
        selection.value = shown.mapTo(LinkedHashSet()) { it.path }
    }

    fun clearSelection() {
        selection.value = emptySet()
    }

    /** Remembers [paths] for a batch edit and returns the number the batch screen is opened with. */
    fun openBatch(paths: List<String>): Long {
        val id = System.nanoTime()
        batches[id] = paths
        return id
    }

    /** The songs of the batch [id], empty when it is unknown (the app was restarted since). */
    fun batchPaths(id: Long): List<String> = batches[id].orEmpty()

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
