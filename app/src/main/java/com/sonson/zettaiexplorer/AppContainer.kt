package com.sonson.zettaiexplorer

import com.sonson.zettaiexplorer.data.ftp.FtpLoginStore
import kotlinx.coroutines.flow.first
import com.sonson.zettaiexplorer.data.ftp.FtpShare
import com.sonson.zettaiexplorer.data.ftp.FtpVolume
import com.sonson.zettaiexplorer.data.ftp.lanAddress
import com.sonson.zettaiexplorer.data.vault.VaultLibrary
import android.os.SystemClock
import com.sonson.zettaiexplorer.data.vault.VaultSession
import com.sonson.zettaiexplorer.data.vault.VaultArchive
import com.sonson.zettaiexplorer.data.tidy.TidyRuleStore
import android.app.Application
import android.content.Context
import android.os.Environment
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.gif.AnimatedImageDecoder
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import coil3.video.VideoFrameDecoder
import com.sonson.zettaiexplorer.data.audio.AudioArtFetcher
import com.sonson.zettaiexplorer.data.audio.AudioArtKeyer
import com.sonson.zettaiexplorer.data.audio.AudioIndex
import com.sonson.zettaiexplorer.data.audio.CoverImage
import com.sonson.zettaiexplorer.data.audio.JaudiotaggerTagEditor
import com.sonson.zettaiexplorer.data.audio.MediaStoreAudioIndex
import com.sonson.zettaiexplorer.data.audio.SongTagBatch
import com.sonson.zettaiexplorer.data.audio.SongTagUpdater
import com.sonson.zettaiexplorer.data.backup.BackupStore
import com.sonson.zettaiexplorer.data.backup.DataTransfer
import com.sonson.zettaiexplorer.data.collections.CollectionStore
import com.sonson.zettaiexplorer.data.comic.ComicCollectionStore
import com.sonson.zettaiexplorer.data.comic.ComicCoverFetcher
import com.sonson.zettaiexplorer.data.comic.ComicCoverKeyer
import com.sonson.zettaiexplorer.data.comic.ComicIndex
import com.sonson.zettaiexplorer.data.comic.ComicProgressStore
import com.sonson.zettaiexplorer.data.comic.MediaStoreComicIndex
import com.sonson.zettaiexplorer.data.exclusions.ExclusionStore
import com.sonson.zettaiexplorer.data.gallery.MediaIndex
import com.sonson.zettaiexplorer.data.home.HomeCounter
import com.sonson.zettaiexplorer.data.home.MediaStoreFilePathIndex
import com.sonson.zettaiexplorer.data.images.ImageBatchProcessor
import com.sonson.zettaiexplorer.data.images.ImageEditor
import com.sonson.zettaiexplorer.data.images.MediaDetailsReader
import com.sonson.zettaiexplorer.data.files.DuplicateFinder
import com.sonson.zettaiexplorer.data.video.FrameGrabber
import com.sonson.zettaiexplorer.data.video.MediaVideoStrip
import com.sonson.zettaiexplorer.data.video.VideoStrip
import com.sonson.zettaiexplorer.data.video.GifExporter
import com.sonson.zettaiexplorer.data.video.ExportStore
import com.sonson.zettaiexplorer.data.video.VideoExportFinalizer
import com.sonson.zettaiexplorer.playback.PlayerController
import com.sonson.zettaiexplorer.ui.AppLink
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.sync.Mutex
import com.sonson.zettaiexplorer.data.video.VideoExportStarter
import com.sonson.zettaiexplorer.data.video.VideoExporter
import com.sonson.zettaiexplorer.work.WorkVideoExporter
import com.sonson.zettaiexplorer.data.gallery.MediaStoreIndex
import com.sonson.zettaiexplorer.data.favourites.AppDatabase
import com.sonson.zettaiexplorer.data.favourites.Migration6To7
import com.sonson.zettaiexplorer.data.sections.SectionFolderStore
import com.sonson.zettaiexplorer.data.favourites.FavouriteStore
import com.sonson.zettaiexplorer.data.rules.RuleRunner
import com.sonson.zettaiexplorer.data.rules.RuleStore
import com.sonson.zettaiexplorer.data.settings.SettingsStore
import com.sonson.zettaiexplorer.data.tags.TagStore
import com.sonson.zettaiexplorer.data.files.FileOperations
import com.sonson.zettaiexplorer.data.files.FileSource
import com.sonson.zettaiexplorer.data.files.OperationTracker
import com.sonson.zettaiexplorer.data.files.PasteExecutor
import com.sonson.zettaiexplorer.data.files.PasteJobStore
import com.sonson.zettaiexplorer.data.files.PasteRunner
import com.sonson.zettaiexplorer.data.files.AndroidVolumeSource
import com.sonson.zettaiexplorer.data.files.VolumeSource
import com.sonson.zettaiexplorer.data.files.VolumeTrash
import com.sonson.zettaiexplorer.domain.trashCutoff
import com.sonson.zettaiexplorer.work.WorkPasteRunner
import com.sonson.zettaiexplorer.work.WorkArchiveRunner
import com.sonson.zettaiexplorer.data.archive.ArchiveExecutor
import com.sonson.zettaiexplorer.data.archive.ArchiveJobStore
import com.sonson.zettaiexplorer.data.archive.ArchiveRunner
import com.sonson.zettaiexplorer.data.archive.ArchiveTracker
import kotlinx.coroutines.CoroutineScope
import com.sonson.zettaiexplorer.data.terminal.AndroidShell
import com.sonson.zettaiexplorer.data.terminal.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

/** Manual dependency container (no DI framework at tier T1). */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val storageRoot: File get() = Environment.getExternalStorageDirectory()
    val fileSource = FileSource(Dispatchers.IO)

    /** Outlives screens and ViewModels: file operations started from the UI keep running if the screen goes away. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Internal storage plus every mounted SD card or USB drive; asked each time, so a plugged card is seen. */
    val volumes: VolumeSource = AndroidVolumeSource(context)

    // One hidden ".trash" folder at the root of each volume: trashing stays a rename on the file's own volume.
    val trash = VolumeTrash(roots = { volumes.roots().map { it.dir }.ifEmpty { listOf(storageRoot) } })

    // The app's only database (favourites for now); the file system stays the truth for the files themselves.
    private val database = Room.databaseBuilder(context, AppDatabase::class.java, "zettai.db")
        .setDriver(BundledSQLiteDriver())
        .addMigrations(Migration6To7)
        .build()
    /** The private vault: a folder of the app's own storage, closed until the user proves who they are. */
    val vault = VaultSession(File(context.filesDir, "vault"), appScope, SystemClock::elapsedRealtime)
    val favourites = FavouriteStore(database.favourites(), hidden = vault::holds)
    val tags = TagStore(database.tags(), vault::holds)
    val rules = RuleStore(database.sortRules())
    val exclusions = ExclusionStore(database.excluded())
    val collections = CollectionStore(database.collections())
    val comicCollections = ComicCollectionStore(database.comicCollections())
    val sectionFolders = SectionFolderStore(database.sectionFolders(), vault::holds)
    val comicProgress = ComicProgressStore(database.comicProgress())

    /** The files opened lately (the Recents page); not part of the data export. */
    val recents = com.sonson.zettaiexplorer.data.recents.RecentStore(database.recents())
    val tidyRules = TidyRuleStore(database.tidyRules())
    val vaultArchive = VaultArchive(vault.root, database.backup(), Dispatchers.IO)
    val ruleRunner = RuleRunner(fileSource, tags, exclusions)
    val settings = SettingsStore(PreferenceDataStoreFactory.create(scope = appScope) { File(context.filesDir, "datastore/settings.preferences_pb") })
    val dataTransfer = DataTransfer(BackupStore(database.backup(), hidden = vault::holds), Dispatchers.IO)
    val mediaIndex: MediaIndex = MediaStoreIndex(context, Dispatchers.IO)
    val audioIndex: AudioIndex = MediaStoreAudioIndex(context, Dispatchers.IO)
    val comicIndex: ComicIndex = MediaStoreComicIndex(context, Dispatchers.IO)
    val imageEditor = ImageEditor(Dispatchers.IO)
    val mediaDetails = MediaDetailsReader(Dispatchers.IO)
    val frameGrabber = FrameGrabber(Dispatchers.IO)
    val videoStrip: VideoStrip = MediaVideoStrip(Dispatchers.IO)
    /** The terminal page's shell: HOME and TMPDIR in the app's private folders, so a command has somewhere to write. */
    val shell: Shell = AndroidShell(Dispatchers.IO, mapOf("HOME" to context.filesDir.path, "TMPDIR" to context.cacheDir.path))
    val duplicateFinder = DuplicateFinder(Dispatchers.IO)
    val videoExporter = VideoExporter(appContext)
    val gifExporter = GifExporter(Dispatchers.IO)
    val exportStore = ExportStore(File(appContext.filesDir, "exports.json"))
    val videoStarter: VideoExportStarter = WorkVideoExporter(appContext, exportStore)

    /** One export is made at a time: the works wait for each other on this lock. */
    val exportLock = Mutex()

    /** The audio player's remote control; talks to the playback service. */
    val player = PlayerController(appContext)

    /** What the libraries see of the vault, and their tags and stars, which include its files while it is open. */
    private val closed = { path: String -> !vault.open.value && vault.holds(path) }
    val libraryTags = TagStore(database.tags(), closed, vault.open)
    val libraryFavourites = FavouriteStore(database.favourites(), closed, vault.open)

    /** Where notifications and the list of exports send the app; read by the navigation once the screens are up. */
    val links = Channel<AppLink>(Channel.BUFFERED)

    /**
     * Thumbnails and pictures are cached in memory under the file's path and the size drawn, not its date: once the app rewrites a picture
     * in place, the cache is emptied so every screen loads the new pixels.
     */
    val forgetPictures: () -> Unit = { SingletonImageLoader.get(appContext).memoryCache?.clear() }

    val fileOperations = FileOperations(Dispatchers.IO, trash, onMoved = { from, to ->
        favourites.moved(from, to)
        tags.moved(from, to)
        exclusions.moved(from, to)
        collections.moved(from, to)
        comicCollections.moved(from, to)
        sectionFolders.moved(from, to)
        comicProgress.moved(from, to)
        recents.moved(from, to)
        tidyRules.moved(from, to)
    })

    /** Rewrites a plain text file safely (working copy, check, swap; the old file goes to the trash). */
    /** Takes pages out of a comic (rewrite aside, check, swap; the old file goes to the trash), then tells the media index. */
    val comicPageRemover = com.sonson.zettaiexplorer.data.comic.ComicPageRemover(Dispatchers.IO, fileOperations) { path ->
        // A vault comic lies in the app's private storage: the media index does not know it.
        if (com.sonson.zettaiexplorer.domain.isInsideStorage(path)) mediaIndex.rescan(listOf(path))
        forgetPictures()
    }

    /** Brings what other apps hand over (a link to open, files shared to the app) to files the app can use. */
    val incoming = com.sonson.zettaiexplorer.data.incoming.IncomingFiles(appContext, Dispatchers.IO)

    val textEditor = com.sonson.zettaiexplorer.data.text.TextFileEditor(Dispatchers.IO, fileOperations)

    /** Rewrites a song's own tags safely (copy, write, check, then swap; the old file goes to the trash). The library behind it sits in [JaudiotaggerTagEditor]. */
    val songTags = SongTagUpdater(Dispatchers.IO, JaudiotaggerTagEditor(Dispatchers.IO), fileOperations) { mediaIndex.rescan(listOf(it)) }

    val songTagBatch = SongTagBatch(songTags)

    /** The counts on the home page's tiles. */
    val homeCounter = HomeCounter(
        filePaths = MediaStoreFilePathIndex(appContext, Dispatchers.IO),
        media = mediaIndex,
        audio = audioIndex,
        comics = comicIndex,
        exclusions = exclusions,
        sectionFolders = sectionFolders,
        favourites = favourites,
        recents = recents,
        tags = tags,
        volumes = volumes,
        trash = { fileOperations.listTrash().let { items -> items.size to items.sumOf { it.sizeBytes } } },
        downloadsDir = File(storageRoot, "Download").path,
        dispatcher = Dispatchers.IO,
    )
    val coverImage = CoverImage(appContext, Dispatchers.IO)

    val ftpLogin = FtpLoginStore(settings, Dispatchers.IO)

    /** File transfer with a computer over the local network; off until started from its page. */
    val ftpShare = FtpShare(
        login = { ftpLogin.login.first() },
        operations = fileOperations,
        volumes = { volumes.roots().map { FtpVolume(it.label ?: appContext.getString(R.string.storage_root), it.dir) } },
        address = { lanAddress(appContext) },
        scope = appScope,
        io = Dispatchers.IO,
        clock = SystemClock::elapsedRealtime,
        onChanged = { paths ->
            appScope.launch {
                mediaIndex.rescan(paths)
                forgetPictures()
            }
        },
    )

    val videoFinalizer = VideoExportFinalizer(fileOperations, mediaIndex, forgetPictures)

    // Background copy/move: the job is stored in the app's private files, run by WorkManager, reported through the tracker.
    val operationTracker = OperationTracker()
    val vaultLibrary = VaultLibrary(vault, sectionFolders.vaultFolders, operationTracker.finished, Dispatchers.IO)

    init {
        // The player is driven from the main thread.
        appScope.launch(Dispatchers.Main.immediate) { vault.open.collect { open -> if (!open) player.removeIf(vault::holds) } }
    }
    val pasteJobStore = PasteJobStore(File(context.filesDir, "jobs"))
    val pasteExecutor = PasteExecutor(fileOperations, pasteJobStore, operationTracker)
    val pasteRunner: PasteRunner = WorkPasteRunner(context, pasteJobStore, operationTracker)

    // Background extraction and zip: same idea, its own tracker (one archive job at a time, next to the paste).
    val archiveTracker = ArchiveTracker()
    val archiveJobStore = ArchiveJobStore(File(context.filesDir, "archive-jobs"))
    val archiveExecutor = ArchiveExecutor(archiveJobStore, archiveTracker, images = ImageBatchProcessor(imageEditor))
    val archiveRunner: ArchiveRunner = WorkArchiveRunner(context, archiveJobStore, archiveTracker)
}

class ZettaiExplorerApp : Application(), SingletonImageLoader.Factory {
    // Created in onCreate: it needs the application context (files dir, WorkManager).
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Retention: items trashed more than TrashRetentionDays ago are deleted for good at each launch. Does nothing
        // while all-files access is not granted (the trash cannot be read).
        container.appScope.launch {
            container.fileOperations.purgeTrash(trashCutoff(System.currentTimeMillis()))
        }
    }

    // Thumbnails and the viewer share one loader: animated GIF/WebP (ImageDecoder, API 28+, so always on minSdk 34)
    // and a first-frame decoder for videos.
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                add(AnimatedImageDecoder.Factory())
                add(VideoFrameDecoder.Factory())
                // The pictures of albums, for the music library.
                add(ComicCoverKeyer())
                add(ComicCoverFetcher.Factory(context))
                add(AudioArtKeyer())
                add(AudioArtFetcher.Factory(context))
            }
            .build()
}
