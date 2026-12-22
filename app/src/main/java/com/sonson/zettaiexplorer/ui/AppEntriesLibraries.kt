package com.sonson.zettaiexplorer.ui

import androidx.compose.runtime.getValue
import android.widget.Toast
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.data.files.ClipboardMode
import com.sonson.zettaiexplorer.domain.TrackInfo
import com.sonson.zettaiexplorer.domain.audioQueueOf
import com.sonson.zettaiexplorer.domain.comicsAfter
import com.sonson.zettaiexplorer.ui.audio.AudioLibraryActions
import com.sonson.zettaiexplorer.ui.audio.AudioLibraryScreen
import com.sonson.zettaiexplorer.ui.audio.MusicPanel
import com.sonson.zettaiexplorer.ui.audio.SongTagBatchScreen
import com.sonson.zettaiexplorer.ui.audio.SongTagBatchViewModel
import com.sonson.zettaiexplorer.ui.audio.SongTagEditScreen
import com.sonson.zettaiexplorer.ui.audio.SongTagEditViewModel
import com.sonson.zettaiexplorer.ui.comics.ComicLibraryScreen
import com.sonson.zettaiexplorer.ui.comics.ComicLibraryState
import com.sonson.zettaiexplorer.ui.comics.ComicPanel
import com.sonson.zettaiexplorer.ui.gallery.GalleryPanel
import com.sonson.zettaiexplorer.ui.gallery.GalleryScreen
import com.sonson.zettaiexplorer.ui.library.LibraryFrame
import com.sonson.zettaiexplorer.ui.library.libraryPaneWidth
import com.sonson.zettaiexplorer.ui.player.PlayerScreen
import java.io.File

/** The screens of one family, added to the navigation (moved out of `AppRoot` to keep it short; the code is unchanged). */
internal fun EntryProviderScope<NavKey>.libraryEntries(nav: AppNav) = with(nav) {
        entry<Screen.Gallery> {
            LibraryFrame(twoPane, { GalleryPanel(gallery, libraryLinks, close = {}) }) {
                GalleryScreen(
                    paneWidth = if (twoPane) libraryPaneWidth() else 0.dp,
                    viewModel = gallery,
                    onOpenMedia = { path -> backStack.add(Screen.Media(path, fromGallery = true, session = System.nanoTime())) },
                    onBack = pop,
                    onProcessImages = { paths, options -> browser.processImages(paths, options) },
                    onMoveToVault = { paths -> whenUnlocked { vault.moveIn(paths) } },
                    // Back to the explorer, on the destination, where the paste asks about clashes and shows its progress banner.
                    onTransfer = { paths, destination, mode ->
                        pop()
                        browser.open(destination)
                        if (mode == ClipboardMode.Cut) browser.moveInto(paths, destination) else browser.copyInto(paths, destination)
                    },
                )
            }
        }
        entry<Screen.ComicLibrary> {
            LibraryFrame(twoPane, { ComicPanel(comics, libraryLinks, close = {}) }) {
                ComicLibraryScreen(
                    viewModel = comics,
                    onOpen = { path ->
                        val wall = (comics.state.value as? ComicLibraryState.Content)?.comics.orEmpty()
                        backStack.add(Screen.Comic(path, System.nanoTime(), comicsAfter(wall.map { it.path }, path)))
                    },
                    onOpenSettings = { backStack.add(Screen.Settings) },
                    onBatchRename = { entries -> backStack.add(Screen.BatchRename(browser.openBatchRenameOf(entries))) },
                    inVault = vaultSession::holds,
                )
            }
        }
        entry<Screen.Music> {
            LibraryFrame(twoPane, { MusicPanel(music, libraryLinks, close = {}) }) {
                AudioLibraryScreen(
                    viewModel = music,
                    player = player,
                    actions = AudioLibraryActions(
                        // The player screen opens over the library; Back returns here, with the mini-player at the foot.
                        onPlay = { songs, index, shuffle ->
                            audioQueueOf(songs, index)?.let {
                                player.start(it, shuffle = if (shuffle) true else null)
                                backStack.add(Screen.Player)
                            }
                        },
                        onEditTags = { paths ->
                            when (paths.size) {
                                0 -> Unit
                                // Editing tags keeps the old file in the trash, outside the vault.
                                else -> if (paths.any(vaultSession::holds)) {
                                    Toast.makeText(context, R.string.vault_no_tag_edit, Toast.LENGTH_LONG).show()
                                } else if (paths.size == 1) {
                                    backStack.add(Screen.SongTagEdit(paths.single(), System.nanoTime()))
                                } else {
                                    backStack.add(Screen.SongTagBatch(music.openBatch(paths)))
                                }
                            }
                        },
                        onOpenPlayer = { if (backStack.lastOrNull() != Screen.Player) backStack.add(Screen.Player) },
                        onOpenSettings = { backStack.add(Screen.Settings) },
                        onBack = pop,
                    ),
                )
            }
        }
        entry<Screen.Player> { PlayerScreen(controller = player, onEditTags = { path -> backStack.add(Screen.SongTagEdit(path, System.nanoTime())) }, onBack = pop, canEdit = { !vaultSession.holds(it) }) }
        entry<Screen.SongTagBatch> { key ->
            val paths = music.batchPaths(key.session)
            // The list of songs is gone (the app was restarted): nothing to edit, back to the library.
            if (paths.isEmpty()) {
                LaunchedEffect(key) { pop() }
            } else {
                val batch: SongTagBatchViewModel = viewModel(key = "songbatch:${key.session}", factory = viewModelFactory { initializer { newSongTagBatch(paths) } })
                SongTagBatchScreen(
                    viewModel = batch,
                    onClose = { saved ->
                        pop()
                        music.clearSelection()
                        music.refresh()
                        saved.forEach { (path, tags) ->
                            player.trackRewritten(path, TrackInfo(tags.title.ifEmpty { File(path).nameWithoutExtension }, tags.artist, tags.album))
                        }
                    },
                    onBack = pop,
                )
            }
        }
        entry<Screen.SongTagEdit> { key ->
            val edit: SongTagEditViewModel = viewModel(key = "songtags:${key.path}:${key.session}", factory = viewModelFactory { initializer { newSongTagEdit(key.path) } })
            SongTagEditScreen(
                viewModel = edit,
                onSaved = { path, tags ->
                    pop()
                    // The library lists the file by its new tags; a queue that holds the file reads the new one and shows them too.
                    music.refresh()
                    player.trackRewritten(path, TrackInfo(tags.title.ifEmpty { File(path).nameWithoutExtension }, tags.artist, tags.album))
                },
                onBack = pop,
            )
        }
}
