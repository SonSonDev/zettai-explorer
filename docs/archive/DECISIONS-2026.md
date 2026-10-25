# Decision log — archive 2026
Entries moved out of `docs/DECISIONS.md` to keep it short, newest first, unchanged.

## 2026-10-25 — Saved navigation back stack
- Bug (found while checking the trash in dark mode): the back stack was a `remember { mutableStateListOf() }`, lost whenever the activity is
  recreated (light/dark switch, rotation, font size, language), so the app fell back to the explorer from the trash, the settings or a viewer.
- Fix: `Screen` keys are `@Serializable` `NavKey`s and the stack is Navigation 3's `rememberNavBackStack`, saved like `rememberSaveable`
  state. No new dependency (kotlinx.serialization was already there).
- After a process death the viewer entry comes back with an empty list (the explorer's listing is not saved) and closes itself, as it already
  did when nothing was left to show; the explorer itself restarts at the storage root (unchanged, not part of this fix).
- Checked on an API 36 emulator (release): the trash through a dark switch, the settings through a rotation and a 150 % font, the media viewer
  (same item, "2 / 4") through a dark switch and a rotation, a process kill. No unit test: the behaviour is the platform's state saving.

## 2026-10-25 — Default text colour set at the theme root
- Bug (developer): in dark mode the file name in the PDF viewer was dark text on a dark bar. Cause: the app has no `Surface` at its root, so
  any `Text` or `Icon` outside a Material container kept the default content colour, black. The PDF screen was the one that showed it.
- Fix: `ZettaiExplorerTheme` provides `LocalContentColor = onBackground` around the whole app, so every screen reads in both modes.
- Checked on an emulator (release, dark mode): the PDF viewer's bar and the page count. Rule going forward: check each new screen in dark
  mode, not only the explorer.

## 2026-10-25 — Own side drawer, 150 ms
- Decision (developer): the drawer took too long to open and close once the finger was released.
- Why: Material's `ModalNavigationDrawer` settles with a spring (about half a second) that this version of the library does not let us change
  (`MotionScheme` and the drawer's motion spec are internal). `PhoneDrawer` is now a small drawer of our own: an `Animatable` progress
  following the finger, a 150 ms ease on release (`Motion.DrawerMillis`), a fling above 800 px/s decides the direction, else the half-way point;
  scrim, tap outside and Back to close, `ModalDrawerSheet` for the look. Replaces the "drawer duration is library-fixed" note below.
- Checked: unit tests, lint and release build; then on an API 36 emulator (release): button, scrim tap, Back, fast swipes both ways,
  slow drags either side of half-way, dark mode. All settle in the expected state.

## 2026-10-25 — One media viewer with player controls and actions
- Decision (developer): fix the video appearing without a transition, add basic player controls (previous, next, double tap on the right or
  left to skip), swipe between a video, an image and a video, and edit the file from the viewing screen (delete, favourite, etc.).
- Decided by me: the images and videos are one viewer with one pager (the two old screens are gone); the skip is 10 seconds (not asked);
  the actions are Favourite, Tags, Share, Rename and Delete with undo ("etc."); cut and copy are left out (they need a destination).
  Previous and next are the neighbouring items of the pager. A video starts by itself when its page settles.
- Why the video had no transition: it was drawn on a surface view, which lives outside the screen's own layer and is not faded or moved by
  Compose. It is now drawn on a texture view, with the video's first frame under it (which also fills the neighbouring pages while swiping).
- One ExoPlayer for the whole screen, reused: creating one per page would load several decoders while swiping.
- `MediaViewerViewModel` keeps its own list (a snapshot of the explorer's media when it opens) because its edits must not go through the
  explorer's state, which is not on screen; `AppRoot` reloads the explorer when the viewer closes if something changed.
- Tested: the view model on temp files (11 tests). On an emulator with two videos recorded there (no video file exists on this machine);
  the double tap needs two taps less than 300 ms apart, which `adb input tap` alone cannot do (each call costs more), so two overlapping
  `input` processes were used.

## 2026-10-25 — Faster animations
- Decision (developer): speed up the animations. The app defines none of its own: the slow ones were Navigation 3's default transitions
  between screens. `AppRoot` now gives `NavDisplay` short ones (`Motion`: 150 ms in, a slide of an eighth of the width with a fade; 90 ms out;
  the same for going back and for the predictive back), in line with the 150 to 250 ms of `docs/DESIGN.md`.
- Not changed: the open and close of the side drawer, the dialogs, the menus, the ripples and the snackbars keep Material's own
  durations (the drawer's was fixed inside the library; replaced by an own drawer the same day, see "Own side drawer, 150 ms"); the phone's "animation scale" setting (Developer options) still applies to all of it.
- Checked: opening and closing Settings, Trash and Rules still works (explorer back each time). The speed itself was not measured in
  milliseconds, only judged by the values.

## 2026-10-25 — Icons and clearer differentiation (developer found the UI "not top")
- Decision (developer): add icons and tell the elements apart better. Icons: drawn by hand in the code, thin line (rejected: Material
  Icons Extended, a new dependency in a heavier style that clashes with Ma). Differentiation: icons tinted by kind of file in soft
  tones of the Ma palette, text kept neutral (rejected: grey-only icons, too discreet; one strong colour per type, a break with the
  chosen direction).
- Done: `Glyphs` (20 icons), `TypeTints` per theme and mode, type icons in rows and grid (the icon stays under a thumbnail that cannot
  load, which replaced a text label "VID"), bold folder names, icons in the drawer, chips, tablet pane, menu, Settings, empty states,
  and an icon-over-label selection bar. A test (`MaContrastTest`) now guards the contrast of the text and of every icon tint.
- Not done: icons in the trash selection bar, the dialogs and the rules screen; a section header between folders and files.

## 2026-10-25 — Checkpoint after the settings page
- Found: every dependency is at its latest stable version (checked 2026-10-25 on Google Maven, Maven Central and services.gradle.org).
  No TODO; 381 tests green before this change; `BrowserViewModel.kt` at 399 lines (extract before the next addition);
  `BrowserViewModelTest.kt` at 747; `BRIEF.md` does not yet say phase 2 is done nor list the loss of the organisation data (now
  covered by the export) among the risks; `DESIGN.md` still describes the first style's tokens. Nothing has run on a real phone yet.
- Decided: the developer asked for a folder picker in Settings in place of choosing among the proposed corrections, so only that was
  done. Still proposed, not done: the BRIEF and DESIGN doc fixes, extracting code from `BrowserViewModel`, splitting its test, the
  Gradle 10 notice, the zoom deprecation.

## 2026-10-25 — Folder picker for the excluded folders
- Decision (developer): choose the folders to exclude by selecting them, not only by typing a path. A picker in the Settings page.
- Built: `FolderPickerDialog`, `PickerState`, and in `SettingsViewModel` `openPicker`, `pickerOpen`, `pickerUp`,
  `pickerToggleCurrent`, `closePicker`; `parentInPicker`. The dialog shows the mounted storages, then sub-folders; it excludes or
  stops excluding the folder shown and marks the excluded ones. The typed path stays as a second way.
- Rejected for now: an "exclude" action in the explorer's selection bar (the developer chose the Settings picker).

## 2026-10-25 — Settings page and excluded folders
- Decision (developer): a Settings page. "Appearance", "Export my data" and "Import data" move into it (the explorer's overflow menu
  keeps Sort, Hidden files, Grid view, Rules and Trash, which are used often, and gains "Settings"). New feature: excluded folders.
  They are skipped by every scan: the Images / Videos / PDF / APK shortcuts, the search by name and by tag, and the run of a sort
  rule. Never by browsing: an excluded folder can always be opened. A folder is added from Settings by typing its path.
- Decided by me: an exclusion only prunes what lies strictly below the folder a scan starts from, so searching from inside an
  excluded folder (or from the folder itself) still works. A typed path is relative to the internal storage, or absolute for a card;
  it must be an existing folder on a mounted volume, so a typing mistake is refused instead of silently excluding nothing. Exclusions
  follow a rename or move made by the app, like favourites and tags, and are kept when their folder is missing. They are stored in
  the database (schema 4, automatic migration with its test) and are part of the export and the import (an older file simply has
  none). The files themselves are never touched.
- Built: `Screen.Settings` with `SettingsScreen` (the former Appearance dialog is gone, its radios are the first section), `SettingsViewModel`
  (now also the exclusions and the typed-path validation `resolveExcludedFolder`), `ExclusionStore` and schema 4, `exclusionsFor` /
  `isExcluded`, `FileSource.scan(excluded)`, tag search and rule runner honouring them, the backup file's `excluded` list (the
  version stays 1: an older file imports with none, an older app importing a newer file ignores the key), the import message listing
  the excluded folders added. Tests: pure rules, scan on temp folders, SQL, migration 3 to 4, explorer, rules, backup, view model.
- Rejected: an "exclude" action in the explorer's selection bar for now (the developer chose typing in Settings); honouring `.nomedia`
  files (a possible later addition); hiding the Rules and Hidden-files entries behind Settings (frequent actions stay one tap away).

## 2026-10-25 — Design direction: a minimalist "Ma" theme, switchable (built)
- Decision (developer): add a minimalist, elegant interface inspired by Japanese design, and keep the ability to change theme. The
  sober style stays as another theme. Mock-ups (five artboards, phone width) were compared before any code; the developer kept the
  light paper variant with a gothic sans and indigo accent, and the sumi dark variant, as one theme "Ma" with a light and a dark mode.
- What "Japanese" means here: the principles of *ma* (a deliberate space that weighs as much as the content), restraint, one accent,
  hairline rules, asymmetry. Not the look of mainstream Japanese commercial sites, which are often dense (a point several sources
  agree on: see `docs/DESIGN.md`). References looked at (second-hand, the sites were not opened): Utrecht, Monolith, Muji and Uniqlo
  web design-system summaries.
- Consequence: a theme becomes a full package (palette light and dark, type scale, shapes, spacing, motion) instead of the six size
  tokens of `UiStyle` plus one hard-coded colour scheme; a setting chooses it. The setting needs a stored preference (DataStore 1.3.0,
  planned) — approved by the developer and added, see below.

## 2026-10-25 — Side drawer on the phone
- Decision (developer): on a phone, the same panel as the tablet's left pane (shortcuts, Favourites, folder tree) slides in from the
  left edge as a modal drawer, opened by a menu button (replacing the empty space left of the title at the root; an extra icon next
  to the search in sub-folders, where the back arrow stays) and by a swipe from the edge. Tablets keep the fixed pane.
- Why: reaching a far folder, a shortcut or the Favourites no longer means going back to the root first.
- Note: the system back gesture of Android 14 competes with the edge swipe, which is why the button exists too. Confirmed on an emulator
  (gesture navigation): a swipe starting at the very edge is taken by the system as Back; one starting a little inside the screen
  opens the drawer. The drawer closes when an entry is chosen.
- Reshaped the same day at the developer's request: no folder tree in the drawer; the app's icon (the launcher's folder on its blue
  square) and name at the top, on one line; the entries are Favourites, the four type shortcuts, Downloads, then one entry per
  mounted volume (the internal storage first, then each card or drive). The tablet's fixed pane keeps its tree.
- Corrected after a first version that ignored the design doc (a 72 dp icon with 20 dp corners above a large title, off the scale of
  the rest): the header is one row, the icon has the list thumbnail's size and corners (the style's `badgeSize` 40 dp and
  `badgeCorner` 8 dp, so a future style changes it with the rest), the name is `titleLarge`, on at most two lines.
- Built: `PhoneDrawer` (`ModalNavigationDrawer` around the explorer, hosting `DrawerPanel`), `BrowserContent` choosing between
  the fixed pane (two panes) and the drawer, a menu button in `BrowserTopBar`, the swipe off while selecting or searching.
- Built the same day: `UiStyle` extended into a full theme; `MaStyle`; Sober kept as the second theme; "Appearance" dialog; DataStore
  Preferences 1.3.0 (AndroidX, version read on Google Maven that day) added with the developer's agreement. Defaults: theme Ma, typeface
  Zen Kaku (the developer chose "both, switchable" for the typeface). The stored choice is read before the first frame.
- Typeface: Zen Kaku Gothic New (SIL Open Font Licence 1.1, no reserved font name in its copyright line), Regular and Medium cut to
  Latin and the accented letters with fontTools (2.3 MB each down to about 28 KB each, APK +0.3 MB); the licence text is kept in
  `docs/licenses/ZenKakuGothicNew-OFL.txt`. Kana and kanji are not included (the interface has none; the phone's font would show them).
- Found and fixed while checking at a 200 % font: rows had a fixed height and cut the details line; they now use a minimum height and
  grow (this also fixes the sober theme).
- Finished the same day after looking at every screen: the grid shows the folder drawing too; tags are drawn in the accent colour;
  a favourite shows an accent star on its row; the trash rows share the explorer's row look (a minimum height that grows with the
  font, hairline, accent bar), which also fixed the trash's fixed row height. The viewers keep a black ground (images, video) or a
  white page (PDF) in both themes on purpose.
- Tested: the settings store on an in-memory data store (the file-backed one replaces its file by a rename that fails on a Windows
  host); the real file on an emulator (the choice survived a force stop).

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

## Pending (closed 2026-10-25)
- Room 2.8 vs Room 3: Room 3.0.3 was chosen with the favourites (see DECISIONS.md, "Favourites: framed and built").
