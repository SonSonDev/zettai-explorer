package com.sonson.zettaiexplorer.ui

import com.sonson.zettaiexplorer.data.ftp.FtpLoginStore
import com.sonson.zettaiexplorer.data.ftp.FtpState
import android.view.WindowManager
import com.sonson.zettaiexplorer.data.ftp.FtpShare
import com.sonson.zettaiexplorer.work.FtpService
import com.sonson.zettaiexplorer.ui.ftp.FtpScreen
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.sonson.zettaiexplorer.ui.tidy.TidyFolder
import android.widget.Toast
import com.sonson.zettaiexplorer.ui.settings.VaultFolders
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.sonson.zettaiexplorer.R
import androidx.compose.ui.platform.LocalContext
import coil3.SingletonImageLoader
import com.sonson.zettaiexplorer.data.vault.VaultSession
import com.sonson.zettaiexplorer.ui.vault.VaultViewModel
import com.sonson.zettaiexplorer.ui.vault.VaultScreen
import com.sonson.zettaiexplorer.ui.vault.VaultOpeners
import com.sonson.zettaiexplorer.ui.vault.VaultPicker
import com.sonson.zettaiexplorer.ui.vault.unlockVault
import com.sonson.zettaiexplorer.ui.tidy.TidyScreen
import com.sonson.zettaiexplorer.ui.tidy.TidyViewModel
import com.sonson.zettaiexplorer.domain.comicsAfter
import com.sonson.zettaiexplorer.domain.shortTitle
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.Surface
import com.sonson.zettaiexplorer.ui.library.SectionBar
import com.sonson.zettaiexplorer.ui.comics.ComicLibraryState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import com.sonson.zettaiexplorer.ui.library.LibraryFrame
import com.sonson.zettaiexplorer.ui.library.LibraryLinks
import com.sonson.zettaiexplorer.ui.library.libraryPaneWidth
import com.sonson.zettaiexplorer.ui.library.closing
import com.sonson.zettaiexplorer.ui.comics.ComicPanel
import com.sonson.zettaiexplorer.ui.audio.MusicPanel
import com.sonson.zettaiexplorer.ui.gallery.GalleryPanel
import com.sonson.zettaiexplorer.ui.viewer.media.MediaViewerViewModel
import com.sonson.zettaiexplorer.ui.viewer.media.MediaViewerScreen
import com.sonson.zettaiexplorer.ui.viewer.media.viewerList
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.FolderSection
import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.domain.fileTypeOf
import com.sonson.zettaiexplorer.domain.audioQueue
import com.sonson.zettaiexplorer.domain.audioInfoOf
import com.sonson.zettaiexplorer.domain.audioQueueOf
import com.sonson.zettaiexplorer.ui.comics.ComicLibraryScreen
import com.sonson.zettaiexplorer.ui.comics.ComicLibraryViewModel
import com.sonson.zettaiexplorer.ui.audio.AudioLibraryActions
import com.sonson.zettaiexplorer.ui.audio.AudioLibraryScreen
import com.sonson.zettaiexplorer.ui.audio.AudioLibraryViewModel
import com.sonson.zettaiexplorer.ui.audio.SongTagBatchScreen
import com.sonson.zettaiexplorer.ui.audio.SongTagBatchViewModel
import com.sonson.zettaiexplorer.ui.audio.SongTagEditScreen
import com.sonson.zettaiexplorer.ui.audio.SongTagEditViewModel
import com.sonson.zettaiexplorer.domain.TrackInfo
import com.sonson.zettaiexplorer.playback.PlayerController
import com.sonson.zettaiexplorer.ui.player.MiniPlayer
import com.sonson.zettaiexplorer.ui.player.PlayerScreen
import com.sonson.zettaiexplorer.ui.cleanup.CleanupScreen
import com.sonson.zettaiexplorer.ui.cleanup.CleanupViewModel
import com.sonson.zettaiexplorer.ui.duplicates.DuplicatesScreen
import com.sonson.zettaiexplorer.ui.duplicates.DuplicatesViewModel
import com.sonson.zettaiexplorer.ui.exports.ExportsScreen
import com.sonson.zettaiexplorer.ui.terminal.TerminalScreen
import com.sonson.zettaiexplorer.ui.terminal.TerminalViewModel
import com.sonson.zettaiexplorer.ui.archive.ArchiveScreen
import com.sonson.zettaiexplorer.ui.archive.ArchiveViewModel
import com.sonson.zettaiexplorer.data.files.ClipboardMode
import com.sonson.zettaiexplorer.ui.html.HtmlViewerScreen
import com.sonson.zettaiexplorer.ui.text.TextEditScreen
import com.sonson.zettaiexplorer.ui.text.TextEditViewModel
import com.sonson.zettaiexplorer.ui.text.TextViewerScreen
import com.sonson.zettaiexplorer.ui.html.HtmlViewerViewModel
import com.sonson.zettaiexplorer.ui.exports.ExportsViewModel
import com.sonson.zettaiexplorer.ui.videoeditor.VideoEditorScreen
import com.sonson.zettaiexplorer.ui.videoeditor.VideoEditorViewModel
import java.io.File
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Composable
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.flow.Flow
import androidx.compose.runtime.remember
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.domain.HomeEntry
import com.sonson.zettaiexplorer.ui.browser.BrowserActions
import com.sonson.zettaiexplorer.ui.browser.PhoneDrawer
import com.sonson.zettaiexplorer.ui.browser.primaryDir
import com.sonson.zettaiexplorer.ui.browser.TwoPaneMinWidthDp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.sonson.zettaiexplorer.data.backup.DataTransfer
import com.sonson.zettaiexplorer.data.video.doneIds
import com.sonson.zettaiexplorer.ui.browser.BrowserScreen
import com.sonson.zettaiexplorer.ui.browser.BrowserViewModel
import com.sonson.zettaiexplorer.ui.browser.Listing
import com.sonson.zettaiexplorer.ui.editor.EditOutcome
import com.sonson.zettaiexplorer.ui.editor.ImageEditorScreen
import com.sonson.zettaiexplorer.ui.editor.ImageEditorViewModel
import com.sonson.zettaiexplorer.ui.gallery.GalleryScreen
import com.sonson.zettaiexplorer.ui.gallery.GalleryViewModel
import com.sonson.zettaiexplorer.ui.batchrename.BatchRenameScreen
import com.sonson.zettaiexplorer.ui.batchrename.BatchRenameViewModel
import com.sonson.zettaiexplorer.ui.rules.RulesScreen
import com.sonson.zettaiexplorer.ui.settings.SettingsSectionScreen
import com.sonson.zettaiexplorer.ui.settings.SettingsPageScreen
import com.sonson.zettaiexplorer.ui.settings.SettingsScreen
import com.sonson.zettaiexplorer.ui.settings.SettingsViewModel
import com.sonson.zettaiexplorer.ui.rules.RulesViewModel
import com.sonson.zettaiexplorer.ui.theme.Motion
import com.sonson.zettaiexplorer.ui.trash.TrashScreen
import com.sonson.zettaiexplorer.ui.trash.TrashViewModel
import com.sonson.zettaiexplorer.ui.viewer.comic.ComicScreen
import com.sonson.zettaiexplorer.ui.viewer.comic.ComicViewModel
import com.sonson.zettaiexplorer.ui.viewer.pdf.PdfViewerScreen

/** The file at [path] as a one-item list for the viewer, or null when it is gone. */
private fun soloEntry(path: String): FileEntry? {
    val file = File(path)
    if (!file.isFile) return null
    return FileEntry(path, file.name, fileTypeOf(file.name, false), file.length(), file.lastModified())
}

/**
 * Navigation 3 back stack: a list we push to and pop from, saved like `rememberSaveable` state, so a theme switch, a rotation or
 * a font change (which recreate the activity) keep the screen being shown instead of falling back to the explorer. The browser and trash ViewModels live above the
 * stack so the folder, sort and scroll position survive opening and closing a screen.
 */
@Composable
@OptIn(ExperimentalLayoutApi::class)
fun AppRoot(
    browser: BrowserViewModel,
    gallery: GalleryViewModel,
    music: AudioLibraryViewModel,
    comics: ComicLibraryViewModel,
    trash: TrashViewModel,
    rules: RulesViewModel,
    tidy: TidyViewModel,
    vault: VaultViewModel,
    vaultSession: VaultSession,
    transfer: DataTransfer,
    settings: SettingsViewModel,
    newMediaViewer: (List<FileEntry>) -> MediaViewerViewModel,
    exports: ExportsViewModel,
    /** Where a notification sends the app; read as soon as the screens are up. */
    links: Flow<AppLink>,
    newImageEditor: (String) -> ImageEditorViewModel,
    newVideoEditor: (String) -> VideoEditorViewModel,
    newDuplicates: (String) -> DuplicatesViewModel,
    newCleanup: () -> CleanupViewModel,
    newTerminal: (String) -> TerminalViewModel,
    newHtmlViewer: () -> HtmlViewerViewModel,
    newArchive: (String) -> ArchiveViewModel,
    newComic: (String) -> ComicViewModel,
    newTextEdit: (String) -> TextEditViewModel,
    newSongTagEdit: (String) -> SongTagEditViewModel,
    newSongTagBatch: (List<String>) -> SongTagBatchViewModel,
    newBatchRename: (List<FileEntry>) -> BatchRenameViewModel,
    player: PlayerController,
    ftp: FtpShare,
    ftpLogin: FtpLoginStore,
    ftpKeepScreenOn: Flow<Boolean>,
    onFtpKeepScreenOn: (Boolean) -> Unit,
) {
    val backStack = rememberNavBackStack(Screen.Browser)
    // Lit on every page while the server runs, if asked. A flag of the window, so a page that lights the screen for itself
    // (comic, vault) and lets go does not turn it off.
    val ftpState by ftp.state.collectAsStateWithLifecycle()
    val keepLit by ftpKeepScreenOn.collectAsStateWithLifecycle(false)
    val window = LocalActivity.current?.window
    val lit = keepLit && ftpState is FtpState.On
    DisposableEffect(window, lit) {
        if (lit) window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
    // What the editor did, for the viewer underneath it to say once the editor has closed.
    val editOutcomes = remember { Channel<EditOutcome>(Channel.BUFFERED) }
    val browserState by browser.state.collectAsStateWithLifecycle()

    // Leaving the trash may have restored files into the folder being browsed: reload it.
    // The explorer at the bottom is never removed: a second tap on a Back arrow while the page is still sliding out would empty the stack, which NavDisplay refuses (crash).
    fun pop() {
        if (backStack.size > 1 && backStack.removeLastOrNull() == Screen.Trash) browser.refresh()
    }

    // A notification or the list of exports sends the app to a file, a folder, or the list.
    fun follow(link: AppLink) {
        when (link) {
            AppLink.Exports -> if (backStack.lastOrNull() != Screen.Exports) backStack.add(Screen.Exports)
            // Nothing to show once the queue was closed: the app then just opens where it was.
            AppLink.Player -> if (player.state.value.active && backStack.lastOrNull() != Screen.Player) backStack.add(Screen.Player)
            is AppLink.OpenFile -> if (File(link.path).isFile) backStack.add(Screen.Media(link.path, solo = true, session = System.nanoTime()))
            is AppLink.OpenFolder -> {
                val folder = File(link.path)
                if (folder.isDirectory) {
                    browser.open(folder)
                    while (backStack.size > 1) backStack.removeLastOrNull()
                }
            }
        }
    }
    LaunchedEffect(links) { links.collect(::follow) }
    // A file that an export has just written is not in the lists the explorer and the Gallery read before: they are read again when one ends.
    LaunchedEffect(exports) {
        var known = exports.items.value.doneIds()
        exports.items.collect { list ->
            val done = list.doneIds()
            if ((done - known).isNotEmpty()) {
                browser.refresh()
                gallery.refresh()
            }
            known = done
        }
    }

    // The side panel belongs to the pages that list things; a viewer, an editor, a form or the player is full screen and has none.
    val top = backStack.lastOrNull()
    val twoPane = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() } >= TwoPaneMinWidthDp.dp
    val onPage = top is Screen.Gallery || top is Screen.Music || top is Screen.ComicLibrary || top is Screen.Trash || top is Screen.Settings ||
        top is Screen.Exports || top is Screen.Rules || top is Screen.Tidy || top is Screen.Duplicates || top is Screen.Cleanup
    val onBrowser = top is Screen.Browser

    // The vault: its pages live only while it is open, and nothing it showed stays in the image cache once it closes.
    val vaultOpen by vaultSession.open.collectAsStateWithLifecycle()
    val vaultState by vault.state.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    val context = LocalContext.current
    var wasOpen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(vaultOpen) {
        val closing = wasOpen && !vaultOpen
        wasOpen = vaultOpen
        if (!vaultOpen) {
            tidy.vaultClosed()
            if (closing) backStack.removeAll { key -> (key is Screen.Media && key.fromGallery) || (key is Screen.Comic && key.following.any(vaultSession::holds)) }
            backStack.removeAll { key ->
                key == Screen.Vault || (key is Screen.Media && vaultSession.holds(key.path)) ||
                    (key is Screen.Comic && vaultSession.holds(key.path)) || (key is Screen.PdfViewer && vaultSession.holds(key.path))
            }
            SingletonImageLoader.get(context).memoryCache?.clear()
        }
    }
    fun whenUnlocked(action: () -> Unit) {
        if (vaultOpen) {
            action()
        } else {
            activity?.unlockVault {
                vaultSession.unlock()
                action()
            }
        }
    }

    VaultPicker(vault.inside) {
        val moves = vault.takeMoveIn()
        if (moves.isNotEmpty()) {
            // One background job at a time: say so rather than drop the move.
            if (browserState.progress != null) {
                Toast.makeText(context, R.string.vault_busy, Toast.LENGTH_LONG).show()
            } else {
                browser.moveEach(moves)
                browser.clearSelection()
                gallery.clearSelection()
            }
        }
    }
    // Back to the explorer, closing every page above it; what the trash restored shows when it closes.
    fun toExplorer() {
        var left = false
        while (backStack.size > 1) if (backStack.removeLastOrNull() == Screen.Trash) left = true
        if (left) browser.refresh()
    }
    // Shows [page] in place of the page being shown, so Back returns to where that one was opened from rather than through each panel choice.
    fun showPage(page: Screen) {
        if (top == page) return
        if (onPage && backStack.removeLastOrNull() == Screen.Trash) browser.refresh()
        backStack.add(page)
    }
    val panelActions = BrowserActions(
        onOpenVault = { whenUnlocked { backStack.add(Screen.Vault) } },
        onOpenSettings = { backStack.add(Screen.Settings) },
        onNavigate = { dir ->
            toExplorer()
            browser.open(dir)
        },
        onGoHome = {
            toExplorer()
            browser.goHome()
        },
        onOpenEntry = { entry ->
            when (entry) {
                HomeEntry.Gallery -> showPage(Screen.Gallery)
                HomeEntry.Music -> showPage(Screen.Music)
                HomeEntry.Comics -> showPage(Screen.ComicLibrary)
                HomeEntry.Trash -> showPage(Screen.Trash)
                HomeEntry.Favourites -> {
                    toExplorer()
                    browser.openFavourites()
                }
                HomeEntry.Downloads -> {
                    toExplorer()
                    browser.open(File(browserState.primaryDir, "Download"))
                }
                else -> entry.typeFilter?.let {
                    toExplorer()
                    browser.openType(it)
                }
            }
        },
    )
    // The section tabs at the bottom of the screen, for a narrow window: a wide one keeps them in its fixed panel.
    val atBottom by settings.tabsAtBottom.collectAsStateWithLifecycle()
    val tabs = atBottom == true && !twoPane
    val libraryLinks = LibraryLinks(
        layout = browserState.homeLayout,
        inPanel = !tabs,
        onOpenLibrary = { showPage(if (it == HomeEntry.Gallery) Screen.Gallery else if (it == HomeEntry.Music) Screen.Music else Screen.ComicLibrary) },
        onExplorer = panelActions.onGoHome,
        onVault = { whenUnlocked { backStack.add(Screen.Vault) } },
        onSettings = { backStack.add(Screen.Settings) },
    )
    // Gallery, Music and Comics each have their own panel; a wide window keeps it beside the page instead of in the drawer.
    val library: (@Composable (close: () -> Unit) -> Unit)? = when (top) {
        is Screen.Gallery -> { close -> GalleryPanel(gallery, libraryLinks.closing(close), close) }
        is Screen.Music -> { close -> MusicPanel(music, libraryLinks.closing(close), close) }
        is Screen.ComicLibrary -> { close -> ComicPanel(comics, libraryLinks.closing(close), close) }
        else -> null
    }
    val galleryState by gallery.state.collectAsStateWithLifecycle()
    val musicState by music.state.collectAsStateWithLifecycle()
    val comicsState by comics.state.collectAsStateWithLifecycle()
    val selecting = when (top) {
        is Screen.Browser -> browserState.selecting
        is Screen.Gallery -> galleryState.selecting || galleryState.selectingFolders
        is Screen.Music -> musicState.selecting
        is Screen.ComicLibrary -> (comicsState as? ComicLibraryState.Content)?.selecting == true
        else -> false
    }
    val showTabs = tabs && (onBrowser || library != null) && !selecting && !WindowInsets.isImeVisible
    // Tapping the explorer's tab while in it goes to its home; coming from a library, it shows the explorer as it was left.
    val tabLinks = LibraryLinks(browserState.homeLayout, libraryLinks.onOpenLibrary, { if (onBrowser) panelActions.onGoHome() else toExplorer() })
    PhoneDrawer(
        sheet = library,
        state = browserState,
        actions = panelActions,
        available = (onPage && !(twoPane && library != null)) || (onBrowser && !twoPane),
        swipe = !onBrowser || (!browserState.selecting && !browserState.searchOpen),
        outsideExplorer = !onBrowser,
        currentEntry = when (top) {
            is Screen.Gallery -> HomeEntry.Gallery
            is Screen.Music -> HomeEntry.Music
            is Screen.ComicLibrary -> HomeEntry.Comics
            is Screen.Trash -> HomeEntry.Trash
            else -> null
        },
    ) {
    Column(Modifier.fillMaxSize()) {
    // With the tabs under it, a page no longer has to keep clear of the system's navigation bar: the tabs do.
    Box(Modifier.weight(1f).then(if (showTabs) Modifier.consumeWindowInsets(WindowInsets.navigationBars) else Modifier)) {
    NavDisplay(
        backStack = backStack,
        onBack = ::pop,
        transitionSpec = { Motion.forward(this) },
        popTransitionSpec = { Motion.backward(this) },
        predictivePopTransitionSpec = { Motion.backward(this) },
        entryProvider = entryProvider {
            entry<Screen.Browser> {
                BrowserScreen(
                    viewModel = browser,
                    onOpenMedia = { path -> backStack.add(Screen.Media(path, session = System.nanoTime())) },
                    onOpenPdf = { path -> backStack.add(Screen.PdfViewer(path)) },
                    onOpenComic = { path ->
                        val folder = (browserState.listing as? Listing.Content)?.entries.orEmpty().filter { it.type == FileType.Comic }
                        backStack.add(Screen.Comic(path, System.nanoTime(), comicsAfter(folder.map { it.path }, path)))
                    },
                    onOpenText = { path -> backStack.add(Screen.TextViewer(path)) },
                    onEditText = { path -> backStack.add(Screen.TextEdit(path)) },
                    onOpenHtml = { path -> backStack.add(Screen.HtmlViewer(path)) },
                    onOpenArchive = { path -> backStack.add(Screen.Archive(path)) },
                    // The queue is the audio of the list the file was tapped in, read now; the service keeps it after this screen goes.
                    onOpenAudio = { path ->
                        val shown = (browserState.listing as? Listing.Content)?.entries.orEmpty()
                        audioQueue(shown, path) { soloEntry(path) }?.let {
                            // The library, read in the background since the app opened, knows the real titles of the songs it lists.
                            player.start(it.copy(info = audioInfoOf(music.state.value.songs)))
                            backStack.add(Screen.Player)
                        }
                    },
                    miniPlayer = { pad -> MiniPlayer(player, padNavigationBar = pad, onOpen = { if (backStack.lastOrNull() != Screen.Player) backStack.add(Screen.Player) }) },
                    onOpenTrash = { backStack.add(Screen.Trash) },
                    onOpenRules = { backStack.add(Screen.Rules) },
                    onOpenTidy = { backStack.add(Screen.Tidy) },
                    onOpenVault = { whenUnlocked { backStack.add(Screen.Vault) } },
                    onMoveToVault = { paths -> whenUnlocked { vault.moveIn(paths) } },
                    onOpenExports = { backStack.add(Screen.Exports) },
                    onOpenDuplicates = { path -> backStack.add(Screen.Duplicates(path, System.nanoTime())) },
                    onOpenCleanup = { backStack.add(Screen.Cleanup) },
                    onOpenTerminal = { path -> backStack.add(Screen.Terminal(path, System.nanoTime())) },
                    onOpenFtp = { backStack.add(Screen.Ftp) },
                    onOpenSettings = { backStack.add(Screen.Settings) },
                    onOpenGallery = { backStack.add(Screen.Gallery) },
                    onOpenMusic = { backStack.add(Screen.Music) },
                    onOpenComicLibrary = { backStack.add(Screen.ComicLibrary) },
                    onOpenBatchRename = { backStack.add(Screen.BatchRename(browser.openBatchRename())) },
                )
            }
            entry<Screen.BatchRename> { key ->
                val entries = browser.batchRenameEntries(key.session)
                // The list is gone (the app was restarted): nothing to rename, back to the explorer.
                if (entries.isEmpty()) {
                    LaunchedEffect(key) { pop() }
                } else {
                    val batch: BatchRenameViewModel = viewModel(key = "batchrename:${key.session}", factory = viewModelFactory { initializer { newBatchRename(entries) } })
                    BatchRenameScreen(
                        viewModel = batch,
                        onClose = { changed ->
                            pop()
                            if (changed) {
                                browser.clearSelection()
                                browser.refresh()
                                gallery.refresh()
                            }
                        },
                    )
                }
            }
            entry<Screen.Gallery> {
                LibraryFrame(twoPane, { GalleryPanel(gallery, libraryLinks, close = {}) }) {
                    GalleryScreen(
                        paneWidth = if (twoPane) libraryPaneWidth() else 0.dp,
                        viewModel = gallery,
                        onOpenMedia = { path -> backStack.add(Screen.Media(path, fromGallery = true, session = System.nanoTime())) },
                        onBack = ::pop,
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
                            onBack = ::pop,
                        ),
                    )
                }
            }
            entry<Screen.Player> { PlayerScreen(controller = player, onEditTags = { path -> backStack.add(Screen.SongTagEdit(path, System.nanoTime())) }, onBack = ::pop, canEdit = { !vaultSession.holds(it) }) }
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
                        onBack = ::pop,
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
                    onBack = ::pop,
                )
            }
            entry<Screen.PdfViewer> { key -> if (vaultOpen || !vaultSession.holds(key.path)) PdfViewerScreen(path = key.path, onBack = ::pop) }
            entry<Screen.Comic> { key ->
                if (!vaultOpen && vaultSession.holds(key.path)) return@entry
                val comic: ComicViewModel = viewModel(key = "comic-${key.session}", factory = viewModelFactory { initializer { newComic(key.path) } })
                val next = key.following.firstOrNull()
                ComicScreen(
                    name = File(key.path).name,
                    viewModel = comic,
                    onBack = ::pop,
                    canRemovePages = !vaultSession.holds(key.path),
                    nextTitle = next?.let { path ->
                        val title = File(path).nameWithoutExtension
                        if ((comicsState as? ComicLibraryState.Content)?.shortTitles == true) shortTitle(title) else title
                    },
                    // In place of the one just read: Back still leads to where the first one was opened.
                    onNext = { next?.let { backStack[backStack.lastIndex] = Screen.Comic(it, System.nanoTime(), key.following.drop(1)) } },
                )
            }
            entry<Screen.TextViewer> { key ->
                TextViewerScreen(path = key.path, onEdit = { backStack.add(Screen.TextEdit(key.path, fromViewer = true)) }, onBack = ::pop)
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
                    onBack = ::pop,
                )
            }
            entry<Screen.HtmlViewer> { key ->
                val html: HtmlViewerViewModel = viewModel(factory = viewModelFactory { initializer { newHtmlViewer() } })
                HtmlViewerScreen(path = key.path, viewModel = html, onBack = ::pop)
            }
            entry<Screen.Archive> { key ->
                val archive: ArchiveViewModel = viewModel(key = key.path, factory = viewModelFactory { initializer { newArchive(key.path) } })
                ArchiveScreen(
                    name = File(key.path).name,
                    viewModel = archive,
                    onBack = ::pop,
                    onShowFolder = { path -> follow(AppLink.OpenFolder(path)) },
                )
            }
            entry<Screen.Vault> {
                VaultScreen(
                    viewModel = vault,
                    moving = browserState.progress != null,
                    openers = VaultOpeners(
                        media = { path -> backStack.add(Screen.Media(path, session = System.nanoTime())) },
                        comic = { path, following -> backStack.add(Screen.Comic(path, System.nanoTime(), following)) },
                        pdf = { path -> backStack.add(Screen.PdfViewer(path)) },
                    ),
                    onMove = browser::moveEach,
                    onBack = ::pop,
                )
            }
            entry<Screen.Tidy> {
                val vaultName = stringResource(R.string.vault_title)
                TidyScreen(
                    viewModel = tidy,
                    busy = browserState.progress != null,
                    // The explorer shows the progress and the result, like any paste.
                    onMove = { moves ->
                        val move = {
                            pop()
                            browser.moveEach(moves)
                        }
                        if (moves.values.any { vaultSession.holds(it.path) }) whenUnlocked(move) else move()
                    },
                    onBack = ::pop,
                    folderName = { path ->
                        when {
                            !vaultSession.holds(path) -> File(path).name
                            // Its folders are only named while it is open.
                            !vaultOpen -> vaultName
                            else -> vaultName + path.removePrefix(vaultSession.root.path)
                        }
                    },
                    onPickVault = { whenUnlocked { tidy.pick(TidyFolder.Vault) } },
                )
            }
            entry<Screen.Rules> {
                // Confirming a run goes back to the explorer, where the paste shows its banner and asks about clashes.
                RulesScreen(
                    viewModel = rules,
                    onRun = { paths, destination ->
                        pop()
                        browser.moveInto(paths, destination)
                    },
                    onBack = ::pop,
                )
            }
            entry<Screen.Settings> { SettingsScreen(onOpen = { backStack.add(Screen.SettingsSection(it)) }, onBack = ::pop) }
            entry<Screen.SettingsSection> { key ->
                SettingsPageScreen(
                    page = key.page,
                    viewModel = settings,
                    transfer = transfer,
                    onOpenSection = { backStack.add(Screen.SectionFolders(it.name)) },
                    onBack = ::pop,
                )
            }
            entry<Screen.SectionFolders> { key ->
                FolderSection.entries.firstOrNull { it.name == key.section }?.let { section ->
                    val chosen by vault.libraryFolders.collectAsStateWithLifecycle()
                    // Only the three libraries can show vault files; the file types list the storages.
                    val isLibrary = section == FolderSection.Gallery || section == FolderSection.Music || section == FolderSection.Comics
                    val vaultTitle = stringResource(R.string.vault_title)
                    SettingsSectionScreen(
                        section,
                        settings,
                        onBack = ::pop,
                        vault = if (!isLibrary) null else VaultFolders(
                            open = vaultOpen,
                            folders = chosen[section].orEmpty(),
                            label = { path -> vaultTitle + path.removePrefix(vaultSession.root.path) },
                            onAdd = { vault.addLibraryFolder(section) },
                            onUnlock = { whenUnlocked {} },
                            onRemove = { path -> vault.removeLibraryFolder(section, path) },
                        ),
                    )
                }
            }
            entry<Screen.Exports> {
                ExportsScreen(
                    viewModel = exports,
                    onBack = ::pop,
                    onOpenFile = { path -> follow(AppLink.OpenFile(path)) },
                    onOpenFolder = { path -> follow(AppLink.OpenFolder(path)) },
                )
            }
            entry<Screen.Ftp> {
                val context = LocalContext.current
                val scope = rememberCoroutineScope()
                FtpScreen(
                    state = ftp.state,
                    keepScreenOn = keepLit,
                    onKeepScreenOn = onFtpKeepScreenOn,
                    login = ftpLogin.login,
                    onStart = { readOnly, login ->
                        scope.launch {
                            // Saved first: the server reads it from there.
                            if (login != null) ftpLogin.save(login)
                            FtpService.start(context, readOnly)
                        }
                    },
                    onStop = { scope.launch { ftp.stop() } },
                    onBack = {
                        // Files may have come in or gone meanwhile.
                        browser.refresh()
                        pop()
                    },
                )
            }
            entry<Screen.Terminal> { key ->
                val terminal: TerminalViewModel = viewModel(
                    key = "terminal:${key.session}",
                    factory = viewModelFactory { initializer { newTerminal(key.path) } },
                )
                TerminalScreen(viewModel = terminal, onBack = ::pop)
            }
            entry<Screen.Duplicates> { key ->
                val duplicates: DuplicatesViewModel = viewModel(
                    key = "duplicates:${key.path}:${key.session}",
                    factory = viewModelFactory { initializer { newDuplicates(key.path) } },
                )
                // What went to the trash leaves the explorer's folder and the Gallery out of date: they are read again once the screen has closed.
                DisposableEffect(duplicates) {
                    onDispose {
                        if (duplicates.state.value.changed) {
                            browser.refresh()
                            gallery.refresh()
                        }
                    }
                }
                DuplicatesScreen(viewModel = duplicates, onBack = ::pop)
            }
            entry<Screen.Cleanup> {
                val cleanup: CleanupViewModel = viewModel(factory = viewModelFactory { initializer { newCleanup() } })
                // What went to the trash leaves the explorer's folder and the Gallery out of date: they are read again once the screen has closed.
                DisposableEffect(cleanup) {
                    onDispose {
                        if (cleanup.state.value.changed) {
                            browser.refresh()
                            gallery.refresh()
                        }
                    }
                }
                CleanupScreen(viewModel = cleanup, onBack = ::pop)
            }
            entry<Screen.Trash> { TrashScreen(viewModel = trash, onBack = ::pop) }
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
                    onBack = ::pop,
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
                    onClose = ::pop,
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
                    onClose = ::pop,
                    onDone = { outcome ->
                        editOutcomes.trySend(outcome)
                        // The folder and the Gallery hold a new file, or a changed one.
                        browser.refresh()
                        gallery.refresh()
                        pop()
                    },
                )
            }
        },
    )
    }
    if (showTabs) {
        Surface {
            SectionBar(
                tabLinks,
                current = when (top) {
                    is Screen.Gallery -> HomeEntry.Gallery
                    is Screen.Music -> HomeEntry.Music
                    is Screen.ComicLibrary -> HomeEntry.Comics
                    else -> null
                },
                modifier = Modifier.navigationBarsPadding(),
            )
        }
    }
    }
    }
}
