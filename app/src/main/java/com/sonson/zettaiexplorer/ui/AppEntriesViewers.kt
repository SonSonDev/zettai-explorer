package com.sonson.zettaiexplorer.ui

import androidx.compose.runtime.getValue
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.domain.fileTypeOf
import com.sonson.zettaiexplorer.domain.shortTitle
import com.sonson.zettaiexplorer.ui.archive.ArchiveScreen
import com.sonson.zettaiexplorer.ui.archive.ArchiveViewModel
import com.sonson.zettaiexplorer.ui.browser.Listing
import com.sonson.zettaiexplorer.domain.isInsideStorage
import com.sonson.zettaiexplorer.ui.comics.ComicLibraryState
import com.sonson.zettaiexplorer.ui.editor.ImageEditorScreen
import com.sonson.zettaiexplorer.ui.editor.ImageEditorViewModel
import com.sonson.zettaiexplorer.ui.html.HtmlViewerScreen
import com.sonson.zettaiexplorer.ui.html.HtmlViewerViewModel
import com.sonson.zettaiexplorer.ui.text.TextEditScreen
import com.sonson.zettaiexplorer.ui.text.TextEditViewModel
import com.sonson.zettaiexplorer.ui.text.TextViewerScreen
import com.sonson.zettaiexplorer.ui.videoeditor.VideoEditorScreen
import com.sonson.zettaiexplorer.ui.videoeditor.VideoEditorViewModel
import com.sonson.zettaiexplorer.ui.viewer.comic.ComicScreen
import com.sonson.zettaiexplorer.ui.viewer.comic.ComicViewModel
import com.sonson.zettaiexplorer.ui.viewer.media.MediaViewerScreen
import com.sonson.zettaiexplorer.ui.viewer.media.MediaViewerViewModel
import com.sonson.zettaiexplorer.ui.viewer.media.viewerList
import com.sonson.zettaiexplorer.ui.viewer.pdf.PdfViewerScreen
import java.io.File
import kotlinx.coroutines.flow.receiveAsFlow

/** The screens of one family, added to the navigation (moved out of `AppRoot` to keep it short; the code is unchanged). */
internal fun EntryProviderScope<NavKey>.viewerEntries(nav: AppNav) = with(nav) {
        entry<Screen.PdfViewer> { key -> if (vaultOpen || !vaultSession.holds(key.path)) PdfViewerScreen(path = key.path, onBack = pop) }
        entry<Screen.Comic> { key ->
            if (!vaultOpen && vaultSession.holds(key.path)) return@entry
            val comic: ComicViewModel = viewModel(key = "comic-${key.session}", factory = viewModelFactory { initializer { newComic(key.path) } })
            val next = key.following.firstOrNull()
            ComicScreen(
                name = File(key.path).name,
                viewModel = comic,
                onBack = pop,
                // A copy in the cache (a file another app handed over) is not the user's file: nothing to rewrite there.
            canRemovePages = vaultSession.holds(key.path) || isInsideStorage(key.path),
                nextTitle = next?.let { path ->
                    val title = File(path).nameWithoutExtension
                    if ((comicsState as? ComicLibraryState.Content)?.shortTitles == true) shortTitle(title) else title
                },
                // In place of the one just read: Back still leads to where the first one was opened.
                onNext = { next?.let { backStack[backStack.lastIndex] = Screen.Comic(it, System.nanoTime(), key.following.drop(1)) } },
            )
        }
        entry<Screen.TextViewer> { key ->
            TextViewerScreen(path = key.path, onEdit = { backStack.add(Screen.TextEdit(key.path, fromViewer = true)) }, onBack = pop)
        }
        entry<Screen.TextEdit> { key ->
            val edit: TextEditViewModel = viewModel(key = "textedit:${key.path}", factory = viewModelFactory { initializer { newTextEdit(key.path) } })
            TextEditScreen(
                path = key.path,
                viewModel = edit,
                // The viewer under the editor still shows the old text: replace it with a fresh one.
                onSaved = {
                    pop()
                    if (key.fromViewer) {
                        pop()
                        backStack.add(Screen.TextViewer(key.path))
                    }
                },
                onBack = pop,
            )
        }
        entry<Screen.HtmlViewer> { key ->
            val html: HtmlViewerViewModel = viewModel(factory = viewModelFactory { initializer { newHtmlViewer() } })
            HtmlViewerScreen(path = key.path, viewModel = html, onBack = pop, inVault = vaultSession.holds(key.path))
        }
        entry<Screen.Archive> { key ->
            val archive: ArchiveViewModel = viewModel(key = key.path, factory = viewModelFactory { initializer { newArchive(key.path) } })
            ArchiveScreen(
                name = File(key.path).name,
                viewModel = archive,
                onBack = pop,
                onShowFolder = { path -> follow(AppLink.OpenFolder(path)) },
            )
        }
        entry<Screen.Media> { key ->
            // The viewer takes a snapshot of the list it was opened from: the explorer's listing or the Gallery's, in list order.
            val galleryState by gallery.state.collectAsStateWithLifecycle()
            val confined = vaultSession.holds(key.path)
            // Restored by a new process, where the vault is closed: the entry is about to be removed.
            if (confined && !vaultOpen) return@entry
            val shown = when {
                // From the Gallery a vault file is among the others.
                confined && !key.fromGallery -> vaultState.entries.orEmpty()
                key.solo -> emptyList()
                key.fromGallery -> galleryState.entries
                else -> (browserState.listing as? Listing.Content)?.entries.orEmpty()
            }
            val listing = viewerList(shown, key.path) { soloEntry(key.path) }
            val viewer: MediaViewerViewModel = viewModel(
                key = "media:${key.fromGallery}:${key.solo}:${key.session}:${key.path}",
                factory = viewModelFactory { initializer { newMediaViewer(listing) } },
            )
            val activity = LocalActivity.current
            // A delete or a rename made in the viewer leaves the lists out of date: reload them once the viewer has closed.
            DisposableEffect(viewer) {
                onDispose {
                    if (viewer.state.value.changed) {
                        browser.refresh()
                        gallery.refresh()
                    }
                    // Closed for good, not turned: nothing will look at this viewer again.
                    if (activity?.isChangingConfigurations != true) viewer.release()
                }
            }
            MediaViewerScreen(
                confined = vaultSession::holds,
                viewModel = viewer,
                startPath = key.path,
                onBack = pop,
                onEdit = { path ->
                    val session = System.nanoTime()
                    // A video has its own editor.
                    backStack.add(if (fileTypeOf(File(path).name, false) == FileType.Video) Screen.VideoEditor(path, session) else Screen.ImageEditor(path, session))
                },
                onProcessImages = { path, options -> browser.processImages(listOf(path), options) },
                edits = remember(editOutcomes) { editOutcomes.receiveAsFlow() },
            )
        }
        entry<Screen.VideoEditor> { key ->
            val editor: VideoEditorViewModel = viewModel(
                key = "video-editor:${key.path}:${key.session}",
                factory = viewModelFactory { initializer { newVideoEditor(key.path) } },
            )
            VideoEditorScreen(
                viewModel = editor,
                onClose = pop,
                // The export is already in the list: the user lands on it (Back then returns to the viewer) instead of a banner.
                onStarted = {
                    pop()
                    backStack.add(Screen.Exports)
                },
            )
        }
        entry<Screen.ImageEditor> { key ->
            val editor: ImageEditorViewModel = viewModel(
                key = "editor:${key.path}:${key.session}",
                factory = viewModelFactory { initializer { newImageEditor(key.path) } },
            )
            ImageEditorScreen(
                viewModel = editor,
                onClose = pop,
                onDone = { outcome ->
                    editOutcomes.trySend(outcome)
                    // The folder and the Gallery hold a new file, or a changed one.
                    browser.refresh()
                    gallery.refresh()
                    pop()
                },
            )
        }
}
