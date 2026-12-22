package com.sonson.zettaiexplorer.ui

import com.sonson.zettaiexplorer.data.ftp.FtpLoginStore
import com.sonson.zettaiexplorer.data.ftp.FtpState
import android.view.WindowManager
import com.sonson.zettaiexplorer.data.ftp.FtpShare
import android.widget.Toast
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.sonson.zettaiexplorer.R
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import coil3.SingletonImageLoader
import com.sonson.zettaiexplorer.data.vault.VaultSession
import com.sonson.zettaiexplorer.ui.vault.VaultViewModel
import com.sonson.zettaiexplorer.ui.vault.VaultPicker
import com.sonson.zettaiexplorer.ui.vault.unlockVault
import com.sonson.zettaiexplorer.ui.shortcut.lastOpenedTarget
import com.sonson.zettaiexplorer.ui.shortcut.nearestExistingFolder
import com.sonson.zettaiexplorer.ui.shortcut.publishLastOpened
import com.sonson.zettaiexplorer.ui.tidy.TidyViewModel
import com.sonson.zettaiexplorer.domain.comicsAfter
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
import com.sonson.zettaiexplorer.ui.library.LibraryLinks
import com.sonson.zettaiexplorer.ui.library.closing
import com.sonson.zettaiexplorer.ui.comics.ComicPanel
import com.sonson.zettaiexplorer.ui.audio.MusicPanel
import com.sonson.zettaiexplorer.ui.gallery.GalleryPanel
import com.sonson.zettaiexplorer.ui.viewer.media.MediaViewerViewModel
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.domain.fileTypeOf
import com.sonson.zettaiexplorer.domain.audioQueue
import com.sonson.zettaiexplorer.domain.audioInfoOf
import com.sonson.zettaiexplorer.ui.comics.ComicLibraryViewModel
import com.sonson.zettaiexplorer.ui.audio.AudioLibraryViewModel
import com.sonson.zettaiexplorer.ui.audio.SongTagBatchViewModel
import com.sonson.zettaiexplorer.ui.audio.SongTagEditViewModel
import com.sonson.zettaiexplorer.playback.PlayerController
import com.sonson.zettaiexplorer.ui.player.MiniPlayer
import com.sonson.zettaiexplorer.ui.cleanup.CleanupViewModel
import com.sonson.zettaiexplorer.ui.duplicates.DuplicatesViewModel
import com.sonson.zettaiexplorer.ui.terminal.TerminalViewModel
import com.sonson.zettaiexplorer.ui.archive.ArchiveViewModel
import com.sonson.zettaiexplorer.ui.text.TextEditViewModel
import com.sonson.zettaiexplorer.ui.html.HtmlViewerViewModel
import com.sonson.zettaiexplorer.ui.exports.ExportsViewModel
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigation3.ui.NavDisplay
import com.sonson.zettaiexplorer.data.backup.DataTransfer
import com.sonson.zettaiexplorer.data.video.doneIds
import com.sonson.zettaiexplorer.ui.browser.BrowserScreen
import com.sonson.zettaiexplorer.ui.browser.BrowserViewModel
import com.sonson.zettaiexplorer.ui.home.HomeActions
import com.sonson.zettaiexplorer.ui.home.HomeMenuActions
import com.sonson.zettaiexplorer.ui.home.HomePage
import com.sonson.zettaiexplorer.ui.home.ToolsPage
import com.sonson.zettaiexplorer.ui.home.HomeViewModel
import com.sonson.zettaiexplorer.ui.browser.Listing
import com.sonson.zettaiexplorer.ui.editor.EditOutcome
import com.sonson.zettaiexplorer.ui.editor.ImageEditorViewModel
import com.sonson.zettaiexplorer.ui.gallery.GalleryViewModel
import com.sonson.zettaiexplorer.ui.batchrename.BatchRenameScreen
import com.sonson.zettaiexplorer.ui.batchrename.BatchRenameViewModel
import com.sonson.zettaiexplorer.data.recents.RecentStore
import com.sonson.zettaiexplorer.domain.isRecordable
import com.sonson.zettaiexplorer.ui.receive.ReceiveViewModel
import com.sonson.zettaiexplorer.ui.recents.RecentsViewModel
import com.sonson.zettaiexplorer.ui.tags.ManageTagsViewModel
import com.sonson.zettaiexplorer.ui.tags.TagsViewModel
import com.sonson.zettaiexplorer.ui.settings.SettingsViewModel
import com.sonson.zettaiexplorer.ui.rules.RulesViewModel
import com.sonson.zettaiexplorer.ui.theme.Motion
import com.sonson.zettaiexplorer.ui.trash.TrashViewModel
import com.sonson.zettaiexplorer.ui.viewer.comic.ComicViewModel

/** The file at [path] as a one-item list for the viewer, or null when it is gone. */
internal fun soloEntry(path: String): FileEntry? {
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
    home: HomeViewModel,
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
    newReceive: (List<String>) -> ReceiveViewModel,
    newRecents: () -> RecentsViewModel,
    newManageTags: () -> ManageTagsViewModel,
    newTags: () -> TagsViewModel,
    recents: RecentStore,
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
    val backStack = rememberNavBackStack(Screen.Home)
    val appContext = LocalContext.current
    val resources = LocalResources.current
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
    // The home at the bottom is never removed: a second tap on a Back arrow while the page is still sliding out would empty the stack, which NavDisplay refuses (crash).
    fun pop() {
        if (backStack.size > 1 && backStack.removeLastOrNull() == Screen.Trash) browser.refresh()
    }

    // The explorer, closing every page above it (it is pushed on the home when it is not on the stack); what the trash restored shows when it closes.
    fun toExplorer() {
        var left = false
        while (backStack.size > 1 && backStack.lastOrNull() != Screen.Browser) if (backStack.removeLastOrNull() == Screen.Trash) left = true
        if (backStack.lastOrNull() != Screen.Browser) backStack.add(Screen.Browser)
        if (left) browser.refresh()
    }

    // The home page, closing every page above it.
    fun toHome() {
        var left = false
        while (backStack.size > 1) if (backStack.removeLastOrNull() == Screen.Trash) left = true
        if (left) browser.refresh()
    }

    // A link (a pinned shortcut, a notification, a recent) whose target is gone says so and shows the nearest folder that is left.
    fun showWhereItWas(path: String) {
        Toast.makeText(appContext, resources.getString(R.string.link_missing, File(path).name.ifBlank { path }), Toast.LENGTH_LONG).show()
        nearestExistingFolder(path)?.let {
            browser.open(it)
            toExplorer()
        }
    }

    // A notification or the list of exports sends the app to a file, a folder, or the list.
    fun follow(link: AppLink) {
        when (link) {
            AppLink.Exports -> if (backStack.lastOrNull() != Screen.Exports) backStack.add(Screen.Exports)
            // Nothing to show once the queue was closed: the app then just opens where it was.
            AppLink.Player -> if (player.state.value.active && backStack.lastOrNull() != Screen.Player) backStack.add(Screen.Player)
            is AppLink.OpenFile -> if (File(link.path).isFile) backStack.add(Screen.Media(link.path, solo = true, session = System.nanoTime()))
            AppLink.Ftp -> if (backStack.lastOrNull() != Screen.Ftp) backStack.add(Screen.Ftp)
            AppLink.Recents -> if (backStack.lastOrNull() != Screen.Recents) backStack.add(Screen.Recents)
            AppLink.Comics -> if (backStack.lastOrNull() != Screen.ComicLibrary) backStack.add(Screen.ComicLibrary)
            AppLink.Music -> if (backStack.lastOrNull() != Screen.Music) backStack.add(Screen.Music)
            AppLink.Gallery -> if (backStack.lastOrNull() != Screen.Gallery) backStack.add(Screen.Gallery)
            AppLink.ManageTags -> if (backStack.lastOrNull() != Screen.ManageTags) backStack.add(Screen.ManageTags)
            is AppLink.Receive -> backStack.add(Screen.Receive(link.uris, System.nanoTime()))
            is AppLink.View -> {
                val screen = screenForFile(link.path, System.nanoTime())
                when {
                    screen != null -> backStack.add(screen)
                    !File(link.path).exists() -> showWhereItWas(link.path)
                    else -> Toast.makeText(appContext, R.string.incoming_cannot_open, Toast.LENGTH_LONG).show()
                }
            }
            is AppLink.OpenFolder -> {
                val folder = File(link.path)
                if (folder.isDirectory) {
                    browser.open(folder)
                    toExplorer()
                } else {
                    showWhereItWas(link.path)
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
    // A file shown by a viewer is noted for the Recents page (never one from the vault, and only the file opened, not those swiped to).
    val shownFile = when (top) {
        is Screen.Media -> top.path
        is Screen.PdfViewer -> top.path
        is Screen.Comic -> top.path
        is Screen.TextViewer -> top.path
        is Screen.HtmlViewer -> top.path
        is Screen.Archive -> top.path
        else -> null
    }
    LaunchedEffect(shownFile) {
        if (shownFile != null && isRecordable(shownFile) && !vaultSession.holds(shownFile)) {
            recents.record(shownFile)
            // The page or comic just opened is the launcher's "continue" shortcut.
            lastOpenedTarget(shownFile, inVault = false)?.let { publishLastOpened(appContext, it) }
        }
    }
    val twoPane = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() } >= TwoPaneMinWidthDp.dp
    val onPage = top is Screen.Results || top is Screen.Gallery || top is Screen.Music || top is Screen.ComicLibrary || top is Screen.Trash || top is Screen.Recents || top is Screen.Tags || top is Screen.Tools || top is Screen.Settings ||
        top is Screen.Exports || top is Screen.Rules || top is Screen.Tidy || top is Screen.Duplicates || top is Screen.Cleanup
    val onBrowser = top is Screen.Browser
    val onHome = top is Screen.Home
    val onResults = top is Screen.Results
    val homeState by home.state.collectAsStateWithLifecycle()
    // The tiles' counts are made again each time the page is shown and when the app comes back to the front.
    LaunchedEffect(onHome) { if (onHome) home.refresh() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { if (onHome) home.refresh() }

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
                // Files shared to the app were on their way to the vault: the page that asked is done.
                if (top is Screen.Receive) pop()
            }
        }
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
    )
    // What a tile of the home page opens (also the libraries' own links).
    fun openEntry(entry: HomeEntry) {
        when (entry) {
            HomeEntry.Gallery -> showPage(Screen.Gallery)
            HomeEntry.Music -> showPage(Screen.Music)
            HomeEntry.Comics -> showPage(Screen.ComicLibrary)
            HomeEntry.Trash -> showPage(Screen.Trash)
            HomeEntry.Recents -> showPage(Screen.Recents)
            HomeEntry.Tags -> showPage(Screen.Tags)
            HomeEntry.Tools -> showPage(Screen.Tools)
            HomeEntry.Favourites -> {
                browser.openFavourites()
                backStack.add(Screen.Results)
            }
            HomeEntry.Downloads -> {
                toExplorer()
                browser.open(File(browserState.primaryDir, "Download"))
            }
            else -> entry.typeFilter?.let {
                browser.openType(it)
                backStack.add(Screen.Results)
            }
        }
    }
    val libraryLinks = LibraryLinks(
        layout = homeState.layout,
        onOpenLibrary = { showPage(if (it == HomeEntry.Gallery) Screen.Gallery else if (it == HomeEntry.Music) Screen.Music else Screen.ComicLibrary) },
        onExplorer = ::toExplorer,
        onHome = ::toHome,
        // In a library a locked vault is only unlocked (its "Vault only" switch then appears); once open, the row leads to the vault page.
        onVault = { if (vaultOpen) backStack.add(Screen.Vault) else whenUnlocked {} },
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
        is Screen.Browser, is Screen.Results -> browserState.selecting
        is Screen.Gallery -> galleryState.selecting || galleryState.selectingFolders
        is Screen.Music -> musicState.selecting
        is Screen.ComicLibrary -> (comicsState as? ComicLibraryState.Content)?.selecting == true
        else -> false
    }
    // The sections are switched by the tabs at the bottom of the screen, on every window size; no panel holds them.
    val showTabs = (onHome || onBrowser || onResults || library != null) && !selecting && !WindowInsets.isImeVisible
    val tabLinks = libraryLinks
    val nav = AppNav(
        backStack = backStack, pop = ::pop, follow = ::follow, whenUnlocked = ::whenUnlocked,
        browser = browser, gallery = gallery, music = music, comics = comics, trash = trash, rules = rules, tidy = tidy,
        vault = vault, vaultSession = vaultSession, transfer = transfer, settings = settings, exports = exports,
        player = player, ftp = ftp, ftpLogin = ftpLogin, keepLit = keepLit, onFtpKeepScreenOn = onFtpKeepScreenOn,
        newMediaViewer = newMediaViewer, newImageEditor = newImageEditor, newVideoEditor = newVideoEditor,
        newDuplicates = newDuplicates, newCleanup = newCleanup, newTerminal = newTerminal, newHtmlViewer = newHtmlViewer,
        newArchive = newArchive, newComic = newComic, newReceive = newReceive, newRecents = newRecents, newManageTags = newManageTags, newTags = newTags, newTextEdit = newTextEdit, newSongTagEdit = newSongTagEdit,
        newSongTagBatch = newSongTagBatch,
        twoPane = twoPane, libraryLinks = libraryLinks, browserState = browserState, comicsState = comicsState,
        vaultState = vaultState, vaultOpen = vaultOpen, context = context, editOutcomes = editOutcomes,
    )
    PhoneDrawer(
        sheet = library,
        state = browserState,
        actions = panelActions,
        // Only a library has a panel on a page; the explorer's tree is for the explorer on a narrow window; the home has none.
        available = (library != null && !twoPane) || (onBrowser && !twoPane),
        swipe = !onBrowser || (!browserState.selecting && !browserState.searchOpen),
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
            val tools = HomeMenuActions(
                onRefresh = { home.refresh() },
                onOpenCleanup = { backStack.add(Screen.Cleanup) },
                onOpenVault = { whenUnlocked { backStack.add(Screen.Vault) } },
                onOpenTidy = { backStack.add(Screen.Tidy) },
                onOpenRules = { backStack.add(Screen.Rules) },
                onOpenTerminal = { backStack.add(Screen.Terminal(homeState.roots.firstOrNull()?.path ?: browserState.root.path, System.nanoTime())) },
                onOpenFtp = { backStack.add(Screen.Ftp) },
                onOpenExports = { backStack.add(Screen.Exports) },
                onOpenTrash = { backStack.add(Screen.Trash) },
                onOpenSettings = { backStack.add(Screen.Settings) },
            )
            entry<Screen.Tools> { ToolsPage(tools, onBack = ::pop) }
            entry<Screen.Home> {
                HomePage(
                    viewModel = home,
                    actions = HomeActions(
                        onOpenEntry = ::openEntry,
                        onOpenVolume = panelActions.onNavigate,
                        onSearch = {
                            toExplorer()
                            browser.searchFromHome()
                        },
                    ),
                    menu = tools,
                    miniPlayer = { pad -> MiniPlayer(player, padNavigationBar = pad, onOpen = { if (backStack.lastOrNull() != Screen.Player) backStack.add(Screen.Player) }) },
                )
            }
            // The explorer and a results page (a type, the Favourites) are the same screen over the same ViewModel; the page has no folder tabs or tree.
            val explorerPage: @Composable (results: Boolean) -> Unit = { results ->
                BrowserScreen(
                    viewModel = browser,
                    onBack = ::pop,
                    resultsOnly = results,
                    onFolderShown = ::toExplorer,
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
                    onOpenBatchRename = { backStack.add(Screen.BatchRename(browser.openBatchRename())) },
                    inVault = vaultSession::holds,
                )
            }
            entry<Screen.Browser> { explorerPage(false) }
            entry<Screen.Results> {
                // A restored stack has no view to show (the ViewModel was lost); leaving the page puts the explorer's tab back on its folders.
                LaunchedEffect(Unit) { browser.state.value.let { if (!it.inTypeView && !it.favouritesView) pop() } }
                DisposableEffect(Unit) { onDispose { browser.leaveResults() } }
                explorerPage(true)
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
                                comics.clearSelection()
                                comics.refresh()
                            }
                        },
                    )
                }
            }
            libraryEntries(nav)
            toolEntries(nav)
            viewerEntries(nav)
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
                // A results page is a branch of the home (it was opened from a tile), so the Home tab stays lit.
                atHome = onHome || onResults,
                modifier = Modifier.navigationBarsPadding(),
            )
        }
    }
    }
    }
}
