package com.sonson.zettaiexplorer.ui.audio

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.shape.RoundedCornerShape
import coil3.compose.AsyncImage
import com.sonson.zettaiexplorer.data.audio.AudioArt
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.ui.theme.PrimaryButton
import com.sonson.zettaiexplorer.ui.theme.QuietButton
import com.sonson.zettaiexplorer.ui.theme.SecondaryButton
import com.sonson.zettaiexplorer.domain.AudioAlbum
import com.sonson.zettaiexplorer.domain.AudioArtist
import com.sonson.zettaiexplorer.domain.AudioFolder
import com.sonson.zettaiexplorer.domain.IndexedAudio
import com.sonson.zettaiexplorer.domain.formatDuration
import com.sonson.zettaiexplorer.playback.PlayerController
import com.sonson.zettaiexplorer.ui.player.MiniPlayer
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import com.sonson.zettaiexplorer.ui.theme.LocalTypeTints
import com.sonson.zettaiexplorer.ui.theme.LocalUiStyle
import com.sonson.zettaiexplorer.ui.theme.styledRow

/** How many songs of an album are tried for its picture: the first that has one gives it. */
private const val ArtTries = 4

/** The words and actions the library screen needs from outside: what to play, and where to go. */
class AudioLibraryActions(
    /** Starts [songs] at [index]; [shuffle] turns the shuffle mode on for it. */
    val onPlay: (songs: List<IndexedAudio>, index: Int, shuffle: Boolean) -> Unit,
    /**
     * Opens the form that edits the tags of [paths]: one song gets the single form, several the batch form. Asked by the Edit button of a
     * selection and by a long press on an album (the player has its own button for the song on screen).
     */
    val onEditTags: (paths: List<String>) -> Unit,
    val onOpenPlayer: () -> Unit,
    val onOpenSettings: () -> Unit,
    val onBack: () -> Unit,
)

/** Stateful side: reads the library again each time the screen opens, so a file copied since is there. */
@Composable
fun AudioLibraryScreen(viewModel: AudioLibraryViewModel, player: PlayerController, actions: AudioLibraryActions) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val playerState by player.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.refresh() }
    BackHandler(enabled = state.selecting) { viewModel.clearSelection() }
    BackHandler(enabled = state.detail != null && !state.selecting, onBack = viewModel::closeDetail)
    AudioLibraryContent(
        state = state,
        playerActive = playerState.active,
        actions = actions,
        onTab = viewModel::selectTab,
        onOpen = viewModel::open,
        onCloseDetail = viewModel::closeDetail,
        onToggleSelect = viewModel::toggleSelection,
        onSelectAll = viewModel::selectAll,
        onClearSelection = viewModel::clearSelection,
        onRetry = viewModel::refresh,
        miniPlayer = { MiniPlayer(player, onOpen = actions.onOpenPlayer) },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioLibraryContent(
    state: AudioLibraryState,
    playerActive: Boolean,
    actions: AudioLibraryActions,
    onTab: (AudioTab) -> Unit = {},
    onOpen: (AudioDetail) -> Unit = {},
    onCloseDetail: () -> Unit = {},
    onToggleSelect: (path: String) -> Unit = {},
    onSelectAll: () -> Unit = {},
    onClearSelection: () -> Unit = {},
    onRetry: () -> Unit = {},
    miniPlayer: @Composable () -> Unit = {},
) {
    val detail = state.detail
    Scaffold(
        topBar = {
            if (state.selecting) {
                TopAppBar(
                    title = { Text(pluralStringResource(R.plurals.selected_count, state.selection.size, state.selection.size), maxLines = 1) },
                    navigationIcon = {
                        IconButton(onClick = onClearSelection) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_clear_selection))
                        }
                    },
                    actions = { QuietButton(onClick = onSelectAll) { Text(stringResource(R.string.action_select_all)) } },
                )
            } else {
                TopAppBar(
                    title = { Text(detail?.title() ?: stringResource(R.string.audio_library_title), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    navigationIcon = {
                        IconButton(onClick = if (detail != null) onCloseDetail else actions.onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_up))
                        }
                    },
                )
            }
        },
        bottomBar = {
            if (state.selecting) SelectionBar(state.selection.size) { actions.onEditTags(selectedPaths(state)) } else miniPlayer()
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (detail == null) TabChips(state.tab, onTab)
            // With no mini-player under it, the list keeps clear of the navigation bar itself.
            Box(Modifier.weight(1f).fillMaxWidth().then(if (playerActive || state.selecting) Modifier else Modifier.windowInsetsPadding(WindowInsets.navigationBars))) {
                when {
                    state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    state.failed && state.songs.isEmpty() -> Message(R.string.audio_error, Glyphs.Audio, R.string.audio_retry, onRetry)
                    state.songs.isEmpty() -> Message(R.string.audio_empty, Glyphs.Audio, R.string.audio_open_settings, actions.onOpenSettings, R.string.audio_empty_hint)
                    detail != null -> SongList(state.detailSongs, actions, state.selection, onToggleSelect, PaddingValues(), header = true)
                    else -> when (state.tab) {
                        AudioTab.Songs -> SongList(state.songs, actions, state.selection, onToggleSelect, PaddingValues(), header = true)
                        AudioTab.Albums -> GroupList(
                            state.albums,
                            key = { "${it.name}|${it.artist}" },
                            onClick = { onOpen(AudioDetail.Album(it.name, it.artist)) },
                            onLongClick = { actions.onEditTags(it.songs.map { song -> song.path }) },
                        ) { AlbumRow(it) }
                        AudioTab.Artists -> GroupList(state.artists, key = { it.name }, onClick = { onOpen(AudioDetail.Artist(it.name)) }) { ArtistRow(it) }
                        AudioTab.Folders -> GroupList(state.folders, key = { it.path }, onClick = { onOpen(AudioDetail.Folder(it.path)) }) { FolderRow(it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioDetail.title(): String = when (this) {
    is AudioDetail.Album -> name.ifEmpty { stringResource(R.string.audio_unknown_album) }
    is AudioDetail.Artist -> name.ifEmpty { stringResource(R.string.audio_unknown_artist) }
    is AudioDetail.Folder -> path.substringAfterLast('/')
}

@Composable
private fun TabChips(selected: AudioTab, onSelect: (AudioTab) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AudioTab.entries.forEach { tab ->
            FilterChip(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                label = {
                    Text(
                        stringResource(
                            when (tab) {
                                AudioTab.Songs -> R.string.audio_tab_songs
                                AudioTab.Albums -> R.string.audio_tab_albums
                                AudioTab.Artists -> R.string.audio_tab_artists
                                AudioTab.Folders -> R.string.audio_tab_folders
                            },
                        ),
                    )
                },
            )
        }
    }
}

/** Play and Shuffle for the whole list, then its songs; a tap on a song plays the list from that song. */
@Composable
private fun SongList(
    songs: List<IndexedAudio>,
    actions: AudioLibraryActions,
    selection: Set<String>,
    onToggleSelect: (String) -> Unit,
    padding: PaddingValues,
    header: Boolean,
) {
    val selecting = selection.isNotEmpty()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
        if (header) item(key = "play-row") { PlayRow(songs, actions) }
        itemsIndexed(songs, key = { _, song -> song.path }) { index, song ->
            // A long press starts the selection (and picks or drops a song once it is going); a tap picks while selecting, plays otherwise.
            SongRow(song, selected = song.path in selection, onLongClick = { onToggleSelect(song.path) }) {
                if (selecting) onToggleSelect(song.path) else actions.onPlay(songs, index, false)
            }
        }
    }
}

/** What can be done with the songs picked: edit their tags (one song gets the single form, several the batch form). */
@Composable
private fun SelectionBar(count: Int, onEdit: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.Center) {
            PrimaryButton(onClick = onEdit, modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(), enabled = count > 0) {
                Icon(Glyphs.Pencil, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.songtags_title), modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}

/** The picked songs, in the order they are listed on screen. */
private fun selectedPaths(state: AudioLibraryState): List<String> {
    val shown = if (state.detail != null) state.detailSongs else state.songs
    return shown.map { it.path }.filter { it in state.selection }
}

@Composable
private fun PlayRow(songs: List<IndexedAudio>, actions: AudioLibraryActions) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PrimaryButton(onClick = { actions.onPlay(songs, 0, false) }, modifier = Modifier.weight(1f)) {
            Icon(Glyphs.Play, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.audio_play), modifier = Modifier.padding(start = 8.dp))
        }
        SecondaryButton(onClick = { actions.onPlay(songs, songs.indices.random(), true) }, modifier = Modifier.weight(1f)) {
            Icon(Glyphs.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.audio_shuffle), modifier = Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
private fun <T> GroupList(
    groups: List<T>,
    key: (T) -> String,
    onClick: (T) -> Unit,
    onLongClick: ((T) -> Unit)? = null,
    row: @Composable (T) -> Unit,
) {
    LazyColumn(Modifier.fillMaxSize()) {
        itemsIndexed(groups, key = { _, group -> key(group) }) { _, group ->
            // A long press on an album edits all its songs; the label tells TalkBack users the action exists.
            val modifier = if (onLongClick == null) Modifier.clickable { onClick(group) } else Modifier.combinedClickable(
                onLongClickLabel = stringResource(R.string.songtags_title),
                onLongClick = { onLongClick(group) },
                onClick = { onClick(group) },
            )
            Box(modifier) { row(group) }
        }
    }
}

@Composable
private fun SongRow(song: IndexedAudio, selected: Boolean, onLongClick: () -> Unit, onClick: () -> Unit) {
    val details = listOf(song.artist, song.album).filter { it.isNotEmpty() }.joinToString(" · ")
    AudioRow(
        icon = Glyphs.Audio,
        tint = LocalTypeTints.current.audio,
        art = AudioArt(listOf(song.id), ArtTries),
        title = song.title,
        details = details,
        trailing = formatDuration(song.durationMs),
        selected = selected,
        modifier = Modifier.combinedClickable(
            onLongClickLabel = stringResource(R.string.action_select_all),
            onLongClick = onLongClick,
            onClick = onClick,
        ),
    )
}

@Composable
private fun AlbumRow(album: AudioAlbum) {
    val artist = album.artist.ifEmpty { stringResource(R.string.audio_unknown_artist) }
    AudioRow(
        icon = Glyphs.Audio,
        tint = LocalTypeTints.current.audio,
        art = AudioArt(album.songs.map { it.id }, ArtTries),
        title = album.name.ifEmpty { stringResource(R.string.audio_unknown_album) },
        details = "$artist · ${pluralStringResource(R.plurals.audio_songs, album.songs.size, album.songs.size)}",
        trailing = formatDuration(album.durationMs),
    )
}

@Composable
private fun ArtistRow(artist: AudioArtist) {
    AudioRow(
        icon = Glyphs.Audio,
        tint = LocalTypeTints.current.audio,
        art = AudioArt(artist.songs.map { it.id }, ArtTries),
        title = artist.name.ifEmpty { stringResource(R.string.audio_unknown_artist) },
        details = "${pluralStringResource(R.plurals.audio_albums, artist.albumCount, artist.albumCount)} · " +
            pluralStringResource(R.plurals.audio_songs, artist.songs.size, artist.songs.size),
    )
}

@Composable
private fun FolderRow(folder: AudioFolder) {
    val parent = folder.path.substringBeforeLast('/', "").substringAfterLast('/')
    AudioRow(
        icon = Glyphs.Folder,
        tint = LocalTypeTints.current.folder,
        title = folder.name,
        details = listOf(pluralStringResource(R.plurals.audio_songs, folder.songs.size, folder.songs.size), parent).filter { it.isNotEmpty() }.joinToString(" · "),
    )
}

/** One row of any list: an icon in the badge column, the title and one line of details, and an optional value on the right. */
@Composable
private fun AudioRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    details: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
    art: AudioArt? = null,
    selected: Boolean = false,
) {
    val style = LocalUiStyle.current
    Row(
        modifier.styledRow(selected = selected).padding(horizontal = style.rowHorizontalPadding, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(style.badgeSize).clip(RoundedCornerShape(style.badgeCorner)), contentAlignment = Alignment.Center) {
            // The icon stays under the picture: it shows while the picture loads and for a song or an album that has none.
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
            if (art != null && art.songIds.isNotEmpty()) {
                AsyncImage(model = art, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
        }
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (details.isNotEmpty()) {
                Text(
                    details,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            Text(
                trailing,
                modifier = Modifier.padding(start = 12.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** An empty or error state: a large quiet icon, what happened, an optional hint and the one action that helps. */
@Composable
private fun Message(text: Int, icon: ImageVector, action: Int, onAction: () -> Unit, hint: Int? = null) {
    Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(56.dp))
        Text(stringResource(text), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 16.dp))
        if (hint != null) {
            Text(
                stringResource(hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        SecondaryButton(onClick = onAction, modifier = Modifier.padding(top = 8.dp)) { Text(stringResource(action)) }
    }
}
