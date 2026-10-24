# Decision log
One entry per decision, newest first. A decision is only changed by a new entry that supersedes it.
Not logged: visual tweaks, tuning values, reverted trials.

## 2026-10-25 — Tags: framed and built
- Decision (developer): tags classify and find without moving anything. An item (file or folder) has several tags, created by
  typing a name or picked from the existing ones. They are found through the search field: `#voyage` keeps the items carrying
  the tag (accents and case ignored), other words still match names. Tags show in the details line under each name (list
  view only; the grid does not show them).
- Decided by me, by analogy with favourites: a tag follows a rename or move made by the app (the same `onMoved` callback, now
  calling the favourite and the tag stores); a tag on a missing file is kept and not listed; the edit gesture is a "#" button in
  the selection bar opening a dialog (every tag with a check, a dash when only some selected items have it, a field to create).
  A tag is one word (spaces become "-", a leading "#" is dropped, 40 characters) so that `#word` can always be typed.
- Storage: Room schema 2, one table `item_tag(path, name)` (primary key both), added by an automatic migration 1 to 2. A tag
  search reads the table (items under the folder being browsed, or every volume in a type view, that still exist), no walk.
  The whole table is held in memory as `BrowserState.tags`: fine for a personal tool, to revisit if it reaches hundreds of
  thousands of rows.
- Migration test: `room3-testing` was tried and dropped: its JVM build does not match the Android runtime on the host classpath
  (`NoSuchMethodError`), and forcing the JVM runtime broke the other database tests. The test builds a version 1 file from the
  exported `1.json` with plain SQL, then lets Room open, migrate and validate it. Not run on a device: the emulator data was
  reset on reboot, so no upgrade over a real version 1 install was done.
- Fixed on the way: with the star and "#" buttons the selection bar overflowed on a 411 dp phone ("Delete" wrapped to two
  lines). The frequent actions now scroll in their own area; Delete stays whole on the right.
- Rejected: one tag per item (a virtual folder), a managed tag screen before use, a chip per tag (the row grows too fast).

## 2026-10-25 — Checkpoint after favourites
- Found: every dependency is at its latest stable version (checked 2026-10-25 on Google Maven, Maven Central and
  services.gradle.org; Kotlin 2.5.0 exists only as a beta). Docs are in step except one SPEC sentence about the favourites
  order (fixed: the active sort applies). No TODO. `BrowserViewModel.kt` is at 404 lines, `BrowserViewModelTest.kt` at 738,
  `DECISIONS.md` at about 390 once this entry is in.
- Decided: docs only. Deferred, not scheduled: split `BrowserViewModelTest` by theme; extract the selection or the tree out of
  `BrowserViewModel` at the next addition; archive phase-1 decisions to `docs/archive/` at the next entry; look at the Gradle 10
  deprecation notice (`--warning-mode all`); the `rememberTransformableState` deprecation (zoom never verified on a device);
  a physical SD card or USB drive; whether Android auto-backup copies the favourites database.

## 2026-10-25 — Favourites: framed and built
- Decision: a favourite is a file or a folder. It is set and unset from the selection bar (a star, works on several items
  at once). Favourites are listed under a "Favourites" chip among the type shortcuts (root on a phone, left pane on a
  tablet), so search, sort and the hidden toggle apply. A favourite follows the item when the app moves or renames it. A
  favourite whose target is missing (deleted outside the app, card removed) is greyed and kept, and a tap offers to
  remove it. This last point was left to me by the developer ("no preference"): chosen because a card that is unmounted
  must not erase the favourites of its files.
- Storage: the first Room table `favourite(path PRIMARY KEY, addedAt)` (the volume is not stored: a path says it), schema
  exported to `app/schemas`. Room **3.0.3** (`androidx.room3`, checked 2026-10-25 on Google Maven: stable, Room 2.x only gets
  fixes) with KSP 2.3.12 and the Room Gradle plugin, instead of the 2.8.5 planned on 2026-10-24. Driver: the bundled SQLite
  (`sqlite-bundled` 2.7.1), the same on the device and in tests. Host unit tests use `sqlite-bundled-jvm`, because the Android
  build has no Windows library: the SQL (including the move-by-prefix update) runs in plain JUnit, no emulator. No migration
  exists yet (version 1): the first schema change must come with a migration and its test.
- Built 2026-10-25: `FavouriteStore` over the DAO, `FileOperations(onMoved)` called after a rename or a real move (not a
  copy), `FavouriteCoordinator` in the explorer, star in the selection bar, "Favourites" chip and tree row. A star is not
  shown on the rows themselves (only the selection-bar star is filled when everything selected is starred). Hidden files
  that were starred are listed whatever the hidden toggle says. The release build (R8) was run on an emulator.
- Why: favourites are the first data the app owns, so the database arrives with them and tags and sort rules reuse it.
- Rejected: a star on every row (loads each row, false taps), folders-only favourites, losing favourites on a move.

## 2026-10-24 — Search measured; one optimisation tried and dropped
- Measured (release build, API 36 emulator, warm cache, polling the UI about once a second, so about ±1 s): a name search
  over 50,000 files in 500 folders ends about 6 s after the last keystroke when nothing matches (a full walk), and shows its
  first results after about 2 s when many files match (5,500 results for "img1"); Java heap about 7 MB, native about 21 MB.
  The type shortcuts measured about 4 s earlier with the same method, so matching names costs about 2 s more over 50,000 files.
- Tried: skipping the accent normalisation for plain ASCII names. No measurable gain (6.1 s against 6.0 s), so the walk itself
  is the cost, not the matching; the change was reverted (measure before optimising).
- Decision: keep the search as it is. Results appear while the walk goes on, a new keystroke cancels the previous scan, and
  6 s for a whole volume of 50,000 files is acceptable for a personal tool. Revisit only if a real phone is much slower.
- Not measured: a real device, a cold file cache, a card volume, sorting by size or date while a large result list grows.

## 2026-10-24 — Phase 2 starts with a search, without a database
- Decision: phase 2 order is search, then favourites, tags, sort rules. The search looks in the current folder and below
  (or in the active type view on every volume), matches names containing every typed word ignoring case and accents,
  and reuses the scan machinery (`FileSource.scan` gains a name filter) and the results view of the type shortcuts. No
  data is stored, so no Room yet: the database arrives with favourites.
- Why: the developer picked search first; it is task 3 of the brief ("find a specific file") and it needs no schema,
  so the architecture change (Room, migrations with tests) is postponed until a feature needs it. Current folder and
  below is the most predictable scope; a magnifier with a type-aware filter reuses the type views.
- Alternatives rejected: wildcards or regular expressions (a syntax to learn, errors to show); an always-visible field
  (space on a phone); searching every volume from any folder (slow, noisy); a background index (state to keep in step
  with every file operation, and the scan already answers a whole volume in seconds).
- Risk and mitigation: a scan per search on a very large tree. Wait 250 ms after the last keystroke, cancel the previous
  scan, show results as they arrive, and measure on 50,000 files before calling it done.

## 2026-10-24 — Several storage volumes (SD card, USB drive) with a trash per volume
- Decision: the app lists the mounted volumes from `StorageManager` (`AndroidVolumeSource`; the primary one is the
  internal storage, the others use the system's name) and treats the volume being browsed as the root (path bar, Back,
  tree, title). With several volumes the first path-bar step is a switch menu; the tablet tree shows every volume as a
  top-level node. The Images / Videos / PDF / APK scans walk every volume; the Downloads shortcut stays on the internal
  storage. Each volume has its own `.trash` at its root (`VolumeTrash`), so deleting on a card is a rename on the card.
  Volumes are re-read on resume and on refresh; a browsed volume that disappeared sends the user back to the internal
  storage. Ids of trashed items are shared across volumes.
- Why: the SPEC promised SD/USB roots but the app only saw the internal storage, and with the old single trash a delete
  on a card would have copied the file into the internal trash. The developer chose to add the volumes (and not to drop
  SD/USB from the scope).
- Found while testing: the old trash made `delete` on another volume a cross-volume copy; this is why the trash change
  ships with the volumes and not later.
- Alternatives rejected: one trash on the internal storage (copies a file out of the card at each delete, can fill the
  internal storage); a separate "storage" home screen (an extra screen to pass through when there is one volume most of
  the time); a switch only on tablets.
- Emulator note: `sm set-virtual-disk true` mounted a virtual SD card, but the emulator's internal storage broke
  (unmounted, permission denied) after files were written to both volumes at once, and came back after
  `set-virtual-disk false` and a reboot; the card then persisted as mounted across boots. Treated as emulator
  behaviour. Not tested: a physical card, a card used as internal storage, several cards.

## 2026-10-24 — Tablet layout: folder tree and content side by side
- Decision: from a window width of 720 dp, the explorer shows a 280 dp left pane (type shortcuts, then the folder tree)
  next to the content; below that it is the phone layout, unchanged. The width comes from `LocalWindowInfo` (window size in
  px converted with `LocalDensity`; first `LocalConfiguration`, replaced 2026-10-25 because lint flags it), not from
  the `material3-adaptive` / window-size-class libraries. The tree is state in the ViewModel (`treeExpanded`,
  `treeChildren`): a tap on a name opens the folder, a tap on the chevron only expands it, and opening a folder from
  anywhere expands every step down to it. Folders are listed lazily and re-listed after every load, so operations and
  the hidden toggle are reflected.
- Why: the developer chose the folder tree (the SPEC's "tree + content") over a flat list of siblings or a wider single
  pane. 720 dp leaves at least 440 dp for the content next to the 280 dp tree (a 10-inch tablet in portrait is about
  800 dp wide); the library would add a dependency for one comparison.
- Alternatives rejected: Material 3 adaptive navigation suite (new dependency, more than needed); 600 or 840 dp as
  the threshold (600 leaves too little room for the content, 840 would keep a tablet in portrait on one pane).
- Not done: remembering which folders are open across launches, drag and drop between panes, a tablet-specific
  grid size, a preview pane. Checked on the resized phone emulator only, not on a tablet.

## 2026-10-24 — Small-file paste profiled: the earlier "30 files per second" was wrong
- Correction: the entry below says a paste of small files runs at about 30 files per second (17 minutes for 30,000). That
  figure was an estimate from earlier runs made while the screen was also being polled, not a measurement. Measured
  properly (release build, API 36 emulator, 1,501 empty files in one folder, timing each step inside the app, then the
  instrumentation was removed): 1,501 files in about 21 s, so 70 to 90 files per second; 30,000 files would take
  roughly 6 to 7 minutes on this emulator.
- Where the time goes (about 11 ms per file): creating the ".part" file and opening the streams 5.0 ms, the length check
  and the rename 3.8 ms, the start and end progress callbacks 1.1 ms (counter file 0.2 ms each, tracker, notification),
  the delete of a stale ".part" 0.4 ms, the date 0.4 ms. About 80 % is file creation and rename on the emulated shared
  storage (FUSE), which the app cannot avoid while it keeps its safety rule (write under a ".part" name, rename when
  complete).
- Decision: no optimisation. Writing the counter less often would save under 4 % and weaken the resume guarantee.
  Copying several files in parallel could help on FUSE but adds ordering and progress complexity; revisit only if a
  real paste on a real phone is too slow. Not measured: a real device, files with content, a cut on the same volume
  (a single rename).

## 2026-10-24 — The type scan is fast enough; small-file pastes are slow
- Measured (API 36 emulator, release build, warm file cache, polling the UI about once a second): 50,000 empty files
  in 500 folders (30,000 images, 10,000 videos, 5,000 PDF, 5,000 text). The Images shortcut showed its first rows after
  about 2 s and finished after about 4 s, "select all" counted 30,000, the app held about 11 MB of Java heap and 11 MB of
  native heap. The earlier worry (a walk slower than an index) does not hold at this size, so the scan stays.
- Not measured: a real device (slower flash, many real thumbnails), a cold file cache, files with real content, sorting
  by size or date (the list is re-sorted at each snapshot, about every 400 ms).
- Observed while measuring: pasting many small files is slow, about 30 files per second on this emulator (1,503 files
  took about 50 s, 3,000 about 100 s), so 30,000 files would take about 17 minutes. Each item writes a `.part` file,
  renames it, sets its date and rewrites the `.done` counter. Not yet profiled; a fix would be to write the counter
  less often and, on resume, treat any identical copy as done (not only the first item). To do if it hurts in use.

## 2026-10-24 — The five open questions are answered: keep the current behaviour
- Decision: all five questions of `QUESTIONS.md` were answered "keep as is", each time the recommended option:
  trash retention stays 30 days (a constant; a setting comes with the settings screen); hidden files stay hidden by
  default with the menu switch; deleting a plain file goes straight to the trash with an Undo, a selection holding a
  folder asks first; no "Undo paste" for now (a replaced file is in the trash and restorable one by one); the trash
  shows the original folder name only and restores to the original place (no "restore to another folder").
- Why: the developer confirmed them; the behaviours are already in `SPEC.md` (F1, F2, F3), so no SPEC change.
- Revisit if: a paste goes wrong in daily use (then an undo journal), the trash grows too large (then a retention
  setting), or two folders with the same name confuse the trash list (then show the full path).

## 2026-10-24 — Lint clean-up and a placeholder launcher icon
- Decision: `android:dataExtractionRules` excludes every domain from cloud backup and device transfer (with
  `allowBackup="false"` already set, nothing of the app leaves the device); a placeholder adaptive launcher icon (white
  folder on the accent blue, with a monochrome layer for themed icons); the PDF page counter reads the scroll index
  through `derivedStateOf`; two Compose screens read `LocalResources`; two messages no longer put a word after a number.
- Why: they were the lint findings of the checkpoint. The only lint notice left is the Play policy on
  `MANAGE_EXTERNAL_STORAGE`, accepted since the brief (personal APK). The icon is deliberately a placeholder: the visual
  identity is still open (see `DESIGN.md`).
- Checked: full rerun (156 unit tests, lint, debug and release builds); on an emulator the icon shows in the launcher
  under "Zettai Explorer" and the PDF viewer still opens a one-page PDF ("Page 1 / 1") after the `PdfDocument` change.
- Left: the deprecated `rememberTransformableState` in the image zoom (the gestures are not verified on a device).

## 2026-10-24 — Dependency bumps from the checkpoint
- Decision: `kotlinx-coroutines-test` 1.10.2 → 1.11.0 and Gradle 9.8.0 → 9.8.2, one change each. The wrapper now
  carries the `distributionSha256Sum` again (taken from services.gradle.org, which the 9.8.0 change had dropped).
- Why: both were the only outdated items of the checkpoint (checked online on 2026-10-24: Google Maven, Maven
  Central, services.gradle.org). A full rerun passes on each: 156 unit tests (1 skipped on Windows), lint, debug and
  release builds. Lint now reports no newer version.
- Left as is: Gradle prints "Deprecated Gradle features were used ... incompatible with Gradle 10"; it comes from the
  build scripts or plugins and was not investigated (`--warning-mode all` would show which).

## 2026-10-24 — Test seam for the cross-volume move
- Decision: `moveTree` and `FileOperations` take the same-volume rename as a parameter (default `File.renameTo`), so
  unit tests force it to fail and exercise copy, verify, delete without a second volume.
- Why: this was the main untested data-safety path from the checkpoint. A real SD/USB test on an emulator is still to
  do; the unit tests cover the logic, not the file system differences of a real card.
- Cost: one constructor parameter that exists for tests. The "unreadable source" test is skipped on Windows (read
  permission is ignored there); the "source cannot be deleted" test uses an open file handle, so it runs on Windows
  and is skipped where an open file can be deleted.
- Alternatives rejected: a fake file-system layer (a large abstraction for one operation); testing only on an
  emulator (not repeatable).

## 2026-10-24 — Release smoke test and resume fix
- Done from the checkpoint backlog: the release variant (R8) was installed on an emulator and run through paste,
  cancel, rename, share, open with, the APK installer prompt, the image viewer, a damaged PDF and the Images
  shortcut: all worked, no crash from the app. The emulator froze once while an APK was opened (adb stopped
  answering, a restart fixed it); it did not come back on the second try, so treated as an emulator problem.
- Found: a resumed paste could copy twice the item that the killed run had copied but not yet recorded ("name (1)").
  Fixed: each item now records its completion as soon as it ends, and the first item after a restart counts as
  done when an identical copy is already there (`resuming`). A cancel now counts the item that was finishing.
- Alternatives rejected: always treating an identical file as done (it would hide a real "keep both" the user asked
  for); journaling each item before copying (a second file written per item for a window of milliseconds).

## 2026-10-24 — Checkpoint (10 commits)
- Found: no blocker. Dependencies current on 2026-10-24 (Google Maven and Maven Central metadata) except
  `kotlinx-coroutines-test` 1.10.2 (1.11.0 out) and Gradle 9.8.0 (9.8.2 out, from services.gradle.org). A `return` in an
  expression-body function in `PdfDocument.kt` becomes an error in Kotlin 2.5 (KTLC-288). The release variant builds
  with R8 but has not been smoke-tested since WorkManager and FileProvider were added. The cross-volume move
  fallback has no test. `BrowserViewModelTest` is 535 lines, `BrowserViewModel` 364. Lint: deprecated
  `rememberTransformableState`, two `LocalContext.resources` reads, two strings that should be plurals, no launcher icon.
  No secrets in git; every permission has a decision entry.
- Decided: fix the docs first (this entry, `ARCHITECTURE.md` status line, `BRIEF.md` risk table).
- Deferred: release smoke test on an emulator, injectable rename + cross-volume move tests, the Kotlin 2.5 fix, the two
  dependency bumps (one at a time), splitting the ViewModel test, the lint warnings, measuring the type scan, closing
  the five open questions. The old commits that still carry a `Co-Authored-By` line wait for the developer's cleanup.

## 2026-10-24 — Type shortcuts scan the storage
- Decision: the Images / Videos / PDF / APK shortcuts list files by walking the folder tree (`FileSource.scan`),
  streaming growing snapshots; Downloads simply opens the "Download" folder. The scan skips hidden entries (unless
  shown), the internal trash (always), symbolic links to folders and unreadable folders. Results live in the explorer
  state (`typeFilter`), so selection, file operations and the viewers work on them; pasting is refused there.
- Why: the developer chose the scan. The file system stays the single source of truth, so the list is right
  after our own moves, renames and deletes, which an index would not be unless every operation told Android.
- Cost accepted: a walk is slower than an index on tens of thousands of files. Not measured yet; to measure on a big
  tree and record here, and to revisit (cache, background index) only if it hurts.
- Alternatives rejected: MediaStore (stale after our operations without extra scan calls); shortcuts that only open
  usual folders (not a filter by type).

## 2026-10-24 — Path bar and grid view
- Decision: a tappable path bar (steps from the storage root) replaces the path line under the folder name; list or
  grid is a switch in the overflow menu, held in the ViewModel only. The grid uses adaptive columns from two new
  `UiStyle` tokens (`gridCellMinSize`, `gridSpacing`).
- Why: the path line could not be tapped and went off-screen on deep folders. The view mode is not saved because there
  is no settings storage yet; DataStore 1.3.0 comes with the settings screen and will then hold it.
- Alternatives rejected: a toolbar icon for the grid (the core icon set has none, and `material-icons-extended` is a
  large dependency for one glyph); adding DataStore now just for one flag.

## 2026-10-24 — Copy and move run in WorkManager
- Decision: a paste is a stored job (`filesDir/jobs/<id>.job` + a `.done` counter) run by a WorkManager
  `CoroutineWorker` in a foreground service (type `dataSync`, permissions FOREGROUND_SERVICE, FOREGROUND_SERVICE_DATA_SYNC
  and POST_NOTIFICATIONS). Name clashes are asked before the start; the worker gets a name → choice map and keeps both
  when a clash has no answer. Cancel (banner or notification) stops between items and inside big files, restores a
  file that was being replaced, and leaves no ".part". A killed process resumes at the first unfinished item.
  WorkManager 2.12.0 was already planned in CLAUDE.md (checked 2026-10-24); it is now added.
- Why: the developer chose "ask before starting" over one rule for the whole operation or pausing on a clash. A
  background paste cannot open a dialog, and the job must live on disk, not in the screen, to survive a kill; a
  `.done` file avoids rewriting a 20 000-line job at every item. Resuming by item count never redoes a finished
  item, so a finished replace is not repeated.
- Notification permission: requested at the first paste, the paste starts either way (the foreground service runs
  without it, the notification is just hidden).
- Alternatives rejected: Room for jobs (a database for a queue of one); `Data` input of the work request (10 KB limit,
  a selection can hold tens of thousands of names); asking in the middle of the paste (needs the screen);
  serialising with `org.json` or kotlinx.serialization (new dependency or untestable stub, an escaped text file is
  enough); a user-initiated data transfer job (not supported by WorkManager yet, not verified).
- Not moved to WorkManager: delete (a rename into the trash, near instant) and the trash screen operations.
- Known limit: after a process kill the final count only covers the items handled after the restart.

## 2026-10-24 — Gradle wrapper 9.6.0 → 9.8.0
- Decision: keep the wrapper at Gradle 9.8.0. It was changed in the working tree by something other than a requested
  edit (probably the IDE); the developer chose to keep it. The `distributionSha256Sum` line was dropped by that
  change and is not restored.
- Why: unit tests, lint and `assembleDebug` pass on 9.8.0 (full rerun). 9.8.0 was not checked online against the
  current stable release, so "latest" is unverified.
- Alternatives rejected: restoring 9.6.0 and its checksum.

## 2026-10-24 — Open APK and other file types in external apps
- Decision: tapping an APK or an unsupported type fires ACTION_VIEW with a FileProvider URI and the MIME type from the
  extension. The manifest declares `REQUEST_INSTALL_PACKAGES` so the system installer accepts an APK from this app.
  No in-app viewer for these types.
- Why: the developer accepted my recommendation (system installer through an Intent). The permission only lets the
  system ask the user to allow "install unknown apps" for this app; nothing installs silently. It would need a Play
  declaration, which does not matter for a personal APK.
- Alternatives rejected: `PackageInstaller` sessions (more code for the same result); listing APKs without opening
  them; a built-in text viewer (not asked for).

## 2026-10-24 — Rename and share from the selection bar
- Decision: rename (one item at a time, in its own folder, never overwriting) and share (files only, system share
  sheet) join the selection bar. Share uses `androidx.core.content.FileProvider` with a `root-path` mapping and a
  `ClipData`; the provider is not exported and URIs are only built for the picked files. The "taken name" check
  happens when renaming, not per keystroke, so the dialog never touches the disk on the main thread.
- Why: rename first, then share, was my recommendation and the developer chose it. FileProvider is part of AndroidX
  core, already a dependency, so no new library. `root-path` is needed because files live on any volume.
- Alternatives rejected: bulk rename (no pattern UI worth it yet); sharing folders (would need zipping, see backlog);
  `file://` URIs (blocked by `FileUriExposedException`); a per-keystroke disk check (blocking I/O in the UI).

## 2026-10-24 — Rename the app to "Zettai Explorer" (name, package and applicationId)
- Decision: displayed name (`app_name`, fr + en), Gradle `rootProject.name`, docs, and the package / `namespace` /
  `applicationId` (`com.sonson.gallery` → `com.sonson.zettaiexplorer`, source folders moved), plus the code names (`GalleryApp` → `ZettaiExplorerApp`, `GalleryTheme` →
  `ZettaiExplorerTheme`, `Theme.Gallery` → `Theme.ZettaiExplorer`).
- Why: the name matches the repo folder and avoids confusion with the phone's Gallery app; the developer asked for the
  id to follow. Consequence: Android sees a new app, so it installs next to any old "Gallery" build, with separate
  data and its own all-files permission; the old one must be uninstalled by hand (after exporting anything needed).
- Alternatives rejected: keeping the old id or code names (a first step of this rename did, then was superseded); keeping "Gallery".

## 2026-10-24 — Trash screen and retention
- Decision: a trash screen (overflow menu "Trash") with restore, delete permanently and empty; permanent deletions
  always confirm. Retention is 30 days, purged at every app launch, as a constant (`TrashRetentionDays`), not a setting.
  The purge also removes folders left by an interrupted trash (only an `origin.txt`, the file never moved).
- Why: the trash grew without bound; 30 days and purge-on-launch were my recommendation when asked and the developer
  asked for this feature. Permanent deletion is the only irreversible operation in the app, hence the confirmations.
- Alternatives rejected: a periodic WorkManager purge (overkill for a personal app, launch is enough); a retention
  setting (no settings screen yet); one-tap permanent delete without confirmation.
- Safety: `deleteForever` ignores ids that would leave the trash folder (tested with "../x").
- Consequence: a file trashed and not restored within 30 days is gone for good, with no further warning.
- The purge touches user data without a user action: it only reads `<root>/.trash` and removes expired entries; it does
  nothing until all-files access is granted.

## 2026-10-24 — File operations: clipboard model, conflict prompt, trash, application scope
- Decision (developer): destination is chosen with a clipboard (Cut/Copy, browse, "Paste here"), not a folder picker.
  A name clash asks once per operation (Replace / Keep both / Skip, "apply to the rest").
- Decision (mine, to revisit if disliked): "Replace" sends the old file to the trash first, so it is recoverable;
  deleting plain files has no confirmation, only an Undo snackbar, while a selection with a folder asks first;
  a copy into its own folder duplicates without asking; one paste at a time; no cancel yet.
- Decision: operations run on the application scope (`AppContainer.appScope`) instead of WorkManager for now. They
  survive the screen and ViewModel but not a process kill. Safe by construction: sources are only deleted after a
  verified copy, and partial files carry a ".part" name, so a kill can leave a stray ".part" file but never a lost or
  truncated one. WorkManager (with a notification) is planned and will replace the scope when long copies matter.
- Trash: `<storage root>/.trash/<id>/<name>` + `origin.txt` (dot-prefixed so hidden by default). Same-volume trashing
  is a rename. No purge yet. Restore never overwrites. SD/USB volumes would trash across volumes by copy; untested.
- Why: matches the explorer already built (no second picker to maintain); data safety rules from CLAUDE.md.
- Alternatives rejected: folder-picker screen; drag and drop (phone-hostile); ask-every-time conflicts; permanent
  delete; auto-rename only (the developer wanted to choose).
- Found while testing: `PathRules` first split paths on "/" by hand and failed in host unit tests on Windows; it now
  uses `java.io.File` comparisons.
- `BrowserScreen.kt` grew past 400 lines and was split (`BrowserRows.kt`).

## 2026-10-24 — PDF reader: platform `PdfRenderer`, pages rendered on demand
- Decision: PDF pages are drawn with the platform `PdfRenderer` (no dependency) into bitmaps no wider than 2000 px,
  one list item per page, rendered when the item enters composition. All renderer access is serialised by one lock in
  `PdfDocument`; the document is opened and rendered on `Dispatchers.IO` and closed when the screen leaves.
  No zoom, search, selection or links in v1.
- Why: matches the developer's choice (built-in PDF, `PdfRenderer`); fit-to-width pages are readable on a phone for
  most documents and keep memory bounded (about 8 MB per 1080-px A4 page, only visible pages kept).
- Alternatives rejected: a third-party PDF library (not wanted); rendering all pages up front (memory);
  one bitmap per page cached forever (memory on long documents).
- Bug found and fixed during testing: closing the document in `onDispose` through the delegated state read the new
  value and closed it right after opening, so pages never rendered; the value is now captured.
- Risks accepted: the list can jump when page sizes differ (placeholders use page 1's shape); a very long PDF opens
  fast but scrolling re-renders pages that left composition.

## 2026-10-24 — Video player: Media3 with our own controls
- Decision: `media3-exoplayer` + `media3-ui-compose` 1.11.1 (stable, 2026-09-10; the 1.12.0 alpha of 2026-10-21 is
  ignored). One `ExoPlayer` per video screen, own controls (play/pause drawn as two bars, `Slider` seek bar, times),
  `PlayerSurface` given the video's aspect ratio, audio focus on, pause on `ON_STOP`, position saved across rotation.
  A video opens alone: no swiping between videos yet.
- Why: Media3 is the AndroidX player; own controls keep the style tokens and avoid a second UI artifact
  (`media3-ui-compose-material3`). Sources: developer.android.com Media3 Compose page and release notes, 2026-10-24.
- `PlayerSurface` and its surface-type constant are `@UnstableApi` in 1.11.1: opt-in with `androidx.annotation.OptIn`
  (the Kotlin `OptIn` is not understood by lint), limited to the video screen. Revisit on upgrade.
- Alternatives rejected: `media3-ui-compose-material3` prebuilt `Player` (less control of look); `media3-ui` with
  Views (interop); `VideoView` (few features, no seek control of buffering).
- Found while testing: `PlayerSurface` stretches the video to the size it is given, so the aspect ratio from
  `onVideoSizeChanged` is applied explicitly.

## 2026-10-24 — Thumbnails and image viewer: Coil, Navigation 3, viewer fed by the explorer
- Decision: add Coil 3.6.3 (`coil-compose`, `coil-gif`, `coil-video`) and Navigation 3 1.2.0 (`runtime`, `ui`).
  The image viewer takes its list from the explorer's already loaded listing (images and GIFs, same sort) and the
  tapped path; it has no ViewModel of its own. The back stack is a plain `mutableStateListOf<Screen>`.
- Why: Coil is the CLAUDE.md default for images and the only one needing GIF/video-frame extensions; reusing the
  listing avoids a second ViewModel and keeps ordering consistent. Sources: coil-kt.github.io docs (3.6.3), AndroidX
  stable channel (Navigation3 1.2.0), checked 2026-10-24.
- Alternatives rejected: `rememberNavBackStack` with serializable keys (needs the serialization plugin and library;
  surviving process death is not worth it yet); `lifecycle-viewmodel-navigation3` (version not verified, not needed
  without per-screen ViewModels); a separate viewer ViewModel listing the folder again.
- Consequence: after process death the app reopens on the browser, not the viewer. Opening a viewer needs the browser
  listing to be loaded; if it empties (e.g. refresh), the viewer closes itself.
- Not verified: pinch and double-tap zoom, GIF animation, video thumbnails.

## 2026-10-24 — First slice: dependencies kept minimal
- Decision: the first slice (permission gate + folder explorer) uses only Compose BOM 2026.09.00, activity-compose,
  lifecycle, core-ktx and `material-icons-core` (first-party, BOM-managed, for the back and options icons). AGP is
  9.4.1 (the 9.4.0 first recorded was the page's example; 9.4.1 builds with Gradle 9.6.0 and JDK 21). Navigation 3,
  Coil, Media3, Room, DataStore are added when a feature needs them.
- Why: no empty layers "for later"; each addition justified by a feature.
- Hidden files = name starts with a dot (not `File.isHidden`) so behaviour is the same on Android and in host unit tests.
- Alternatives rejected: `material-icons-extended` (large, not needed yet); drawing icons by hand.

## 2026-10-24 — Product scope: file manager + gallery, phased
- Decision: widen "local photo gallery" to a file manager that is also a gallery. Phases: 1 explorer + viewers + trash
  + operations · 2 organisation · 3 vault · 4 editing. Home screen built around browsing folders then moving/sorting.
- Why: developer's stated need; phases ordered by increasing data-loss risk, each usable alone.
- Alternatives rejected: MediaStore-only gallery (no APK/PDF/folders); all four features in v1 (too long, no feedback).

## 2026-10-24 — All-files access, personal APK
- Decision: `MANAGE_EXTERNAL_STORAGE`; distribution is a personal APK, Play excluded.
- Why: only way to get a real explorer with fast move/rename on all shared storage; T1 needs no store review.
- Alternatives rejected: SAF + MediaStore only (slow, no global view); Shizuku (external dependency, deferred).
- Consequence: publishing on Play would be a tier-T2 decision requiring a rework of access.

## 2026-10-24 — Tier T1, minSdk 34, phone + tablet
- Decision: T1; `minSdk` 34 (developer's devices are Android 14+); two-pane layout on tablets.
- Why: solo personal tool; dropping older APIs removes compatibility branches. Public API share data found is from
  Dec 2025 and irrelevant for a personal app.
- Alternatives rejected: T2 (no publication), minSdk 33 (no need), foldable postures (disproportionate).

## 2026-10-24 — Stack (sources: developer.android.com AndroidX stable channel, AGP notes, kotlinlang.org, Coil GitHub)
- Decision: Kotlin 2.4.21, AGP 9.4.0, Compose UI 1.12.1, Navigation 3 1.2.0, Lifecycle 2.11.0, DataStore 1.3.0,
  Room 2.8.5 (phase 2), Coil 3.6.3, Media3 1.11.1, WorkManager 2.12.0, `PdfRenderer`. Manual `AppContainer`.
- Why: Google/Kotlin first-party defaults; no network so no Retrofit/OkHttp; no Hilt at T1.
- Not verified: Compose BOM mapping, JDK required by AGP 9.4, what "Room3 3.0.3" changes (evaluate before phase 2).
- Alternatives rejected: Hilt (T3), third-party PDF library (PdfRenderer chosen by developer), Retrofit.

## 2026-10-24 — Built-in viewers incl. PDF; internal trash; swappable styles
- Decision: images, GIF, video, PDF rendered in-app; APK/other via Intent. Delete = internal trash with undo.
  UI driven by `UiStyle` (tokens + `LayoutProfile`), style 1 "sober and efficient" first.
- Why: gallery feel without leaving the app; irreversible deletes are unacceptable for precious files; developer wants
  several interface styles later.
- Alternatives rejected: external viewers for everything; permanent delete by default; hard-coded single theme.
- Consequence: a style changes look and density, not screen structure.

## Pending
- Decide Room 2.8 vs Room3 before phase 2.
