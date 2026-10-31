# Architecture — code map
Updated whenever a structural element is added, moved or removed. Principles live in CLAUDE.md.
Status: phase 1 implemented (explorer, viewers, file operations, trash, background paste); phases 2 to 4 planned.

## Layout (single module `app`, package `com.sonson.zettaiexplorer`)
- `MainActivity` — single Activity: edge-to-edge, theme, `PermissionGate`, creates `BrowserViewModel` via a factory,
  hosts `AppRoot`.
- `AppContainer` / `ZettaiExplorerApp` — manual dependency container (no DI framework) held by the `Application`; `ZettaiExplorerApp`
  also provides the shared Coil `ImageLoader` (animated GIF/WebP decoder, video-frame decoder).
- `ui/AppRoot` — Navigation 3: `Screen` keys (`Browser`, `Media(path)`, `PdfViewer(path)`, `Trash`, `Rules`, `Settings`) on a `rememberNavBackStack` (serializable keys, saved with the activity) back
  stack, `NavDisplay` + `entryProvider`.
- `data/pdf/PdfDocument` — wraps the platform `PdfRenderer`: one lock around every access (the renderer allows one
  open page and is not thread-safe), `render(index, widthPx)` returns a white-backed bitmap, `close()` is idempotent.
  `domain/PdfLayout` holds the pure sizing rules (render width clamp, scaled page height).
- `ui/viewer/pdf/PdfViewerScreen` — opens the document off the main thread, `LazyColumn` of pages each rendered on
  demand at the screen width (max 2000 px), closes the document when the screen leaves composition.
- `ui/viewer/media/` — the one viewer for images, GIFs and videos. `MediaViewerScreen` (a `HorizontalPager` over `MediaViewerState.entries`;
  top bar, then at the bottom the video controls and the action bar; fades with `Motion`), `MediaViewerViewModel` (its own copy of the
  explorer's media, in list order; favourite, tags, rename, delete (asked first), `changed` so `AppRoot` reloads the explorer when the viewer
  closes), `MediaPlayerState` / `rememberMediaPlayer` (one ExoPlayer for the whole screen, loaded when a video page settles, emptied in front
  of an image, paused on `ON_STOP`, position and play state kept across rotation), `VideoPage` (first frame under a `PlayerSurface` on a
  texture view so it fades and slides with the screen; double tap skips 10 s), `VideoControls`, `SkipFlashOverlay`. `ui/viewer/image/ZoomableImage`
  (pinch and double-tap zoom, pan only while zoomed; the arithmetic in `ZoomMath`) draws the images. `domain/formatDuration` formats the times.
- `domain/` — pure Kotlin: `FileEntry`, `FileType`, `fileTypeOf` (by extension), `SortKey`/`SortOrder`/`sortedWith`
  (folders first, name tie-break).
- `data/files/FileOperations` — the only code that mutates user files: `paste(Clipboard, destination, askConflict)`,
  `delete`, `restore`, `rename(path, newName)` (same folder, never overwrites, returns `RenameResult`). Rules: never lose data, never overwrite silently, never leave a truncated file under its final
  name. `FileTree` (internal) holds `copyTree` (via ".part" files), `moveTree` (rename, else copy + verify + delete)
  and size/count verification; `moveTree` and `FileOperations` take an injectable same-volume rename so tests can force
  the cross-volume path. `TrashStore` keeps trashed items under `<root>/.trash/<id>/` with `origin.txt`
  (id = trash time in ms + counter) and offers `list`, `restore`, `deleteForever` (refuses ids leaving the trash
  folder), `empty` and `purgeOlderThan` (also removes interrupted-trash leftovers). `domain/TrashPolicy` holds the
  30-day retention and `trashCutoff`.
- `domain/FileNaming` (`uniqueName`), `domain/FileNameRules` (`checkName`, `NameProblem`: the disk-free rename rules),
  `domain/MimeTypes` (`commonMimeType` for multi-file shares), `domain/PathRules` (`canPasteInto`, using `File` segment comparisons).
- `domain/SearchQuery` (words, ignoring case and accents). `FileSource.scan(roots, filter, showHidden, query)` finds files by
  type, by name, or both (a name search also returns matching folders). The ViewModel (`BrowserState.searchOpen`, `query`,
  `searchActive`, `inResults`) scans the folder being browsed for a name search, every volume for a type view, after a 250 ms
  wait that a new keystroke cancels; `SearchTopBar` in `BrowserTopBar` holds the field.
- `domain/StorageRoot` (a mounted volume: path, label, primary) and `volumeOf` (which volume holds a file).
  `data/files/VolumeSource` (mounted volumes) with `AndroidVolumeSource` (`StorageManager`, mounted volumes only, primary
  first). `data/files/VolumeTrash` = one `TrashStore` per volume root (`<root>/.trash`), routing by the file's volume, with
  ids shared across volumes; `FileOperations` uses it. `FileSource.scan` takes a list of roots.
- `domain/FolderTree` (`treeRows`: the visible lines of the tree; `pathToExpand`: the steps to open for a folder).
- `domain/TypeFilter` (Images, Videos, Audio, Pdf, Html, Apk → file types; the chips, the drawer and the tablet pane list `TypeFilter.entries`, so a new entry shows in all three). `FileSource.scan(root, filter, showHidden)` walks the tree
  and emits growing `ScanSnapshot`s (about every 400 ms, last one `done`); the ViewModel sorts and publishes each.
- `data/favourites/` — the app's only database: `AppDatabase` (Room 3, bundled SQLite driver), `FavouriteEntity`, `FavouriteDao`
  (one `UPDATE OR REPLACE` re-points a path and everything below it, prefix test, no `LIKE`), `FavouriteStore` (paths
  newest first, `add`, `remove`, `moved`). Built in `AppContainer`; `FileOperations` gets `favourites::moved` as `onMoved`.
  `FileSource.entriesOf(paths)` builds the Favourites listing (a gone path becomes a `FileEntry.missing`).
- `data/tags/` — `ItemTagEntity(path, name)`, `ItemTagDao`, `TagStore` (`tagsByPath` flow, `add` reusing an existing spelling,
  `remove`, `moved`), in the same `AppDatabase` (version 2, automatic migration from 1; `AppDatabaseMigrationTest` opens a
  hand-built version 1 file). `domain/TagName` (`cleanTagName`, `sameTag`), `domain/SearchQuery` (words and `#tags`),
  `domain/TaggedItems.taggedPaths` (pure: which tagged paths a tag search lists).
- `data/rules/` — `SortRuleEntity`, `SortRuleDao`, `RuleStore` (in `AppDatabase`, version 3, automatic migration from 2),
  `RuleRunner` (the preview of a run: saved search again, then `domain/SortRule.movable`). `domain/SortRule` (the rule, `movable`,
  `checkDestination`). `ui/rules/RulesViewModel` + `RulesScreen` (list, preview, delete; the move is `BrowserViewModel.moveInto`,
  called from `AppRoot`). `RuleSaveCoordinator` + `RuleDialog` (save the search as a rule), `FolderTreeLoader` (the tablet tree).
- `data/backup/` — export and import of the organisation data: `BackupFile` (+ `ImportResult`), `BackupDao` (reads, `merge` in one
  transaction), `BackupStore` (JSON with kotlinx.serialization, checks the whole file first), `DataTransfer` (Android-free file side:
  `writeExport`, `import`). `ui/browser/DataTransferUi` wires the Settings page to the share sheet and the system file picker. `BackupFile.excluded` and `BackupDao` carry the excluded folders.
- `data/settings/SettingsStore` — the user's settings in a DataStore preferences file (`filesDir/datastore/settings.preferences_pb`); only the
  appearance for now (`domain/Appearance`: `ThemeChoice`, `FontChoice`, unknown stored names fall back to the defaults). `ui/settings/`:
  `SettingsViewModel` (appearance, null until read so no first frame in the wrong theme; the excluded folders and the add field) and
  `SettingsScreen` (Appearance, Excluded folders, Data) and `FolderPickerDialog` (the folder browser: `PickerState`, `domain/FolderPicker.parentInPicker`). Navigation: `Screen.Settings` in `AppRoot`.
- `data/exclusions/` — `ExcludedFolderEntity(path)`, `ExcludedFolderDao`, `ExclusionStore` (`paths`, `add`, `remove`, `moved`), in the same
  `AppDatabase` (version 4). `domain/ExcludedFolders` (`exclusionsFor`: the exclusions that apply to a scan's starting folders,
  `isExcluded`), `domain/ExcludedFolderPath` (`resolveExcludedFolder`: validates a typed path). Used by `FileSource.scan(excluded)`,
  `taggedPaths`, `RuleRunner` and `BrowserViewModel.load` (state `excluded`, kept in step with the database).
- `ui/theme/Motion` (screen transition durations, used by `AppRoot`'s `NavDisplay`), `ui/theme/Glyphs` (the thin-line icon family), `ui/theme/TypeLook` (`TypeTints`, `LocalTypeTints`, `FileType.glyph()`) and `ui/theme/` — `UiStyle` (sizes, row flags `badgeLook` / `hairlines` / `selectionBar`, colours light and dark, shapes, type scale),
  `SoberStyle`, `MaStyle` and `InkStyle` (own files), `ZettaiExplorerTheme(appearance)` (picks the style, sets the bundled typeface). Fonts are in
  `res/font` (Latin subsets, licence in `docs/licenses`). `ui/theme/RowStyle` (`styledRow`, the look shared by explorer and trash rows) and `ui/browser/BrowserRows` draw rows and badges from the style.
- `data/files/FileSource` — read-only listing (`java.io.File`) on an injected dispatcher; returns `ListResult`
  (`Success`, `NotADirectory`, `Unreadable`). Hidden = dot-prefixed.
- `ui/browser/` — `BrowserViewModel` (`BrowserState`: folder, sort, `Listing` sealed, selection, clipboard, progress,
  pending conflict, delete confirmation, `RenamePrompt`; one-shot `BrowserEvent`s for snackbars). It starts operations on the
  application scope so they outlive the screen. `TagCoordinator` (tag dialog effects and `BrowserState.tags`), `RenameCoordinator` (the rename dialog flow), `DeleteCoordinator` (the confirmation, then delete to the trash), `ResultListings` (listings built from stored data: favourites and tag searches), `TagDialog`. `FavouriteCoordinator` (the star button, and `BrowserState.favourites` kept in step with the database). `PasteCoordinator` (the "Paste here" flow, also `pasteInto` any destination for rules, split from the ViewModel: conflict questions, job start, outcome message and reload; shares the ViewModel's state and events). `PhoneDrawer` (the phone's drawer around the explorer) with `DrawerPanel` (header, shortcuts, one entry per volume; no tree), `BrowserScreen` (stateful, plus snackbars) + `BrowserContent`
  (stateless, previewed, takes a `BrowserActions` bundle), `BrowserBars` (selection bar, paste bar, progress,
  conflict, delete and rename dialogs), `ExternalApps` (`shareFiles`: FileProvider URIs + system chooser; `openWithExternalApp`: ACTION_VIEW for APK and other types),
  `BrowserPreviews` (all `@Preview`s), `BrowserRows` (list, row, type badge/thumbnail/check), `BrowserGrid` (adaptive thumbnail grid, `FileCell`),
  `PathBar` (tappable steps from `domain/Breadcrumbs`), `TypeShortcuts` (chips at the root, phone), `FolderTreePane` (tablet left pane: shortcuts + tree, shown from
  `TwoPaneMinWidthDp` = 720), `BrowserTopBar` (top bar and
  overflow menu). `BrowserState` (in `BrowserState.kt`, with `Listing`, `RenamePrompt`, `BrowserEvent`) carries `root` (the volume being browsed), `roots` (every mounted volume), `viewMode`
  (`List`/`Grid`), `typeFilter`, `scanning` and the tree (`treeExpanded`, `treeChildren`: sub-folders per open folder,
  refreshed by the ViewModel after every load).
- `ui/trash/` — `TrashViewModel` (`TrashState`: entries, selection, pending confirmation; `TrashEvent`s for snackbars;
  reloaded each time the screen opens) and `TrashScreen` (list, selection bar, confirmation dialog). Reuses
  `TypeBadge` from `ui/browser/BrowserRows`.
- `res/xml/file_paths.xml` + a `FileProvider` in the manifest (`<applicationId>.fileprovider`): only used to hand
  files to other apps (share sheet, open with, installer).
- `ui/permission/PermissionGate` — all-files access check (`Environment.isExternalStorageManager`), re-checked on resume.
- `ui/theme/` — `ZettaiExplorerTheme`, `UiStyle` (row height, padding, badge size/corner) + `LocalUiStyle`, `SoberStyle`.
- `AppContainer` also owns `volumes` and `trash` (`VolumeTrash`), and `appScope` (SupervisorJob + Default) and `FileOperations` with `TrashStore(<root>/.trash)`.
- `ZettaiExplorerApp.onCreate` purges the expired trash on `appScope`.
- Background paste: `data/files/PasteJob` (+ `PasteJobStore`: `<id>.job` written once, `<id>.done` counter, in
  `filesDir/jobs`), `PasteRunner` (interface), `PasteExecutor` (runs a job, updates the store and the tracker, reports
  `PasteOutcome`, cleans up on cancel), `OperationTracker` (app-wide `StateFlow<OperationStatus>` + outcomes channel).
  `work/` holds `WorkPasteRunner` (stores the job, enqueues unique work "paste"), `PasteWorker` (CoroutineWorker, glue
  around the executor, foreground) and `OperationNotifier` (progress and result notifications, Cancel action). The
  manifest declares the foreground service type `dataSync` for WorkManager's `SystemForegroundService`.
- Gallery (F9, G1): `data/gallery/MediaIndex` (interface) and `MediaStoreIndex` (one `MediaStore.Files` query for images and videos of every external volume, date taken else date modified). `domain/Gallery` (pure: `IndexedMedia`, `GalleryFilter`, `galleryEntries` filters, drops hidden, excluded and missing files and sorts newest first, `groupByDay`, `inHiddenPath`). `domain/refineGallery` (favourites only, one tag), `galleryFolders` / `GalleryFolder` / `folderOf` / `GalleryView` (albums from the media paths), `domain/GalleryCollection` (`GalleryCollection`, `cleanCollectionName`, `sameCollectionName`, `inAnyFolder`, `collectionEntries`, `collectionSummaries`). `domain/GalleryLayout` (`GalleryLayout`, `GalleryDensity`, `displayAspect`, `mosaicRows`), `FileEntry.aspectRatio` and `IndexedMedia.aspectRatio`; `SettingsStore` also keeps the Gallery's layout and density. `data/collections/` (`CollectionEntity` + `CollectionFolderEntity`, `CollectionDao`, `CollectionStore`: `createOrAdd`, `addFolders`, `removeFolder`, `rename`, `delete`, `moved`; in `AppDatabase` version 5; `FileOperations.onMoved` also calls `collections.moved`). `data/backup/` carries `BackupCollection`. `ui/settings/FolderPickerModel` (the picker's browsing, shared by the settings page and the Gallery) and `FolderPickerDialog` (words as a `PickerTexts` parameter). `MediaIndex.rescan` (MediaScannerConnection). `ui/gallery/GalleryViewModel` (reads the index, checks the disk once per read, follows the exclusions, stars and tags live; filter, selection, star, tags, delete with undo through `FileOperations`, `GalleryEvent`s) + `GalleryScreen` (`GalleryActions`, the Timeline | Folders selector, filter chips, grid with a header per day, `GalleryCell`, selection bar reusing `SelectionBar`/`TagDialog`) + `GalleryFolders` (`FolderGrid`, `FolderCard`: long press selects) + `GalleryPanes` (`SideBySide`, `FolderList`, `CollectionList`, `PaneRow`: the two panes from `TwoPaneMinWidthDp`) + `GalleryControls` (the layout menu, the Timeline | Folders | Collections selector and the filter chips) + `GalleryScroller` (`DateScroller`, `ScrollBridge` for the three lazy states, `monthLabelAt`; `domain/groupIndexAt` says which day an item belongs to) + `GalleryLayouts` (the four timelines: `GridTimeline`, `MosaicTimeline`, `MasonryTimeline`, `ColumnTimeline`, and the shared `GalleryCell`; the layout menu is in `GalleryScreen`) + `GalleryCollections` (`CollectionGrid`, `CollectionCard`, the dialogs, `CollectionActions`) + `GalleryCollectionsController` (the collections list, the folder selection, the dialogs and the picker, split from the ViewModel) + `GalleryPreviews`. `Screen.Gallery` and `Screen.Media(path, fromGallery)` in `AppRoot` (the viewer takes the Gallery's list when `fromGallery`); entries in `TypeShortcuts`, `DrawerPanel` and `FolderTreePane` through `BrowserActions.onOpenGallery`. The `GalleryViewModel` lives above the stack like the others.

- Image editor (F8, E1): `domain/ImageEdit` (pure: `ImageEdit`, `CropRect`, `ResizeSpec`, `CropAspect`, `draggedCrop`, `EditHistory` for undo and redo) and `domain/ColorAdjust` (`ColorAdjust`, `PhotoFilter`, `colorMatrixOf`: the 4 x 5 colour matrix of the sliders and the filter), `domain/Redact` (`HiddenZone`, `HideStyle`, `pixelate`, `boxBlur`, `pixelRectOf`, `hideStrength`), `domain/MediaDetails` (`MediaDetails`, `GeoPoint`, the exposure, coordinates, camera and EXIF date formats), `domain/GifSettings` (frame limit, rates and sizes, `gifFrameCount`, `gifOutputSize`, `gifFileName`), `domain/VideoEdit` (`VideoEdit`: the part kept, the sound, the size, the speed, the crop; `cropToNdc` for Media3; `videoOutputSize`, `videoEditedFileName`), `domain/SaveFormat` (format kept, `editedFileName`). `ui/html/` (`HtmlViewerScreen`: a `WebView` on a themed context with explicit `MATCH_PARENT` params, `WebViewAssetLoader`, network blocked unless allowed; `HtmlViewerViewModel`: the network choice; `Screen.HtmlViewer(path)`), `data/html/FolderPathHandler` (serves one folder to the page), `domain/HtmlServing` (`servedFile`: nothing outside the folder; `mimeTypeOfResource`, `looksUtf8`), `SettingsStore.htmlNetwork`, and `data/files/DuplicateFinder` (identical files under a folder: same size, then the first 64 KiB, then the whole file by SHA-256; `domain/Duplicates`: groups, the oldest copy, `toggledDuplicate`) and `ui/duplicates/` (`DuplicatesViewModel`, `DuplicatesScreen`; `Screen.Duplicates(path, session)`), and `data/video/FrameGrabbing` / `FrameGrabber` (one picture out of a video, `MediaMetadataRetriever`; the viewer's "Frame" action) and `data/images/ImageEditing` (the interface the view model uses; a fake in `ImageEditorViewModelTest`) and `data/images/ImageEditor` (its platform implementation: decodes with `ImageDecoder`, previews, `save` writes `.name.part` then renames, copies EXIF camera, date and GPS, orientation reset). `ui/editor/ZoneOverlay` (the drag that draws a zone), `ui/editor/EditorOptions` (the option panels of the tools: crop, size, light, filters, hide; `ImageEditorScreen` keeps the canvas, the tool tabs and the save row), `data/images/MediaDetailsReader` (EXIF and video metadata for the details panel) + `ui/viewer/media/DetailsDialog` (opened from `MediaViewerViewModel.openDetails`), `data/video/ExportStore` (the list of exports kept in `exports.json`: `ExportEntry`, `ExportKind`, `ExportStatus`; filled by `VideoExportWorker`, read by `ui/exports/ExportsScreen` and `ExportsViewModel`; `Screen.Exports`), `ui/AppLink` (where a notification or the list sends the app: the list, a file in the viewer as `Screen.Media(solo = true)`, or a folder; delivered through `MainActivity` (`singleTop`, `onNewIntent`) and `AppContainer.links` to `AppRoot.follow`), `AppContainer.exportLock` (one export at a time), per-export notifications in `OperationNotifier`, `data/video/` (`GifEncoder` (pure JVM GIF writer) + `GifExporter` (frames from `MediaMetadataRetriever`), `VideoExportJob` + `VideoExportStarter`, `VideoExporter`: Media3 Transformer on the main looper, `VideoExportFinalizer`: copy or replace, never overwriting) + `work/VideoExportWorker` and `WorkVideoExporter` (the foreground service and its notifications, in `OperationNotifier`) + `ui/videoeditor/` (`VideoEditorViewModel`, `VideoEditorScreen`; `Screen.VideoEditor(path, session)`, picked by the viewer's Edit action from the file type), `ui/editor/ImageEditorViewModel` (state, steps, `saveCopy` and `replaceOriginal` on the application scope, `EditOutcome`) + `ImageEditorScreen` + `CropOverlay`. `Screen.ImageEditor(path, session)` in `AppRoot`; its outcome goes back to the viewer through a `Channel` (snackbar, Undo through `MediaViewerViewModel.undoReplace`). `AppContainer.forgetPictures` empties Coil's memory cache after a rewrite in place.
- Audio player (F11, step 1): `playback/PlaybackService` (a Media3 `MediaSessionService` owning the `ExoPlayer`, a `mediaPlayback` foreground service with the media notification; survives the app being swiped away while playing), `playback/PlayerController` (in `AppContainer.player`: a `MediaController` connected to the service, `PlayerState` as a `StateFlow`, start/toggle/previous/next/seek/repeat/shuffle/close; `positionMs()` is polled by the screen), `domain/AudioQueue` (`audioQueue`: the audio files of the tapped list, starting at the tapped one), `ui/player/` (`PlayerScreen` + stateless `PlayerContent`, `MiniPlayer` in the explorer's bottom bar; `Screen.Player`). `BrowserScreen.onOpenAudio` → `AppRoot` builds the queue from the explorer's listing and starts it.
- Music library (F11, step 2): `data/audio/AudioArt` (the picture of an album asked by song ids, with its Coil `AudioArtKeyer` and `AudioArtFetcher`, which calls `ContentResolver.loadThumbnail`; registered in `ZettaiExplorerApp.newImageLoader`), `data/audio/AudioIndex` (interface) and `MediaStoreAudioIndex` (one `MediaStore.Audio` query, without ringtones, notifications and alarms), `domain/AudioLibrary` (pure: `indexedAudioOf` cleans the raw columns, `audioLibrary` filters by player folders, exclusions, hidden paths and existence, `audioAlbums` / `audioArtists` / `audioFolders` group, `audioQueueOf` makes the queue of a tapped list, with the library's `TrackInfo` (title, artist, album) of each song so the player shows real titles at once; `AppRoot` adds the same info to a queue started from the explorer), `ui/audio/` (`AudioLibraryViewModel` combines the index with `AudioFolderStore` and `ExclusionStore`; `AudioLibraryScreen` + stateless `AudioLibraryContent`; `Screen.Music`; the viewmodel lives above the back stack like the Gallery's). The player folders: `data/audio/AudioFolderEntity` / `AudioFolderDao` / `AudioFolderStore` (table `audio_folder`, database version 6, followed by `FileOperations.onMoved`, in `BackupFile.audioFolders`); the Settings page has a section for them and reuses the folder picker with `PickerPurpose.Audio`.
- Audio tag editing (F11, step 3): `domain/SongTags` (pure: `SongTags`, the typed `SongTagsForm`, `parseSongTagsForm`, `leadingNumber`, `changedSongFields`), `data/audio/AudioTagEditor` (interface `AudioTagEditor` + `JaudiotaggerTagEditor`, the only code that knows the jaudiotagger-kt library: swap it by writing another implementation; an MP3 without ID3v2 gets a new ID3v2 tag), `data/audio/SongTagUpdater` (the safe save: hidden working copy `.name.part.ext`, write, read back and compare, old file to the trash through `FileOperations`, copy renamed, media index told; in `AppContainer.songTags`), `ui/audio/SongTagEditViewModel` + `SongTagEditScreen` (one form; `Screen.SongTagEdit(path, session)`, the session keeps a second edit of the same song from finding the saved ViewModel). Entry points: a long press on a song row of the library (`AudioLibraryActions.onEditTags`) and the pencil in the player's top bar (`PlayerState.path` says which track). The cover: `domain/CoverArt` (`CoverEdit` Keep / Replace / Remove, `coverSize` for the 1000 px reduction) and `data/audio/CoverImage` (`ImageDecoder` to the reduced JPEG, built in `AppContainer.coverImage`; the ViewModel receives it as a function so it stays testable); `AudioTagEditor` reads and writes the picture, and `SongTagUpdater` checks it on the copy. Several songs: `domain/SongTagsBatch` (pure: `batchStart` finds what the songs share, `parseBatchForm` turns the typed form into a `SongTagsPatch` of `PatchValue.Keep` / `To`, `applyPatch`), `data/audio/SongTagBatch` (`load` reads every song and the shared cover, `apply` saves song after song through `SongTagUpdater` with a stop flag and progress, and returns a `BatchReport`; in `AppContainer.songTagBatch`), `ui/audio/SongTagBatchViewModel` + `SongTagBatchScreen` (states Loading, NoSongs, Editing, Running, Done), `ui/audio/CoverRow` (shared with the single form). The selection lives in `AudioLibraryViewModel` (`AudioLibraryState.selection`), which also holds the songs of a batch by a session number (`openBatch` / `batchPaths`): `Screen.SongTagBatch(session)` carries only that number, because hundreds of paths would not fit in the saved navigation state. After a save `AppRoot` refreshes the library and calls `PlayerController.trackRewritten`, which swaps the queue entry and keeps the position.

## Paste flow
"Paste here" → `BrowserViewModel.paste` → `FileOperations.findConflicts` → conflict dialogs (answers collected as a
name → choice map) → `PasteRunner.start(PasteJob)` → WorkManager → `PasteWorker` → `PasteExecutor` →
`FileOperations.paste(decisions)`; progress and outcome flow back through `OperationTracker` to the ViewModel
(banner, snackbar, reload). `AppContainer` is built in `ZettaiExplorerApp.onCreate` (it needs the context).

## Data flow
disk → `FileSource` → `BrowserViewModel` (`StateFlow<BrowserState>`) → `BrowserScreen` → events (open, up, sort,
toggle hidden, retry) → `BrowserViewModel` → reload.

## Navigation
Back stack: `Browser` then optionally `Media(path)`. In the browser, back goes to the parent folder
(`BackHandler`) until the storage root, then leaves the app. In the viewer, back pops to the browser, which keeps its
folder, sort and listing because `BrowserViewModel` lives above the stack. Checked on an emulator: back from the
viewer returns to the same folder.

## Conventions
Screen = stateful `XxxScreen` + stateless `XxxContent`; sealed UI state; dispatchers injected; files < ~400 lines;
screens read sizes from `LocalUiStyle`, colours from `MaterialTheme`.
