package com.sonson.zettaiexplorer.ui

import android.content.Context
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.sonson.zettaiexplorer.data.ftp.FtpLoginStore
import com.sonson.zettaiexplorer.data.ftp.FtpShare
import com.sonson.zettaiexplorer.data.backup.DataTransfer
import com.sonson.zettaiexplorer.data.vault.VaultSession
import com.sonson.zettaiexplorer.playback.PlayerController
import com.sonson.zettaiexplorer.ui.archive.ArchiveViewModel
import com.sonson.zettaiexplorer.ui.audio.AudioLibraryViewModel
import com.sonson.zettaiexplorer.ui.audio.SongTagBatchViewModel
import com.sonson.zettaiexplorer.ui.audio.SongTagEditViewModel
import com.sonson.zettaiexplorer.ui.browser.BrowserState
import com.sonson.zettaiexplorer.ui.browser.BrowserViewModel
import com.sonson.zettaiexplorer.ui.cleanup.CleanupViewModel
import com.sonson.zettaiexplorer.ui.comics.ComicLibraryState
import com.sonson.zettaiexplorer.ui.comics.ComicLibraryViewModel
import com.sonson.zettaiexplorer.ui.duplicates.DuplicatesViewModel
import com.sonson.zettaiexplorer.ui.editor.EditOutcome
import com.sonson.zettaiexplorer.ui.editor.ImageEditorViewModel
import com.sonson.zettaiexplorer.ui.exports.ExportsViewModel
import com.sonson.zettaiexplorer.ui.gallery.GalleryViewModel
import com.sonson.zettaiexplorer.ui.html.HtmlViewerViewModel
import com.sonson.zettaiexplorer.ui.library.LibraryLinks
import com.sonson.zettaiexplorer.ui.receive.ReceiveViewModel
import com.sonson.zettaiexplorer.ui.recents.RecentsViewModel
import com.sonson.zettaiexplorer.ui.tags.ManageTagsViewModel
import com.sonson.zettaiexplorer.ui.tags.TagsViewModel
import com.sonson.zettaiexplorer.ui.rules.RulesViewModel
import com.sonson.zettaiexplorer.ui.settings.SettingsViewModel
import com.sonson.zettaiexplorer.ui.terminal.TerminalViewModel
import com.sonson.zettaiexplorer.ui.text.TextEditViewModel
import com.sonson.zettaiexplorer.ui.tidy.TidyViewModel
import com.sonson.zettaiexplorer.ui.trash.TrashViewModel
import com.sonson.zettaiexplorer.ui.vault.VaultUiState
import com.sonson.zettaiexplorer.ui.vault.VaultViewModel
import com.sonson.zettaiexplorer.ui.videoeditor.VideoEditorViewModel
import com.sonson.zettaiexplorer.ui.viewer.comic.ComicViewModel
import com.sonson.zettaiexplorer.ui.viewer.media.MediaViewerViewModel
import com.sonson.zettaiexplorer.domain.FileEntry
import kotlinx.coroutines.channels.Channel

/**
 * What the screens of the navigation share: the back stack and the ways to move in it, the ViewModels that live above it and the
 * factories of the others, and the values of `AppRoot` the screens read (taken again at each recomposition). A plain holder, so the
 * screens can sit in files of their own (`AppEntries*`).
 */
internal class AppNav(
    val backStack: NavBackStack<NavKey>,
    val pop: () -> Unit,
    val follow: (AppLink) -> Unit,
    val whenUnlocked: (() -> Unit) -> Unit,
    val browser: BrowserViewModel,
    val gallery: GalleryViewModel,
    val music: AudioLibraryViewModel,
    val comics: ComicLibraryViewModel,
    val trash: TrashViewModel,
    val rules: RulesViewModel,
    val tidy: TidyViewModel,
    val vault: VaultViewModel,
    val vaultSession: VaultSession,
    val transfer: DataTransfer,
    val settings: SettingsViewModel,
    val exports: ExportsViewModel,
    val player: PlayerController,
    val ftp: FtpShare,
    val ftpLogin: FtpLoginStore,
    val keepLit: Boolean,
    val onFtpKeepScreenOn: (Boolean) -> Unit,
    val newMediaViewer: (List<FileEntry>) -> MediaViewerViewModel,
    val newImageEditor: (String) -> ImageEditorViewModel,
    val newVideoEditor: (String) -> VideoEditorViewModel,
    val newDuplicates: (String) -> DuplicatesViewModel,
    val newCleanup: () -> CleanupViewModel,
    val newTerminal: (String) -> TerminalViewModel,
    val newHtmlViewer: () -> HtmlViewerViewModel,
    val newArchive: (String) -> ArchiveViewModel,
    val newComic: (String) -> ComicViewModel,
    val newReceive: (List<String>) -> ReceiveViewModel,
    val newRecents: () -> RecentsViewModel,
    val newManageTags: () -> ManageTagsViewModel,
    val newTags: () -> TagsViewModel,
    val newTextEdit: (String) -> TextEditViewModel,
    val newSongTagEdit: (String) -> SongTagEditViewModel,
    val newSongTagBatch: (List<String>) -> SongTagBatchViewModel,
    val twoPane: Boolean,
    val libraryLinks: LibraryLinks,
    val browserState: BrowserState,
    val comicsState: ComicLibraryState,
    val vaultState: VaultUiState,
    val vaultOpen: Boolean,
    val context: Context,
    val editOutcomes: Channel<EditOutcome>,
)
