package com.sonson.zettaiexplorer

import com.sonson.zettaiexplorer.domain.StorageRoot
import com.sonson.zettaiexplorer.domain.FolderSection
import android.view.WindowManager
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import androidx.compose.ui.res.stringResource
import com.sonson.zettaiexplorer.ui.vault.VaultViewModel
import android.os.Environment
import com.sonson.zettaiexplorer.ui.tidy.TidyViewModel
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sonson.zettaiexplorer.ui.AppLink
import com.sonson.zettaiexplorer.ui.receive.ReceiveViewModel
import com.sonson.zettaiexplorer.ui.recents.RecentsViewModel
import com.sonson.zettaiexplorer.ui.tags.LocalOpenTagManager
import com.sonson.zettaiexplorer.ui.tags.ManageTagsViewModel
import com.sonson.zettaiexplorer.ui.tags.TagsViewModel
import com.sonson.zettaiexplorer.ui.AppRoot
import com.sonson.zettaiexplorer.ui.cleanup.CleanupViewModel
import com.sonson.zettaiexplorer.ui.duplicates.DuplicatesViewModel
import com.sonson.zettaiexplorer.ui.terminal.TerminalViewModel
import com.sonson.zettaiexplorer.ui.exports.ExportsViewModel
import com.sonson.zettaiexplorer.ui.archive.ArchiveViewModel
import com.sonson.zettaiexplorer.ui.viewer.comic.ComicViewModel
import com.sonson.zettaiexplorer.data.comic.readComicTags
import com.sonson.zettaiexplorer.ui.comics.ComicLibraryViewModel
import com.sonson.zettaiexplorer.ui.html.HtmlViewerViewModel
import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.ui.videoeditor.VideoEditorViewModel
import com.sonson.zettaiexplorer.ui.editor.ImageEditorViewModel
import com.sonson.zettaiexplorer.ui.audio.AudioLibraryViewModel
import com.sonson.zettaiexplorer.ui.audio.SongTagBatchViewModel
import com.sonson.zettaiexplorer.ui.batchrename.BatchRenameViewModel
import com.sonson.zettaiexplorer.ui.audio.SongTagEditViewModel
import com.sonson.zettaiexplorer.ui.text.TextEditViewModel
import com.sonson.zettaiexplorer.ui.gallery.GalleryViewModel
import com.sonson.zettaiexplorer.ui.browser.BrowseViewPrefs
import com.sonson.zettaiexplorer.ui.browser.BrowserViewModel
import com.sonson.zettaiexplorer.ui.home.HomeViewModel
import com.sonson.zettaiexplorer.ui.permission.PermissionGate
import com.sonson.zettaiexplorer.ui.theme.ZettaiExplorerTheme
import com.sonson.zettaiexplorer.ui.rules.RulesViewModel
import com.sonson.zettaiexplorer.ui.settings.SettingsViewModel
import com.sonson.zettaiexplorer.ui.trash.TrashViewModel
import com.sonson.zettaiexplorer.ui.viewer.media.MediaViewerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.receiveAsFlow
import java.io.File

/** Single Activity: only hosts the theme and the screens (think of it as the `index.html` of the app). */
class MainActivity : ComponentActivity() {
    /** The app was already open when a notification was tapped (the activity is `singleTop`, so the same one is reused). */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deliver(intent)
    }

    private fun deliver(intent: Intent?) {
        val container = (application as ZettaiExplorerApp).container
        val link = AppLink.from(intent?.getStringExtra(AppLink.ExtraTarget), intent?.getStringExtra(AppLink.ExtraPath))
        if (link != null) {
            container.links.trySend(link)
            return
        }
        if (intent?.action == Intent.ACTION_SEND || intent?.action == Intent.ACTION_SEND_MULTIPLE) {
            val shared = sharedLinks(intent)
            if (shared.isEmpty()) Toast.makeText(this, R.string.receive_nothing_shared, Toast.LENGTH_LONG).show() else container.links.trySend(AppLink.Receive(shared))
            return
        }
        // Another app asked to open a file: the real path when there is one, else a copy in the cache.
        val uri = intent?.takeIf { it.action == Intent.ACTION_VIEW }?.data ?: return
        lifecycleScope.launch {
            val path = container.incoming.resolve(uri)
            if (path != null) container.links.trySend(AppLink.View(path)) else Toast.makeText(this@MainActivity, R.string.incoming_unreadable, Toast.LENGTH_LONG).show()
        }
    }

    /** The links to the files another app shared; none when it only sent text. */
    @Suppress("DEPRECATION")
    private fun sharedLinks(intent: Intent): List<String> {
        val uris = if (intent.action == Intent.ACTION_SEND_MULTIPLE) {
            intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
        } else {
            listOfNotNull(intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java))
        }
        return uris.map { it.toString() }
    }

    private val vault get() = (application as ZettaiExplorerApp).container.vault

    override fun onStop() {
        super.onStop()
        // A rotation stops the activity too, without the app being left.
        if (!isChangingConfigurations) vault.left()
    }

    override fun onStart() {
        super.onStart()
        vault.returned()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // While the vault is open: no screenshot, and nothing readable in the recent apps.
        lifecycleScope.launch {
            vault.open.collect { open ->
                if (open) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
        enableEdgeToEdge()
        val container = (application as ZettaiExplorerApp).container
        // A launch from a notification carries where to go; a rotation does not deliver it twice.
        if (savedInstanceState == null) {
            deliver(intent)
            container.appScope.launch { container.incoming.clearOld() }
        }
        // Finds again a queue that kept playing while the app was away.
        container.player.connect()
        setContent {
            val settingsViewModel: SettingsViewModel = viewModel(
                factory = viewModelFactory { initializer { SettingsViewModel(container.settings, container.exclusions, container.sectionFolders, container.volumes, container.fileSource, container.appScope, Dispatchers.IO) } },
            )
            // Nothing is drawn until the stored choice is known, so the first frame is never in the wrong theme.
            val appearance by settingsViewModel.appearance.collectAsStateWithLifecycle()
            val chosen = appearance ?: return@setContent
            ZettaiExplorerTheme(chosen) {
              CompositionLocalProvider(LocalOpenTagManager provides { container.links.trySend(AppLink.ManageTags) }) {
                PermissionGate {
                    val viewModel: BrowserViewModel = viewModel(
                        factory = viewModelFactory {
                            initializer {
                                BrowserViewModel(
                                    container.fileSource,
                                    container.fileOperations,
                                    container.appScope,
                                    container.storageRoot,
                                    container.pasteRunner,
                                    container.operationTracker,
                                    container.volumes,
                                    container.favourites,
                                    container.tags,
                                    container.rules,
                                    container.exclusions,
                                    Dispatchers.IO,
                                    container.sectionFolders.folders,
                                    container.archiveRunner,
                                    container.archiveTracker,
                                    BrowseViewPrefs(
                                        container.settings.sortOrder,
                                        container.settings.gridView,
                                        container.settings::setSortOrder,
                                        container.settings::setGridView,
                                    ),
                                )
                            }
                        },
                    )
                    val homeViewModel: HomeViewModel = viewModel(
                        factory = viewModelFactory {
                            initializer { HomeViewModel(container.volumes, container.homeCounter, container.settings.homeLayout, Dispatchers.IO, container.storageRoot) }
                        },
                    )
                    val trashViewModel: TrashViewModel = viewModel(
                        factory = viewModelFactory {
                            initializer { TrashViewModel(container.fileOperations, container.appScope) }
                        },
                    )
                    val vaultTitle = stringResource(R.string.vault_title)
                    val vaultViewModel: VaultViewModel = viewModel(
                        factory = viewModelFactory {
                            initializer {
                                VaultViewModel(
                                    container.vault, container.vaultArchive, container.fileSource, container.fileOperations,
                                    container.volumes, vaultTitle, container.appScope, Dispatchers.IO, container.operationTracker.finished, container.sectionFolders,
                                    onErased = container.vaultLibrary::touch,
                                )
                            }
                        },
                    )
                    val tidyViewModel: TidyViewModel = viewModel(
                        factory = viewModelFactory {
                            initializer {
                                TidyViewModel(
                                    container.tidyRules, container.volumes, container.fileSource,
                                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).path,
                                    container.appScope, Dispatchers.IO, container.fileOperations::createFolder,
                                    vault = StorageRoot(container.vault.root.path, vaultTitle, primary = false),
                                )
                            }
                        },
                    )
                    val rulesViewModel: RulesViewModel = viewModel(
                        factory = viewModelFactory {
                            initializer {
                                RulesViewModel(
                                    container.rules,
                                    container.ruleRunner,
                                    container.volumes,
                                    container.operationTracker,
                                    container.appScope,
                                    Dispatchers.IO,
                                )
                            }
                        },
                    )
                    val galleryViewModel: GalleryViewModel = viewModel(
                        factory = viewModelFactory {
                            initializer {
                                GalleryViewModel(
                                    container.mediaIndex,
                                    container.exclusions,
                                    container.libraryFavourites,
                                    container.libraryTags,
                                    container.fileOperations,
                                    container.collections,
                                    container.volumes,
                                    container.fileSource,
                                    container.settings,
                                    container.appScope,
                                    Dispatchers.IO,
                                    sectionFolders = container.sectionFolders.folders,
                                    moved = container.operationTracker.finished,
                                    vaultFiles = container.vaultLibrary.files(FolderSection.Gallery),
                                    vaultOpen = container.vaultLibrary.isOpen,
                                    vaultAll = container.vaultLibrary.everything(),
                                )
                            }
                        },
                    )
                    val musicViewModel: AudioLibraryViewModel = viewModel(
                        factory = viewModelFactory {
                            initializer { AudioLibraryViewModel(container.audioIndex, container.sectionFolders, container.exclusions, Dispatchers.IO, vaultSongs = container.vaultLibrary.songs(), vaultOpen = container.vaultLibrary.isOpen, vaultAllSongs = container.vaultLibrary.allSongs()) }
                        },
                    )
                    val comicLibraryViewModel: ComicLibraryViewModel = viewModel(
                        factory = viewModelFactory {
                            initializer {
                                ComicLibraryViewModel(
                                    container.comicIndex, container.sectionFolders.folders, container.exclusions.paths,
                                    container.settings.comicSort, container.settings::setComicSort,
                                    container.settings.comicShortTitles, container.settings::setComicShortTitles, container.comicProgress.all,
                                    container.libraryTags.tagsByPath, container.tags::add, container.tags::remove,
                                    { readComicTags(it, Dispatchers.IO) }, Dispatchers.IO,
                                    vaultFiles = container.vaultLibrary.files(FolderSection.Comics),
                                    vaultOpen = container.vaultLibrary.isOpen,
                                    vaultAll = container.vaultLibrary.everything(),
                                    renameFile = container.fileOperations::rename,
                                    trashFiles = { paths -> container.fileOperations.delete(paths) },
                                    eraseFiles = { paths -> container.fileOperations.erase(paths); container.vaultLibrary.touch() },
                                    rescan = container.mediaIndex::rescan,
                                    inVault = container.vault::holds,
                                    collectionStore = container.comicCollections,
                                )
                            }
                        },
                    )
                    val exportsViewModel: ExportsViewModel = viewModel(
                        factory = viewModelFactory { initializer { ExportsViewModel(container.exportStore, container.videoStarter) } },
                    )
                    AppRoot(
                        browser = viewModel,
                        home = homeViewModel,
                        gallery = galleryViewModel,
                        music = musicViewModel,
                        comics = comicLibraryViewModel,
                        trash = trashViewModel,
                        rules = rulesViewModel,
                        tidy = tidyViewModel,
                        vault = vaultViewModel,
                        vaultSession = container.vault,
                        transfer = container.dataTransfer,
                        settings = settingsViewModel,
                        exports = exportsViewModel,
                        links = container.links.receiveAsFlow(),
                        newImageEditor = { path ->
                            ImageEditorViewModel(
                                path, container.imageEditor, container.fileOperations, container.mediaIndex, container.appScope,
                                container.forgetPictures,
                            )
                        },
                        newHtmlViewer = { HtmlViewerViewModel(container.settings, container.appScope) },
                        newComic = { path -> ComicViewModel(File(path), container.settings, container.comicProgress, remover = container.comicPageRemover, removalIsFinal = container.vault.holds(path)) },
                        newRecents = { RecentsViewModel(container.recents, Dispatchers.IO) },
                        newManageTags = { ManageTagsViewModel(container.tags, Dispatchers.IO) },
                        newTags = { TagsViewModel(container.tags, Dispatchers.IO) },
                        recents = container.recents,
                        newReceive = { uris ->
                            ReceiveViewModel(uris, container.incoming, container.volumes, container.fileSource, container.fileOperations, Dispatchers.IO, container.appScope)
                        },
                        newArchive = { path -> ArchiveViewModel(File(path), container.archiveRunner, container.archiveTracker) },
                        newTextEdit = { path -> TextEditViewModel(path, container.textEditor) },
                        newSongTagEdit ={ path -> SongTagEditViewModel(path, container.songTags, container.coverImage::prepare) },
                        newSongTagBatch = { paths -> SongTagBatchViewModel(paths, container.songTagBatch, container.coverImage::prepare) },
                        newBatchRename = { entries -> BatchRenameViewModel(entries, container.fileOperations, container.appScope, Dispatchers.IO) },
                        player = container.player,
                        ftp = container.ftpShare,
                        ftpLogin = container.ftpLogin,
                        ftpKeepScreenOn = container.settings.ftpKeepScreenOn,
                        onFtpKeepScreenOn = { keep -> container.appScope.launch { container.settings.setFtpKeepScreenOn(keep) } },
                        newDuplicates = { path ->
                            DuplicatesViewModel(File(path), container.duplicateFinder, container.fileOperations, container.exclusions, container.appScope)
                        },
                        newCleanup = {
                            CleanupViewModel(
                                container.fileSource, container.fileOperations, container.volumes, container.exclusions, container.appScope, Dispatchers.IO,
                                container.settings.cleanupLargeMb, container.settings::setCleanupLargeMb,
                            )
                        },
                        newTerminal = { path -> TerminalViewModel(container.shell, File(path)) },
                        newVideoEditor = { path ->
                            VideoEditorViewModel(path, { file -> container.mediaDetails.read(file, FileType.Video) }, container.videoStarter, container.videoStrip)
                        },
                        newMediaViewer = { entries ->
                            MediaViewerViewModel(
                                container.fileOperations, container.favourites, container.tags, container.appScope, container.frameGrabber, container.mediaIndex,
                                container.forgetPictures, container.mediaDetails, container.settings,
                            )
                                .also { it.open(entries) }
                        },
                    )
                }
              }
            }
        }
    }
}
