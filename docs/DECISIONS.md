# Decision log
One entry per decision, newest first. A decision is only changed by a new entry that supersedes it.
Not logged: visual tweaks, tuning values, reverted trials.

## 2026-10-25 — Side drawer on the phone
- Decision (developer): on a phone, the same panel as the tablet's left pane (shortcuts, Favourites, folder tree) slides in from the
  left edge as a modal drawer, opened by a menu button (replacing the empty space left of the title at the root; an extra icon next
  to the search in sub-folders, where the back arrow stays) and by a swipe from the edge. Tablets keep the fixed pane.
- Why: reaching a far folder, a shortcut or the Favourites no longer means going back to the root first.
- Note: the system back gesture of Android 14 competes with the edge swipe, which is why the button exists too. Confirmed on an emulator
  (gesture navigation): a swipe starting at the very edge is taken by the system as Back; one starting a little inside the screen
  opens the drawer. The drawer closes when an entry is chosen.
- Reshaped the same day at the developer's request: no folder tree in the drawer; the app's icon (the launcher's folder on its blue
  square) and name in large letters at the top; the entries are Favourites, the four type shortcuts, Downloads, then one entry per
  mounted volume (the internal storage first, then each card or drive). The tablet's fixed pane keeps its tree.
- Built: `PhoneDrawer` (`ModalNavigationDrawer` around the explorer, hosting `DrawerPanel`), `BrowserContent` choosing between
  the fixed pane (two panes) and the drawer, a menu button in `BrowserTopBar`, the swipe off while selecting or searching.

## 2026-10-25 — First install on the developer's phone: version 0.2.0 (versionCode 2)
- Decision: the release APK is built here and the developer installs it by hand (the phone is never touched from this session).
  `versionCode` goes from 1 to 2 and `versionName` to 0.2.0, as the safety rule asks before an install over an existing one. The
  release is signed with the debug key of this machine: an install over a copy signed with another key would be refused (Android
  keeps the data only for the same key). Before installing over a copy that holds data, use "Export my data" first.
- Why: the emulator cannot validate a real SD card, big folders, real thumbnails or the zoom gestures.

## 2026-10-25 — Export and import of the organisation data: framed and built
- Decision (developer): "Export data" and "Import data" in the overflow menu. The export is a JSON file handed to the system
  share sheet (the developer picks where it goes, so it can leave the phone); the import opens the system file picker and
  merges: it adds what is missing and deletes nothing, so importing twice is harmless (identical rules are not duplicated).
- Decided by me: the file holds a format version, the date, and the favourites (path, date added), tags (path, name) and sort
  rules (name, query, type, folder, destination) exactly as stored. Paths are kept absolute: the internal storage path is the same
  on every phone, an SD card's is not, so those entries import but show as missing (documented). The import checks the version
  and the whole file first and writes in a single transaction: a damaged or too-new file changes nothing and says so. No secret
  is involved. The file is written under the app's cache and shared through the existing FileProvider.
- Dependency added with the developer's agreement: kotlinx.serialization (`kotlinx-serialization-json` 1.12.0, released 2026-10-19, and
  the Kotlin serialization compiler plugin at the Kotlin version, 2.4.21; versions read on Maven Central 2026-10-25). Chosen over the
  platform's `org.json`, whose host tests would need a third-party copy. Official JetBrains library; nothing else changes.
- Built: `BackupFile` (version 1, favourites, tags, rules), `BackupDao` (reads, one merging transaction that counts what was new and does
  not repeat an identical rule), `BackupStore` (export; import that checks the whole file first and refuses a blank path or a rule type this
  app does not know, so a rule never loses its type silently), `DataTransfer` (file side: writes `zettai-data-<day>.json` under the cache,
  replacing earlier exports; refuses an import over 8 MB), the menu entries and `DataTransferUi`. The message after an import lists what was added.
- Rejected: a fixed folder (stays on the phone), Android auto-backup (restore without control, nothing to keep), replacing on
  import (loses what was done since the export).

## 2026-10-25 — Checkpoint after phase 2
- Found: every dependency is at its latest stable version (checked 2026-10-25 on Google Maven, Maven Central and
  services.gradle.org). No TODO; docs match the code; `BrowserViewModel.kt` is at 388 lines; `BrowserViewModelTest.kt` is at 744.
  `AndroidVolumeSource` and `PdfDocument` have no unit test (thin platform wrappers, checked on an emulator).
- Risk found: favourites, tags and sort rules live only in the app database, which Android does not back up (`allowBackup` is off
  and the extraction rules exclude everything), so losing or resetting the phone, or uninstalling, loses them while the files stay.
- Decided: frame a manual export/import of that data (a JSON file) before the vault adds more data. Deferred as before: splitting
  the big test, the Gradle 10 notice, the zoom deprecation, a physical SD card or USB drive, the large-font findings.

## 2026-10-25 — Emulator checks of the phase 2 features
- Done (API 36 emulator, release build): the upgrade of a real version 1 install (built from the favourites commit, stars
  created, new build installed over it without uninstalling): the stars survived the 1 to 3 migrations and tags worked at once;
  favourites, tags and a tag rule in dark mode and in the two-pane layout (`wm size` 1280x800, so the `LocalWindowInfo` width
  works); a rule run into a folder holding the same name, answered "Keep both"; the star and the tag following that move.
- Found, not fixed: at a 1.5 font scale the selection bar scrolls and the star and "#" buttons are out of sight past "Share"
  (reachable, but nothing hints at it); list rows keep a fixed height, so a long details line is tight against the next row.
  To revisit with a real large-font device or when the styles (F5) are done.
- Still not checked: a card volume for any phase 2 feature, cancelling a rule run, many thousands of matches.

## 2026-10-25 — Sort rules: framed and built
- Decision (developer): a sort rule files things away in one gesture, on demand, never in the background. It selects files
  with what the app already knows (type, `#tag`, words of the name, i.e. the search) and names a destination folder. Running a
  rule shows a preview (the files found, the destination) and asks to confirm; the move then goes through the existing paste
  (cut, conflicts asked, background, cancellable). A rule is created from the search: search, then "Save as rule" and pick the
  folder; rules are listed and run from a "Rules" screen in the overflow menu.
- Decided by me: a rule stores its name, query text, optional type, the folder it searches (or every volume) and its
  destination; it re-runs the search each time, so it is right after any change. Matches already inside the destination are
  left out (nothing is flattened). A missing destination is created when the run is confirmed, and the preview says so.
  Rules do not follow a renamed or moved folder (a rule whose folder is gone shows as broken and can be edited or deleted).
  Stored in Room schema 3 (`sort_rule`) with a migration 2 to 3 and its test.
- Built 2026-10-25: Room schema 3 (`sort_rule`, automatic migration 2 to 3, tested from a hand-built version 2 file), `RuleStore`,
  `RuleRunner` (preview: the saved search run again, a walk or the tag table, minus what is in the destination), the "Save as
  rule" dialog behind a "+" in the search bar (a name and a destination typed relative to the volume being browsed; no folder
  picker, to keep the slice small), the Rules screen (menu "Rules": tap = preview, trash icon = delete with confirmation), and
  `PasteCoordinator.pasteInto` (the paste flow for any destination, creating the folder through `FileOperations.ensureFolder`).
  A rule run refuses to start while another paste runs (the Move button is off). Hidden files are never moved by a rule.
  `FolderTreeLoader` was extracted from the ViewModel to stay under 400 lines.
- Rejected: automatic filing of new files (risky for precious files, needs a background watcher), date and size criteria
  (later if wanted), a saved search with no confirmation, copy-only rules.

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

## Archived entries
Moved unchanged to `docs/archive/DECISIONS-2026.md` (2026-10-25); read it when one of these topics comes up.
- 2026-10-24 — Small-file paste profiled: the earlier "30 files per second" was wrong
- 2026-10-24 — The type scan is fast enough; small-file pastes are slow
- 2026-10-24 — The five open questions are answered: keep the current behaviour
- 2026-10-24 — Lint clean-up and a placeholder launcher icon
- 2026-10-24 — Dependency bumps from the checkpoint
- 2026-10-24 — Test seam for the cross-volume move
- 2026-10-24 — Release smoke test and resume fix
- 2026-10-24 — Checkpoint (10 commits)
- 2026-10-24 — Type shortcuts scan the storage
- 2026-10-24 — Path bar and grid view
- 2026-10-24 — Copy and move run in WorkManager
- 2026-10-24 — Gradle wrapper 9.6.0 → 9.8.0
- 2026-10-24 — Open APK and other file types in external apps
- 2026-10-24 — Rename and share from the selection bar
- 2026-10-24 — Rename the app to "Zettai Explorer" (name, package and applicationId)
- 2026-10-24 — Trash screen and retention
- 2026-10-24 — File operations: clipboard model, conflict prompt, trash, application scope
- 2026-10-24 — PDF reader: platform `PdfRenderer`, pages rendered on demand
- 2026-10-24 — Video player: Media3 with our own controls
- 2026-10-24 — Thumbnails and image viewer: Coil, Navigation 3, viewer fed by the explorer
- 2026-10-24 — First slice: dependencies kept minimal
- 2026-10-24 — Product scope: file manager + gallery, phased
- 2026-10-24 — All-files access, personal APK
- 2026-10-24 — Tier T1, minSdk 34, phone + tablet
- 2026-10-24 — Stack (sources: developer.android.com AndroidX stable channel, AGP notes, kotlinlang.org, Coil GitHub)
- 2026-10-24 — Built-in viewers incl. PDF; internal trash; swappable styles
- Pending (Room 2.8 vs 3: closed, Room 3)
