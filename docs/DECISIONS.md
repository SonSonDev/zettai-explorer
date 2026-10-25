# Decision log
One entry per decision, newest first. A decision is only changed by a new entry that supersedes it.
Not logged: visual tweaks, tuning values, reverted trials.

## 2026-10-25 — Image editor (F8)
- Developer's request, from the viewers: an editor for images (crop, resize, edit) and one for videos (trim, resize, GIF conversion, edit), with
  simple extras recommended. Order chosen: the image editor first, then the video editor, then the GIF conversion.
- Saving: a copy next to the original by default ("name (1).ext"), with a "Replace the original" option that sends the old file to the trash with an
  undo (the developer chose "copy by default + replace option"). The copy keeps the original's date so it stays next to it in the Gallery.
- Scope of the first image editor: crop, rotate, flip, resize, then light and colour, preset filters, blur or pixelate a zone, and a "without
  location" switch (all four extras chosen). No new dependency: `Bitmap`, `Canvas`, `ColorMatrix` and the platform's `ExifInterface`.
- Replacing a picture in place changes its date to now (so thumbnails are rebuilt); a copy keeps the original's date. Coil caches pictures by
  path and size, not by date, so the app empties its memory cache after a replace or an undo (`AppContainer.forgetPictures`).
- Each opening of the editor gets its own session id in `Screen.ImageEditor`, so a second opening of the same picture starts fresh; the editor
  releases its bitmaps when it closes (not on a rotation). The picture sits in a 24 dp margin: handles at the screen edge were swallowed by
  the system's Back gesture (found by testing).
- E2 (colour): sliders and filters are one 4 x 5 colour matrix (`domain/ColorAdjust`, pure and tested), filter first then the sliders. The preview
  draws the bitmap through a Compose `ColorFilter` with that matrix (no bitmap is rebuilt while a slider moves) and saving applies the same matrix
  with a `Canvas` and `ColorMatrixColorFilter`, so what is seen is what is saved. Filters are chips, not thumbnails (no cost per filter, the picture shows it).
- E3 (hide a zone): zones are fractions of the turned picture (so they follow turns and flips like the crop) and are applied before the crop, at full
  resolution when saving; the preview applies them to the 1600 px preview only when the zones or the turn change. Pixelate and box blur are pure
  functions in `domain/Redact` (three-pass blur, no `RenderEffect`/RenderScript, which are not for software bitmaps). Strength is a sixth of the zone's
  shorter side so hiding does not depend on the picture's size. No move or resize of an existing zone yet (undo and redraw).
- E4: "Remove the location" reuses `ImageEditor.save(withLocation = false)` (the JPEG metadata copy already skipped the GPS tags then) and is offered only
  where it means something (a JPEG with a place); it is not a history step (a setting of the save, like the format). The details panel reads the
  metadata with the platform `ExifInterface` and `MediaMetadataRetriever` (no new dependency) on the IO dispatcher when opened, and shows the place as
  text only (no map button: the app has no network and hands nothing off for now).
- V1 (video editor): added `androidx.media3:media3-transformer` 1.11.1 (2026-10-25; checked that day: latest stable on Google Maven, 1.12.0 exists only as
  an alpha; same release train and repository as the player already used, Apache-2.0, Google; it brings `media3-effect` and `media3-muxer`). The developer
  approved it. The export is a WorkManager foreground service like the paste (data sync type, progress and Cancel in the notification) because a video
  export can take minutes and must outlive the screen; Transformer's calls run on the main thread (its looper), the encoding on the codec's threads. The
  job travels as plain values in the work's input data, the video is written under a hidden ".part" name and `VideoExportFinalizer` (tested) puts it
  in place, never overwriting. A replacement has no in-app Undo (the editor is closed by then): the original is in the trash. Output is always MP4
  (H.264/AAC), whatever the source. Trim handles keep a 32 dp side margin (the Back gesture swallowed them at the edge, as with the image crop).
- V2 (video to GIF): no library: `data/video/GifEncoder` (GIF89a, per-frame 256-colour local palette by median cut on 5 bits a channel, GIF LZW with a
  stamp-cleared dictionary), tested by decoding its output with the JDK's `ImageIO` GIF reader (a random picture of 200 colours exercises the table
  filling and the clear codes). Frames come from `MediaMetadataRetriever.getScaledFrameAtTime` at the GIF's size, one at a time, so memory stays
  small; it is slow (a seek and a decode per picture) but simple, and the export is in the background anyway. A hard limit of 300 pictures keeps
  files reasonable; a GIF never replaces the video (a GIF in place of a video would lose it, and "Replace" would be a trap). The same work request,
  notification and finalizer as the video export, told apart by `gifFps` in the job.
- Preview of the part kept (asked by the developer: "play the video before saving to confirm it starts and stops where I want"): the editor checks the
  player's position every 25 ms and pauses at the end handle's position, then seeks to it so the last picture of the cut stays on screen (a 250 ms
  check overshot, and jumping back to the start hid the very picture the user wants to judge). One press always starts from the start of the part.
- V3 (speed): Media3's `SpeedChangeEffect` for the picture and `SpeedChangingAudioProcessor` (a constant `SpeedProvider`) for the sound, no extra
  dependency; the preview uses `setPlaybackSpeed`, so the position the stop check reads stays in media time. Six fixed speeds (0.5 to 4 times), not a free
  slider: fewer choices to decide among and no odd values for the audio processor. The GIF mode ignores the speed for now.
- Not editing GIFs (animated); videos come with the video editor, which needs Media3 Transformer (to approve) and a GIF encoder written in the app.
- Slices: E1 base (crop, rotate, flip, resize, save), E2 light, colour and filters, E3 hide a zone, E4 location switch and details panel.

## 2026-10-25 — Gallery (F9)
- Developer's call: a Gallery of all media, with the Timeline, Folders and Collections views behind one selector, favourites, tags and
  exclusions working in it; collections are groups of folders (e.g. `DCIM/Screenshots` + `RetroArch/screenshots`), made from the Folders
  view by selection and from the Collections view with "+"; entered from the drawer, the tablet pane and the chips.
- Source: MediaStore (platform API, no dependency) rather than walking folders: instant, with the date taken, on tens of thousands of
  files. The rule "the file system is the truth" stays: rows whose file is gone are dropped, and the app asks the index to rescan what it
  moves, copies or deletes. Rejected: a folder walk (about 4 s per 50,000 files and no date taken), and an index of our own (a second copy
  of the truth to keep in step).
- A separate screen with its own ViewModel (`Screen.Gallery`), not one more mode of `BrowserViewModel` (already 375 lines and full of
  view flags); it reuses the grid cell, the selection actions and the viewer. The viewer takes the Gallery's list through
  `Screen.Media(path, fromGallery)`.
- Collections include sub-folders and apply the exclusions (decided, conventional: `DCIM` should cover `DCIM/Camera`).
- Hidden files and folders (any dot-prefixed step) never show in the Gallery, and there is no toggle: it keeps the Gallery independent of
  the explorer's state. To add one later if wanted.
- `MANAGE_EXTERNAL_STORAGE` alone was enough to read the whole MediaStore on an API 36 emulator (the permission was granted with `appops`, as
  the gate's settings screen does); to confirm on the real phone.
- Layouts (developer's request, to do after G1): square grid (default), justified-row mosaic, masonry, large single column, with pinch density and
  a month and year zoom as candidates; the layout is a setting and a pure function of the entries and the width, so each one is unit-tested.
  Slice G6.
- G2 (done): the Gallery selection offers Share, Favourite, Tags and Delete only. Cut, Copy and Rename are left out because the clipboard and the paste live
  in the explorer and a Gallery cannot be pasted into; `SelectionBar` gained `clipboardActions` to hide them. A tag search field was replaced by
  tag chips (no typing, same `refineGallery` rule: ignoring case and accents). `MediaIndex.rescan` waits for the scanner (5 s at most) after a
  delete or an undo so the next read is right. Checked: an "Undo" tapped after the snackbar had gone does nothing, as in the explorer.
- G3 (done): a folder is an album of the files directly inside it (a sub-folder is another album), found from the media paths, not by listing
  the disk. The kind, favourites and tag filters apply to the folders view too, so the counts answer "how many of these are in that folder". The
  selector has two segments until G4 adds Collections. Albums with the same name are told apart by their parent's name.
- G4 (done): a collection is two tables (`gallery_collection`, `collection_folder`, database version 5, automatic migration, hand-built v4 test file). Deleting a
  collection removes its folders first, then it (no foreign key, so it does not depend on the driver enabling them). A collection is a set of
  folder paths: its media are what lies in or below them, so a folder renamed by the app is followed through `FileOperations.onMoved`. Names are
  unique ignoring case and accents: making one with an existing name adds to that one. The export keeps collections by name (ids are not
  stable) and the import merges folders into a collection of the same name; it counts only collections created. The folder picker of the
  settings page became `FolderPickerModel` + a dialog with its words as a parameter, shared with the collections (excluding folders
  behaves as before). Found by tests, fixed: the controller publishes as soon as it is built, so it must be declared after the fields
  `publish()` reads; and a new collection must be waited for before opening it.
- G6 (done): the layout (Grid, Mosaic, Masonry, Column) and the picture size (Small, Medium, Large) are two settings in the DataStore, read
  into `GalleryState` and written in the background, so they hold for every timeline. The size is a menu, not a pinch: it can be tested and
  a gesture can come later. The mosaic is computed by a pure function (`mosaicRows`, tested: rows fill the width exactly, the last row is not
  stretched); the masonry uses the platform's `LazyVerticalStaggeredGrid`, the grid `LazyVerticalGrid`, the mosaic and the column a
  `LazyColumn`. A picture's shape (`displayAspect`) comes from MediaStore's width, height and orientation and is held between 0.4 and 3.
  Rejected: a justified layout built from the real image files (slow, and the index already knows the size).
- G5 (done): two panes only for Folders and Collections, where a list of places has a natural "detail"; the Timeline view stays one pane because
  more columns already use the width. The window width test is the explorer's (`TwoPaneMinWidthDp`, 720). In two panes "folder" and "collection"
  in the state mean "the one chosen", not "opened", so Back, the title and the arrow differ (`sideBySide` in `GalleryContent` and the Back handler).
  The date scroller is a handle (not a full-height strip) so it does not cover the pictures' right edge; it hides 2.5 s after the list stops and is
  not drawn under 30 items. Month names come from `java.time.Month` in the phone's locale (`DateTimeFormatter.ofLocalizedPattern` does not exist on
  Android). One `ScrollBridge` adapts a `LazyListState`, a `LazyGridState` and a `LazyStaggeredGridState`; the day under the thumb comes from
  `groupIndexAt` (tested). A pinch for the size and a zoom by month and year are still not done.
- Slices: G1 Timeline, G2 favourites and tags, G3 Folders, G4 Collections (database version 5), G5 tablet and date scroller, G6 layouts.

## 2026-10-25 — A rotation no longer pauses the video
- Found on an API 36 emulator with a generated H.264 and H.265 video: after a rotation the position was kept but the video was paused,
  against the spec. Cause: a rotation stops the screen before tearing it down, the stop pauses the player, and the save made on teardown read
  `playWhenReady`, which was already false.
- Fix: `MediaPlayerState.playingWhenStopped` records `playWhenReady` at the stop (before the pause) and is cleared at the next start; the save
  uses it first. Playback still pauses when the app goes to the background (explicit resume, unchanged).
- No unit test: the logic sits in the Compose lifecycle around an ExoPlayer, which a JVM test cannot drive. Checked by hand instead on an
  API 36 emulator (the first one was 94 % full and refused the install): a playing H.264 video kept playing through a rotation, 0:09 to 0:13.

## 2026-10-25 — Large PDF measured on a real phone
- Xperia XZ2 Compact, debug build 0.2.1: a generated 600-page, 9.3 MB PDF (text plus 300 small rectangles per page) opens at once and renders
  page by page. After about 90 fast swipes (page 307) the app held up with no crash; native heap peaked at 182 MB then fell back to 123 MB and
  graphics stayed at 130 MB, so memory is bounded, not leaking.
- Smoothness is the weak point: during fast swipes 39 % of frames were janky (median 30 ms, 90th percentile 93 ms). Debug build, scripted
  swipes and heavy pages overstate it, so not acted on.
- Then (developer): tried by hand on the phone, the PDF reader feels very good. No change to the renderer.

## 2026-10-25 — Image zoom about the fingers
- From the checkpoint: `rememberTransformableState` without a centroid is deprecated. The new form gives the point between the fingers, so
  the zoom now keeps that point in place, and a double tap zooms on the tapped point (it used to zoom on the centre).
- Bug fixed on the way: the pan was multiplied by the scale, so at 5x the image moved five times faster than the finger.
- Then (developer): the double tap animates, `Motion.ZoomMillis` = 200 ms with the usual ease (a little longer than a screen's 150 ms,
  the change of size is larger). Scale and offset are interpolated together, which keeps the tapped point in place all the way; a pinch
  cancels the animation. The phone's animation scale applies (at 0 the zoom jumps, as before).
- The arithmetic is a pure function (`Zoom.transformed`, `Zoom.lerp`, `ZoomMath.kt`) with unit tests. On the emulator a double tap needs the second
  tap 40 to 300 ms after the first: `input tap & sleep 0.15; input tap` in one device shell does it.

## 2026-10-25 — Checkpoint after the media viewer and the drawer (10 commits)
- Found: every dependency at its latest stable version (checked 2026-10-25 on Google Maven, Maven Central, services.gradle.org); the
  Gradle 10 notice is gone. 404 unit tests green; lint: one expected `ScopedStorage` warning; no TODO; no secret in git.
  `rememberTransformableState` (ZoomableImage) is deprecated. `BrowserViewModel.kt` 399 lines, `BrowserScreen.kt` 392,
  `BrowserViewModelTest.kt` 747. SPEC F6 and F4 statuses were stale, BRIEF did not say phase 2 is done nor list the organisation data
  among the risks, DESIGN still described the type capitals. Version 0.2.0 is on the developer's phone; nothing newer, and no check
  on a real device is recorded.
- Decided (developer): fix the docs (done: SPEC F4, F6, F1 wording; BRIEF status and risk row; DESIGN note; six entries archived).
- Deferred: the zoom deprecation, extracting code from `BrowserViewModel` and `BrowserScreen`, splitting the test file, a check on the
  real phone.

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

## Archived entries
Moved unchanged to `docs/archive/DECISIONS-2026.md` (2026-10-25); read it when one of these topics comes up.
- 2026-10-25 — Checkpoint after favourites
- 2026-10-25 — Favourites: framed and built
- 2026-10-24 — Search measured; one optimisation tried and dropped
- 2026-10-24 — Phase 2 starts with a search, without a database
- 2026-10-24 — Several storage volumes (SD card, USB drive) with a trash per volume
- 2026-10-24 — Tablet layout: folder tree and content side by side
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
