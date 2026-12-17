# Decision log — archive 2026
Entries moved out of `docs/DECISIONS.md` to keep it short, newest first, unchanged.

## 2026-11-12 — New file, and editing any extension as text
- Asked by the developer ("create files and edit them whatever the extension"). Chosen (asked) for the entry point: an **"Edit as text" action in the selection bar's More menu**, one file at a time. Rejected: sniffing the content on a tap (changes what a tap does and reads every unknown file), an editable list of extensions (a settings page for an occasional need).
- Decided without asking: "New file" reuses the New folder dialog and coordinator (`NewFolderPrompt.file`), so one set of name rules; the new empty file opens in the editor at once; saving over an **empty** original skips the trash (an empty file is not worth restoring).
- Not doing: templates, creating from the Gallery or a result list, a file picked by content type.

## 2026-11-12 — Text files can be edited (≤ 1 MiB)
- Asked by the developer. Chosen (asked): editing only when the file is read whole (≤ 1 MiB); larger files stay read-only (alternatives rejected: 5 MiB limit, no limit: a Compose text field gets slow and a cut file would lose its end).
- Decided without asking (conventional): same safe save as the song tags (hidden `.name.part`, read back, old version to the trash, so each save leaves one restorable copy in the Trash for 30 days); charset kept (UTF-8 or Latin-1; a Latin-1 file refuses characters it cannot hold instead of silently switching to UTF-8); the first line break (LF, CR LF, CR) is written back everywhere, so a file with mixed breaks is normalised; unsaved changes asked on Back.
- Not doing: search, undo history beyond the field's own, syntax colours, line numbers, big files. Checked by 8 unit tests of the pure parts and on an emulator (see CHECKS.md); not checked: a Latin-1 file, a file over 1 MiB through the UI, a failed save, a card volume, tablet.

## 2026-11-12 — Video resume: automatic, long videos, kept across launches
- Asked by the developer among three behaviours; chosen: automatic (no question), for videos of 2 minutes or more, remembered between launches (the others: only while the viewer is open, or a "Resume at 12:34?" prompt).
- Rules in `domain/VideoResume.kt` (9 unit tests): remembered between 10 s and 95 % of the length, restarts 3 s earlier, 50 videos kept newest first. Stored as one string preference (`video_resume`, lines `ms<TAB>path`) in the existing settings file: no new library, no database change (a table would have needed a migration for a list this small). A path with a line break is not kept.
- Saved when a video page goes away, when the viewer closes and on `ON_STOP`, through the application scope. Known limit: keyed by path, so a rename or a move forgets the place; a process killed while the video plays keeps the place of the last save, not the last second.
- **Not verified on screen**: no playback on the emulator (see the previous entry); only the pure rules are tested.

## 2026-11-12 — The video player: an empty picture, one bar, a sheet, gestures
- Asked by the developer ("improve the layout of the video player", then "declutter and add nice features, propose"). A survey of current players (MX Player and VLC for gestures, Media3 1.10 and 1.11 for the building blocks) fed a first proposal; the first build (a play disc in the middle, a seek row with speed and fit chips, five visible actions, a column on the right in landscape) was **rejected by the developer**: "not a fan of controls in the middle of the video", "all the buttons directly visible, not a fan". The retained direction, chosen among three: one thin bottom bar plus a sheet of actions (the other was "gestures first, almost no button").
- **Added the same day** (the developer saw the status bar over the picture when the controls were hidden): the system bars are hidden and shown with the controls (`WindowInsetsControllerCompat`, transient bars by swipe, restored on exit), and their icons are set light while the viewer is open. Alternatives not kept: hiding only the status bar, a translucent scrim under it.
- **Done**: no control over the picture; controls hide after 3 s of playback; a 2 dp progress line at the bottom; one bottom bar (play, position, seek bar, duration, "more"); the actions sheet (speed, fit or fill, then favourite, tags, share, frame, edit, rename, delete); gestures: double tap (+-10 s, existing), hold for 2x, vertical drag for brightness (left) and volume (right), pinch for fit or fill. Previous and next buttons removed (the swipe between pages does it).
- **Reverses** the "Not doing: a speed control" of SPEC F4b (2026-10-25): the developer asked for it. Still not done: choosing the skip length, picture-in-picture, a loop, a mute button, resuming where a long video stopped, rotating by a button.
- Why a vertical swipe up does not open the sheet: the vertical drag is the brightness and the volume. Libraries: none added (`MediaPlayerState` gained a speed, a hold boost and a fit; `DeviceLevels` reads and sets the window's brightness and the media volume with platform APIs; the pure rules are in `domain/VideoPlayback.kt`, 8 unit tests).
- **Not verified**: the playback itself, the auto-hide, the hold, the drag and the pinch were never seen working. The emulator's H.264 decoder (`c2.goldfish.h264.decoder`) fails in `MediaCodec.queueInputBuffer` for every video, an ordinary H.264 + AAC test file included, before and after a restart of the emulator and with the previous build too, so the app shows "This video cannot be played". Only the layout (bar, sheet) was checked on screen, in portrait and landscape, on the first design; the final one (bar, hairline, sheet) was seen portrait only for the bar. To check on a real phone or another emulator image before relying on it.

## 2026-11-12 — Checkpoint after the explorer basics, the buttons and the modals (124 commits, 17 in this session)
- **State**: 900 tests and the lint green, no TODO, no secret in Git, no open question, no permission added in the session. Versions checked online that day (Google Maven and Maven Central): everything current except three patches, `navigation3` 1.2.0 to 1.2.1, `ksp` 2.3.12 to 2.3.13 and `jaudiotagger-kt` 1.0.0 to 1.0.1 (published 2026-11-09). Kotlin 2.5.0-RC and AGP 9.6.0-alpha are not stable. Security advisories were not searched, only the versions.
- **Done now (docs)**: the sentences that told how a feature was checked were moved from `SPEC.md` to `CHECKS.md` where they stood outside parentheses, and the status parentheses of the six features of 2026-11-11 and 2026-11-12 were reduced to a pointer (SPEC 91.6 KB to 83.7 KB: about 8 %, not the 23 % first estimated, because most checks are written inside parentheses and cutting there would have swallowed behaviour). `DECISIONS.md` went from 518 to 170 lines: the 41 entries of 2026-10-31 and before are in `docs/archive/DECISIONS-2026.md`, listed in its index. A first automatic cut of the SPEC left orphan lines (hard-wrapped paragraphs were taken for separate blocks); it was undone and redone with a rule that keeps a lower-case line with the paragraph above.
- **Deferred, to ask one at a time**: (1) the three dependency patches, `jaudiotagger-kt` after reading its notes and a tag-editing test; (2) dead code left by the breadcrumb (`onPickerUp`, `GalleryCollectionsController.pickerUp`, `FolderPickerModel.up` and `SettingsViewModel.pickerUp`, used only by tests) and three unused strings (`picker_up`, `archive_title`, `archive_up`); (3) splitting `BrowserBars.kt` (504 lines: the dialogs to a `BrowserDialogs.kt`) and `GalleryCollections.kt` (446); (4) pulling the pure logic out of the screens to test it (the breadcrumb's steps, the tags filter, `selectedBytes`); (5) a check of the sheets, the collection page and the dialogs on a tablet-size window, in landscape and at a 200 % font.
- **Done after the report (same day)**: the dead code of the old "Parent folder" row was removed (`onPickerUp`, `pickerUp` in both view models, `FolderPickerModel.up`, `domain/FolderPicker.parentInPicker` and its three tests) with the unused strings `picker_up`, `archive_title`, `archive_up`; tests, lint and the debug build green.
- **Done after the report (same day)**: `navigation3` 1.2.0 to 1.2.1 and `ksp` 2.3.12 to 2.3.13 (patch releases, versions checked online that day on Google Maven and Maven Central; same publishers, same licences); tests, lint and the debug build green. `jaudiotagger-kt` 1.0.0 to 1.0.1 (7 commits, read on GitHub: two new tag fields the app does not use, a simplified FLAC header check, hardened APE and WavPack parsing, build changes; no change to the API the app calls). The existing real-library tests (`JaudiotaggerTagEditorTest`, 9 tests: MP3 and WAV fields, clearing, sound untouched, covers) pass on 1.0.1. Not tested: FLAC, APE and WavPack files with the real library (no fixture), tag editing through the UI on an emulator.
- **Checked after the report (same day)**: the Gallery on the phone emulator resized to 1280 x 800 dp (`wm size`, `wm density 160`, debug build) and then at a 200 % font scale: the home with the fixed pane, the Gallery's Folders and Collections two panes, the "Add to a collection" sheet (centred at 640 dp, with the keyboard open the field and Cancel stay visible), "New collection", the "Manage the collection" page and its folder picker sheet: nothing cut, no overlap. Finding (nice), fixed the same day: on a wide window the Manage page's fields and rows stretched over the whole width; the content is now a centred column capped at 640 dp (checked at 1280 x 800 and on the phone size, unchanged there). The tags panel, the delete question and the name-clash question were checked later the same day at 1280 x 800 dp (debug build): all three centred and complete; the filter "OY" kept "voyage" and offered Create with the keyboard open (field and Done still visible); the delete question read "222 B. You can restore them from the Trash."; the clash question showed both files with size and date, the three choices and "Apply to the other clash" (Skip for all left the folder unchanged); the selection bar spans the width. Not checked: a real tablet, those three at a 200 % font.
- **Done after the report (same day)**: `BrowserBars.kt` (504 to 248 lines) lost its dialogs to `BrowserDialogs.kt` (277), and `GalleryCollections.kt` (446 to 145) lost its dialogs and the manage page to `GalleryCollectionDialogs.kt` (329); code moved unchanged (three `private` values made `internal`), tests, lint and the build green. The pure logic of three screens was pulled into `domain` with 15 unit tests (`pickerSteps`, `filterTags`, `canCreateTag`, `selectedBytes`); behaviour unchanged. Nothing is left from the report except the points under "To watch".
- **To watch**: the explorer's sort and view went back to their defaults once on the emulator (not reproduced in four later runs, nor after a reinstall; the unit tests cover the storage). If it happens on the phone, look at what writes `sort_key` and `grid_view` at start.
- Other files above 400 lines, known and left: `AppRoot` 549, `VideoEditorScreen` 542, `BrowserViewModel` 513, `BrowserScreen` 471, `Glyphs` 465 (drawings), `AudioLibraryScreen` 409.

## 2026-11-12 — Move to / Copy to in the Gallery
- Last gap of the audit (copy or move from the Gallery). Asked: after the folder is chosen, **go to the explorer** (over staying in the Gallery). The explorer already settles name clashes, runs the job in WorkManager and shows the progress and Cancel; the Gallery has none of that, and duplicating it would mean two codes to keep in step. Cost: each batch leaves the Gallery (Back returns to where it was opened). Staying in the Gallery can come later by showing the explorer's clash question and banner there.
- The folder picker of the settings page is reused (its words are passed in: title, "Move here"/"Copy here"); the same picker still serves a collection, told apart by `GalleryState.transfer`. The explorer's `moveInto` (made for the sort rules) gained `copyInto`.
- A move into the folder the files already lie in is dropped before it reaches the paste: it would otherwise ask "Replace / Keep both / Skip" for every file against itself. A copy is kept (the explorer duplicates it as "name (1)").
- The actions are in the More menu of the Gallery's bar, not in the bar itself: the same rule as the explorer's (see the entry on the More menu).

## 2026-11-12 — Four button roles in the Ma style (decided on a mock-up, not built)
- Asked by the developer: some buttons are coarse, others do not look like buttons. Cause found in the code: the ~15 filled, outlined and tonal buttons use Material's default shape, a **full pill**, the only fully round shape in an app whose theme corners are 2 dp (the theme's `Shapes` does not reach `Button`); and the ~50 `TextButton`s look like labels, serving the primary, the secondary and the destructive alike. The tonal fill nearly vanishes on the sumi ground.
- **Four roles, validated on a mock-up** (https://claude.ai/artifact/JmEQrG3eSLd6rK9mESUqkX): **primary** (filled accent, on-accent text, one per screen), **secondary** (a 1 dp outline, transparent; replaces the tonal button, which is dropped), **quiet** (accent text with a 1 dp underline, for what is done without thinking or can be undone: Cancel, Select all, Reset, Replace the original), **destructive** (an outline in the error colour; filled only for the last confirmation of a permanent deletion). All 48 dp high, 2 dp corners from the theme's shape, label medium 14 sp. A field with an action takes a 48 dp square button attached to it, at its height, instead of a floating "Add".
- States: pressed (the filled darkens on paper, lightens on sumi), disabled (a neutral fill and muted text, not only an opacity), focus (a 2 dp accent ring). Dialog and sheet footers: the quiet action on the left, the one primary on the right, naming its target.
- **Built 2026-11-12 (step 1 of the buttons and modals work):** `ui/theme/Buttons.kt` (the four roles and `FieldActionButton`); every filled, outlined and tonal button and every text button outside a dialog now uses them (about 40 sites). Dialog footers and the dialogs' own buttons come with the modal kit (step 2). Found on a screen: a framed button in a top bar overflows it and touches the screen edge, so **a top bar only holds quiet actions** ("Empty" in the trash is quiet text in the error colour, not a destructive outline). Checked on an emulator, debug build: the paste bar in light, dark and at a 200 % font, the selection bar's "All", the trash bar. Not checked: the editors' save rows, the permission screen, the audio screens, the Gallery's "New collection".
- To build as small components in the theme (`PrimaryButton`, `SecondaryButton`, `QuietButton`, `DangerButton`, a square one for field + action), no colour or size in the screens. The filled, outlined and tonal buttons change at once; the text buttons are reclassed one by one, modals first (with the modal kit above). The Sober and Ink styles take the same roles with their own corners (Ink: square). Contrast to check at build: text on the accent, quiet text on paper and sumi, the error outline, the disabled state.

## 2026-11-12 — Modals: a bottom sheet for lists, refined centred dialogs for questions (decided, not built)
- Asked by the developer: they dislike how lists look inside modals. Seen on an emulator (folder picker, name-clash question, tags): lists are bare text rows with no icon, chevron or separator (nothing says a folder opens), they do not look like the explorer's rows, the dialog changes height with its content (a button moved under the finger), the picker's current path is small grey text, the clash dialog stacks three buttons at different alignments with "Replace" in red although the old file only goes to the trash and says nothing about the two files, the tags dialog has a field and a separate "Add" that Enter does not trigger, and the collection "Manage" dialog is a page in a modal.
- **Chosen form (asked): a bottom sheet for the dialogs that hold a list** (folder picker, tags, add to a collection): the actions are in the thumb's reach (design rule: main actions at the bottom on a phone), more rows fit, the height is stable. **Short questions stay centred dialogs**, refined (name clash, delete, rename, new folder, go to path, properties).
- **Built 2026-11-12 (step 2a):** `ui/theme/Sheets.kt` (`ModalSheet`: a Material bottom sheet with the theme's corners on top, the page colour, a thin handle) and the folder picker rewritten on it (`FolderPickerDialog`): breadcrumb instead of the grey path and the "Parent folder" row, the explorer's `styledRow` with a folder icon and a chevron, a height fixed at 60 % of the screen for the list, a footer with the quiet "Close" and the one primary action, which names its target for Move to and Copy to ("Move here · Pictures"; a storage root is named by its storage, not by its disk folder "0"). With one storage the picker opens inside it. Checked on an emulator, debug build: light, dark, a 200 % font (the primary label wraps on two lines). **Built the same day (step 2b):** a "+" button at the end of the picker's path (not a third button in the footer, which would not fit a phone beside the primary action) opens a creation form in place of the footer (the field and a square "+" button, `imePadding`, errors written under the field), then the picker goes into the new folder; the last three destinations of a move or a copy are chips above the list (stored in the settings file, `recent_destinations`, filtered to folders that still exist), which takes a move to a known folder from 7 taps to 4. The creation and the shortcuts are offered to the Gallery's picker only (`FolderPickerModel` takes an optional folder maker, the settings page gives none). Checked on an emulator: the form, a taken name refused, a folder made and entered, a copy into it, the chip on the next opening. **Built the same day (step 3):** every dialog's footer takes the button roles (`confirmButton` primary, or destructive for a delete, a discard or an emptying; `dismissButton` quiet; a plain "Close" quiet), and the **name-clash question** is rebuilt: the two files side by side (`FileOperations.facts`, `ConflictPrompt.existing` / `incoming` / `others`), three choices with their effect on the explorer's row look, none red (Replace trashes the old file, it loses nothing), "apply to the others" only when others wait. Seen on an emulator: a dialog's text slot is the muted colour by default, which made the choices look disabled, so the facts and choices set the ink colour themselves. **Tags built the same day (step 4):** `TagDialog` is a bottom sheet: one "Filter or create a tag" field instead of a field plus an "Add" button (the keyboard's Done now creates), a `Create "x"` row when nothing matches exactly, the explorer's row look, a "carrying/selected" count on each tag when several items are selected; the keyboard opens by itself only when no tag exists yet. Checked on an emulator: the sheet, a tag created with the keyboard, the row checked with "2/2". **Collections built the same day (step 5):** "Add to a collection" is a bottom sheet (rows, then a field with its square "+" button); "Manage the collection" is a full-screen page (bar with Back, name with an attached check button, a folder count, folder rows with a cross, "Add a folder" secondary, "Delete the collection" alone at the end in the destructive style). **It is a full-screen `Dialog` layer over the Gallery, not a new route in the navigation:** it needed no change to `AppRoot`, and the folder picker and the delete question still open above it through the same `GalleryDialog` state; the price is that it is not a back-stack entry (Back closes it like a dialog). A window of its own has to set its status-bar icon colour itself (`WindowCompat`, from the page colour), found on a screen. Checked on an emulator: the dialog for a new name, the page empty and with a folder, the picker over it. **Step 6 built the same day, which completes the plan:** properties and the media viewer's details share `LabelValueRows` (a label over its value, hairlines, selectable values), and the delete question reads "Move n items to the trash?" with the size when the selection holds files only (`DeleteDialog(sizeBytes)`: the explorer and the Gallery pass it, the duplicates screen and the viewer do not), its button "Move to the trash" in the destructive style. Nothing left from this plan; open points: the tablet layout and the sheets in landscape were not checked, nor were the sheets and dialogs at a 200 % font beyond the picker.
- To build, in this order (each slice shippable alone): (1) a shared kit: dialog and sheet surface (paper, hairline, the theme's corners), a fixed footer with one primary action on the right and the secondary on the left, buttons that stack at a large font, a list row that is the explorer's row (48 dp minimum, thin-line icon, chevron for "opens", check for "chosen", hairline between rows, accent bar for a selection); (2) the folder picker: tappable breadcrumb instead of the grey path and "Parent folder", the primary button names the target ("Move here · ZSorted"), a "New folder" button, the last three destinations as shortcuts (7 taps to move to a known folder become 4); (3) the name-clash question: existing and incoming file with size and date (the newer marked), three vertical choices each with its effect, "Replace" no longer red, "apply to the n others" only when there are others; (4) tags: one field "Filter or create" above the list, a "Create "x"" row, Enter validates, a count per tag; (5) collections: "Manage" becomes a page of its own (a modal serves one decision); (6) smaller: properties as hairline label/value rows, delete worded "Move to the trash" with count and size.
- Guard-rails: rows 48 dp or more, 200 % font tested (buttons stack), contrast of secondary text 4.5:1, Back closes a sheet, a sheet never hides its own primary action behind the keyboard.

## 2026-11-11 — Go to path
- Last small gap of the audit. In the overflow menu, shown everywhere. Rules: the same as the excluded-folder path (absolute with a leading "/", no `.` or `..` steps, inside a mounted storage), with three differences: a storage root is allowed, "/sdcard" is read as the internal storage (the name people type), and a relative path starts at the **volume root** (consistent with the sort rules' destination), not at the folder shown: simple to say and predictable, at the price of a surprise from inside a sub-folder. Changeable later if wanted.
- A pure function (`resolveGoToPath`, own file) rather than widening `resolveExcludedFolder`, whose "not a whole storage" rule is the opposite of what is wanted here. A file path is "not found" for now: opening the parent and selecting the file is possible later.

## 2026-11-11 — A text viewer, native, first 1 MiB
- Found missing in the audit (a `.txt`, `.json` or `.log` left the app). Asked: **a native Compose screen** (over reusing the HTML/Markdown WebView screen, which already has a plain-text mode: it would drag in the network button and a heavier view, and look less like the app).
- **Only the first 1 MiB is read**, with a banner when there is more: a log of gigabytes must never fill the memory, and a screenful never needs it. Reading past it (paging, tail of a log) can come later if wanted.
- **Which files**: a list of extensions (notes, data, configuration, source code), not content sniffing; a file with a zero byte is refused as not text. Names with no extension (`LICENSE`, `Makefile`) still go to "Open with".
- Latin-1 fallback (as the Markdown viewer's plain text) when the bytes are not valid UTF-8; the character cut by the 1 MiB limit is dropped rather than turning a UTF-8 file into Latin-1.

## 2026-11-11 — Copy path
- Found missing in the same audit; goes in the selection bar's More menu. Works on one or many items (one path per line, list order, not tap order); the full absolute path as the file system knows it. No app message or snackbar: the system shows its own confirmation on Android 13+ (`minSdk` 34), so a second one would be noise. Not offered in the Gallery.

## 2026-11-11 — A "More" menu in the explorer's selection bar
- Problem seen on an emulator: with Properties added, the bar had eight actions, scrolled on a phone and hid Tags and Properties past the right edge with no hint. Asked; chosen **a "More" menu** (over a scroll hint, which leaves actions hidden and keeps the bar growing, and over two rows, which costs screen height).
- Kept visible: Cut, Copy, Rename, Share, Favourite, Delete (and "Folder" in a list of results). In More: Zip, Tags, Properties. The same bar is the Gallery's, so its Tags moved into More too (one rule for both). Room is left for future actions (copy path).

## 2026-11-11 — Properties of a file or folder in the explorer
- Found missing in the same audit. Asked: where to put it; chosen **an action in the selection bar** (over a long press, over the top-bar menu, which could only cover the folder shown), enabled for one item like Rename.
- A folder's size is measured by walking its tree (`FileSource.measure`), off the main thread, **after** the dialog opens, and cancelled when it closes: a big folder must not freeze the screen. It counts what is really on disk (hidden files and `.trash` included) and skips symbolic links (loops); unlike the media viewer's details, which read the media index.

## 2026-11-11 — The explorer keeps its sort and list/grid choice
- Found missing while auditing file-manager basics (see the New folder entry): both reset at every launch. Now stored in the settings file (`sort_key`, `sort_descending`, `grid_view`), **one global choice** (over one per folder: a per-folder memory needs a table and a clean-up when folders move; it can come later if wanted).
- Read once at start (`BrowseViewPrefs`, a small holder so tests keep their defaults), written on each change.

## 2026-11-11 — New folder from the overflow menu
- Asked by the developer: "I want to be able to create a new folder". The entry **"New folder" sits at the top of the overflow menu** (over a floating button, over a top-bar icon: no permanent element on screen, and the top bar is already full on a phone). It is shown only in a real folder, not on the home page nor in a list of results (nothing to create into).
- `FileOperations.createFolder` makes one folder directly in the browsed folder with `mkdir`: never overwrites or merges (a taken name, file or folder, is refused as "Taken"), same name rules as a rename (`checkName`). No sub-path ("a/b") is accepted.

## 2026-11-08 — Zip: browse, extract and create (slice 2 of the archives)
- Asked by the developer: "can we zip?" (creating), added to slice 2 on top of browse and extract (over a separate slice 4, and over zipping without browsing). Creation is **zip only**, with the platform's `ZipOutputStream` (no library).
- **Extract to a new folder next to the archive, named after it** (over asking a destination, over extracting into the current folder): no destination to choose, nothing can be overwritten (the name gets "(1)"), no name-clash questions, and the folder is built under a hidden `.name.part` name then renamed, so a stop or a crash leaves nothing half-done. A destination picker can come later if wanted.
- **A page of its own for the archive** (`Screen.Archive`), not the explorer browsing inside the archive: the explorer is built on real `java.io.File` paths everywhere (favourites, tags, selection, paste); a virtual file layer would touch all of it.
- **One extractor for every format**: a format only walks its entries (`ArchiveFormat.read`); the safety rules live once in `ArchiveExtractor`. Slice 3 adds formats by adding a reader and one line in `archiveFormatOf`.
- **Zip slip**: an entry is refused if its path has a `..` step or resolves outside the folder (checked on canonical paths, so a symbolic link cannot help); it is reported ("n items skipped"), the rest is extracted.
- **Damaged or password-protected**: the platform's `ZipFile` cannot tell, and does not check CRCs, so the content is checked as it is read and such an entry fails cleanly (it would otherwise be written as garbage). Reported as skipped.
- **Its own tracker and runner** (`ArchiveTracker`, `ArchiveRunner`, `ArchiveWorker`) rather than widening the paste's (`OperationTracker`, `PasteOutcome`, `ClipboardMode`), which are tied to cut and copy; the explorer shows one banner for whichever runs. An archive job may run next to a paste; two archive jobs do not.
- Measured: nothing beyond the checks in `docs/CHECKS.md` (no timing of large archives).

## 2026-11-08 — Markdown viewer and archives: scope and libraries
- Asked by the developer: support for `.md` files and for archives (zip, rar, 7z, etc.). Chosen one question at a time: **archives** = browse like a read-only folder and extract (over extract-only, and over also creating archives); **Markdown** = a rendered read-only viewer with a plain-text switch (over adding an editor, and over plain text only); **formats** = zip, 7z, tar and its gz/bz2/xz forms, and rar (over leaving rar out, and over zip only). Built in three slices: (1) Markdown, (2) zip browse and extract with the platform's `java.util.zip` and no dependency, (3) the other formats.
- **Library added (slice 1): `org.commonmark:commonmark` 0.32.0, with `commonmark-ext-gfm-tables` and `commonmark-ext-gfm-strikethrough`** (Atlassian's commonmark-java; BSD-2-Clause; released 2026-11-01, latest on Maven Central, checked 2026-11-08). Pure Java, no transitive dependency. Chosen over writing a parser and over a Markdown Compose renderer (heavier, a new look to maintain). Autolinks (`commonmark-ext-autolink`) left out: it needs another library.
- **Rendering as HTML in the existing `WebView` path** (over a Compose renderer): it reuses the folder-confined file serving, the light and dark handling and the network choice of F10, so a relative picture or a link to another `.md` just works. Safety: raw HTML escaped, unsafe URL schemes dropped, JavaScript off for Markdown.
- Planned for slices 2 and 3 (not decided until each starts, libraries asked then): Apache Commons Compress 1.28.0 (Apache-2.0, with XZ for Java 1.12 and its commons-io, commons-lang3, commons-codec) for 7z and tar.*; junrar 8.1.2 for rar read-only. Not doing: creating archives, password-protected, multi-volume, nested archives.
- Not decided yet: a Markdown tile or shortcut on the home page.

## 2026-11-08 — Gradle daemon pinned to JetBrains JDK 25
- `gradle/gradle-daemon-jvm.properties` (generated by `updateDaemonJvm`) is committed so every machine runs the build on the same JDK (JetBrains 25; `gradlew -v` confirmed it, the build and tests pass on it). Replaces the earlier note "JDK 21 installed".

## 2026-11-08 — Android Gradle Plugin 9.4.1 → 9.5.1
- Why: AGP 9.5.1 is the latest stable (9.5.0 and 9.5.1 listed on Google Maven on 2026-11-08); it stays within the project's approved Google toolchain. Gradle 9.8.2 already satisfies its minimum.
- Checked: `./gradlew testDebugUnitTest lintDebug` green after the bump. Release build and emulator smoke test not re-run.

## 2026-10-31 — Home page and folder tabs (F12): decisions
- Asked by the developer: a home page with the entries (Gallery, Music, Favourites; Images, Videos, Audio, PDF...) as a grid, well organised, reorderable and hideable from the settings, then "a tab system". Every choice below was made on mock-ups, one question at a time.
- **Home**: sections with live counts on the tiles (Libraries: Gallery, Music, Favourites; File types: Images, Videos, Audio, PDF, HTML, APK; Storage: the mounted volumes, Downloads, Trash), over a flat grid and over a "Resume" row of recent files (which would need a new stored list). Counts come from the system media index in one pass, refreshed each time the home opens, so they are instant but may lag a few units behind the lists, which walk the folders (chosen over a real walk for every count, about 4 s per 50,000 files, and over no counts). Hidden files and excluded folders are left out of the counts, like in the lists. Mounted volumes are always shown and are not configurable (they follow what is plugged in); the other entries are.
- **Tabs**: tabs of folders like a browser (over bottom navigation tabs and tabs inside the home), mainly to cut in one folder and paste in a far one without navigating back and forth. **Every tab starts at the home** (like a browser's new-tab page): a tile makes the tab navigate there, Back climbs up to the home, there is no special home tab. The tab strip shows only from two tabs (no height lost otherwise); "New tab" is in the overflow menu, and a "+" sits in the strip. The clipboard and the paste progress are shared by all tabs.
- **Chips, drawer, tablet pane**: the row of shortcut chips at the storage root is **removed** (the home replaces it). The drawer and the tablet pane's shortcuts read the **same list** as the home (order and hidden entries from the settings) and gain an "Home" entry; the tablet's folder tree is unchanged.
- **Settings**: a "Home" section lists the entries with a switch (shown or hidden) and a drag handle to reorder inside each section, chosen over arrows (the developer's preference); drag and drop is written by hand (no library approved), so it also gets move up / move down accessibility actions, and a "Restore the default order" button.
- Built in slices: (1) the home, its settings and the unified shortcut list, (2) the tabs. Slice 1 first, as the tabs depend on the home being the root of a tab.

## 2026-10-31 — Video editor: a trim strip and a preview of the result
- Asked by the developer: the preview was "not right". Of four possible problems the developer named two: the preview did not show the final result, and cutting was imprecise or awkward. (Cluttered layout and unstable playback were not retained.)
- Preview: it plays what will be exported (the picture cut to the crop, the sound off when removed, the speed). The crop is shown by stretching and clipping the player's surface, not by re-encoding.
- Trim: a strip of pictures with two handles and a playhead, and **previous / next picture buttons** (chosen over a zoomable strip, which would lose the overview and take far more code, and over no fine control). Seeks are made exact, otherwise a step would jump to the nearest key picture. The ten pictures are decoded exactly (not the nearest key picture), because a video with few key pictures would give ten identical tiles; they are read one after another off the main thread and fill in as they arrive.
- Not done: a layout in tabs, which the developer did not ask for.

## 2026-10-31 — "Folder" in the selection bar of the lists of results
- Asked by the developer: from the files of the type views, go to the folder that holds the file. Chosen (of three): an action in the selection bar (one item selected), over a tap on the folder line under each name or both. It is offered in every list of results (type views, search, Favourites), which are flat lists like the type views.
- The folder opens with the file selected and the list scrolled to it (`BrowserState.reveal`, consumed once the listing holds the file). Not done: Back returning to the results (it climbs from the folder, as from any folder).

## 2026-10-31 — Folders to include or exclude for each view
- Asked by the developer: for the Gallery, Music, Images, Videos, Audio, PDF, HTML and APK, include or exclude folders. Decided with the developer, one question at a time: the global exclusions stay and each view adds its own on top (over replacing them by per-view lists, which would leave the search, the rules and the duplicates without a common list); the rule is the player's (no folder read means everywhere; some means only those; an exclusion below a folder read applies, one above does not empty it); **Music and Audio are two separate lists** (the library and the shortcut can differ); a page per view under the Folders page, over a menu in each view or eight more rows in the settings list.
- Chosen without asking: the scope applies to the lists and the home counts, not to browsing, to a name search started from a folder, to the Favourites, the duplicates and the sort rules (global exclusions only), nor to Downloads; one `section_folder` table replaces `audio_folder` (a hand-written migration, since an automatic one would have dropped the rows), the player's folders becoming Music's included folders; the export keeps its version number (the new field is optional) and reads an older file's `audioFolders` as Music's; an unknown section name in a file makes it invalid, like an unknown rule type.

## 2026-10-31 — The settings split into a list of categories and sub-pages
- Asked by the developer: organise the settings in sub-menus. Chosen (of three): a short list of categories opening their own pages, over collapsible sections on one page and one page per existing section. Grouping: Appearance (theme, typeface, home entries) · Folders (excluded, player) · HTML pages · Data.
- Each page is its own back-stack entry (`Screen.SettingsSection`), so Back and the predictive gesture work as everywhere else; the side panel is not offered on these pages (it stays on the list). The summaries under the titles are fixed texts, not live values.

## 2026-10-31 — Renaming several files, modelled on the Finder
- Asked by the developer: "like the Mac's". Scope chosen (of three): the Finder's three modes (Replace, Add, Format) with a full preview of every name and conflict detection; regular expressions and extras (case change, accent removal, EXIF date, undo of the batch) left for a second step. The Finder itself has no regular expressions.
- Form: a full page (settings on top, old → new list below, button at the foot), over a bottom sheet or a dialog, because the whole list is the point of the preview and a keyboard would leave room for only a few lines. The form and the list scroll together.
- Chosen without asking (conventional): the button of the selection bar works for any selection, the single-item dialog being kept for one item; the batch is all or nothing (one bad name keeps the button off), like the Finder; a name that another item of the batch vacates still counts as taken (no swap, no chain), which is simple and safe over a two-step rename with temporary names; the counter is padded to the widest number (at least two digits); date names use the modified date and a `-` instead of `:` for the time (FAT cards refuse the colon).
- Structure: `domain/BatchRename` (pure plan, unit-tested), `ui/batchrename` (ViewModel and page), renames delegated to `FileOperations.rename` so the one place that mutates files stays the same.

## 2026-10-31 — The burger button removed: the panel opens by swipe only
- Asked by the developer, the same day the button was added to every list page. The `DrawerMenuButton` / `LocalOpenDrawer` pair, the button of the explorer's top bar and the "Navigation panel" string were deleted; `PhoneDrawer` no longer offers an "open" function, only the swipe (and the scrim, Back and entry choices that close it). The rest of the next entry stands.
- Cost accepted: the panel is less discoverable (a swipe from inside the screen; the edge is the system's Back). To reconsider if it proves hard to find.

## 2026-10-31 — The side panel opens from any list page
- Asked by the developer: open the side panel from any page. Chosen (of three scopes): every page except the viewers and editors, over "really everywhere" and "list pages only".
- `PhoneDrawer` moved from the explorer to `AppRoot`, around the `NavDisplay`; it reads the top of the back stack to know whether it is available, whether a swipe is allowed (not while selecting or searching in the explorer) and which row to highlight. Pages reach it through a `LocalOpenDrawer` composition local (null where there is no panel) and a shared `DrawerMenuButton`, so a page does not take a parameter for it. The back arrow stays on the left and the menu joins the actions, as in the explorer.
- An entry that is a page (Gallery, Music, Trash) replaces the current page on the stack instead of piling on it; the others pop to the explorer first.
- Fixed on the way: the drawer's Back handler must be composed after the content, or the navigation took Back first and left the panel open; and "Home" and the entries now close the panel (they did not).
- Not done: the panel on a tablet explorer (its fixed pane stays), a panel on the viewers.

## 2026-10-31 — Separators in the drawer and the pane, a headphones icon for Music
- Asked by the developer: separators in the side panel, and different icons for Music and Audio (both were the same note). The drawer and the tablet pane share `homeEntryItems`: "Home", then one block per section with a thin rule before each, a section with nothing shown leaving no rule.
- Music (the library) got a new thin-line **headphones** glyph; Audio (the file type) keeps the note, because that note is also the icon of an audio file in every list, which should not change. The Music screen's own empty state and the player keep the note.

## 2026-10-31 — Home tiles: the background removed (supersedes the faint icon and the wash of the entry below)
- The developer asked to "remove the background" and reminded that the look must stay **minimal and elegant**. Of the two things that could be meant (the tinted fill of the tiles, the large faint icon in the corner), both were taken out: the choice offered was "fill and watermark out, badge and figures kept" over "fill only" and over "no badge either". The tile is now a thin frame in the entry's colour on the page's own ground, a coloured badge, the large count, the name and the detail line.
- In the Ink theme the tiles now differ only by their icons again (every kind has one colour there by design), plus the red of the Trash; accepted for the sake of the clean look.

## 2026-10-31 — Home tiles made fuller and easier to tell apart
- The developer found the tiles "a bit empty" and too alike. Three directions were shown; chosen: the count in large figures plus the weight or the free space. Their notes added: use the space inside better and make the tiles tell apart more.
- Done: a coloured badge (the entry's own soft colour, the lists' colours; Gallery and Music borrow the pictures' and the sounds', Favourites the folders', Downloads the accent, Trash the error colour), the count in `titleLarge` at the top right (a long figure steps down a size), the name, one detail line (the sum of sizes from the same media-index pass, now with `_size`; the trash's weight from its entries) and, for a volume, a thin gauge and "n free" from `File.totalSpace` / `usableSpace`. Tiles are 96 dp tall (112 dp in Storage).
- Chosen after seeing it on the emulator: in the Ink theme (every kind of file has the same colour by design) the tiles were still alike, so each tile carries **a large faint copy of its icon** in the corner left free by the text: a shape of its own in every theme, and it uses the empty space. The washes were lightened (5 % tile, 14 % badge, 8 % watermark, 38 % border) because at 7 % and 18 % the monochrome theme looked heavy.
- The grid has **two columns per tile** so the storage tiles can be one and a half tiles wide (two across on a phone): "Internal storage" now fits on one line with its gauge, and the "Téléchargements" hyphenation is no longer needed in Storage (it stays for narrow tiles and large fonts). The number of tiles across comes from the window width and the font scale.
- Not done: thumbnails as backgrounds (the third direction: heavier, readability depends on the picture), free space for the trash, a size for Favourites.

## 2026-10-31 — Home page, slice 1 built (F12)
- Built as decided above. Details settled while building: the browser starts on the home (`BrowserState.home`, false by default so previews and tests of the explorer are unchanged, true in the ViewModel's initial state); a type view or the Favourites remembers whether it came from the home (`fromHome`) to know where Back goes; the home has no search, sort or folder switches in its bar.
- **Counts** for the Gallery and Music use the lists of those screens (same functions, `exists` not checked so the count stays instant), the file types and the downloads come from one query of the `MediaStore.Files` paths, classified by extension like the explorer (so the numbers match its type views, not a MIME guess). The Music count therefore leaves out ringtones like the Music screen, while the Audio tile (every audio file) counts them: both are right for what they open. Verified on the emulator that non-media files (PDF, HTML, APK, text) are in that index with the all-files permission.
- **Drag and drop** is written by hand, as decided: fixed 56 dp rows, a handle that takes the drag (no long press: it is a dedicated target), the dragged row following the finger and the rows it passes sliding by one place, a drop that converts the distance to places (`dragTarget`), an order shown at once and the file written behind it. Accessibility actions "Move up" / "Move down" make the same move without a drag.
- **Tiles**: three across on a phone (104 dp minimum width, fewer across as the font grows), 112 dp tall, a name on one or two lines with automatic hyphenation ("Internal storage" was cut at first; "Téléchargements" broke in the middle of the word in French; names were cut at a 200 % font). The settings rows are 56 dp times the font scale, so the drag still turns a distance into whole places.
- The explorer's old "Back at the storage root exits the app" became "Back goes to the home": the root of a volume is no longer where the app is left, the home is.

## 2026-10-31 — Sort button in the top bar (supersedes the View fold of the entry below)
- The developer found the new sort impractical: flipping the direction meant reopening the menu each time ("menu, View, key" and again to flip). Four solutions were shown as mock-ups (a split button in the path bar, keeping the menu open after a sort choice, a sort button in the top bar, column headers over the list); chosen: **a sort button in the top bar** with a panel of the four keys and two direction buttons that **stays open**. Not chosen: the path-bar split button (recommended: one tap to flip), because the developer preferred a panel that shows everything at once.
- Sorting is now two taps for a first choice (button, key) and one tap for each change after that (the direction was a hidden side effect of choosing the same key twice; it is now its own control, so choosing a key keeps the direction instead of resetting it to ascending).
- The "View" fold of the menu is gone: with the sort out, it held two switches, so "Grid view" and "Hidden files" sit at the top level (one tap each instead of three). The menu keeps one fold, Tools. The top bar now has the menu or back button, the title, search, sort and the options: four targets on a phone, checked at 1080 px wide.
- The chosen key and direction both carry a check (a tint alone was too faint in dark mode, seen on the emulator); the panel is 296 dp wide so "Décroissant" fits beside its check.

## 2026-10-31 — Explorer overflow menu reorganised (two folds)
- The menu had grown to 12 flat entries (Refresh, four sort keys, hidden files, grid, Rules, Exports, Duplicates, Settings, Trash), "a mess" for the developer. Three layouts were shown as mock-ups; chosen: **two folds, View and Tools**, over one fold for sorting only (more entries left at the top level) and over moving sort and grid to the top bar (a fuller bar). Result: Refresh, View, Tools, a rule, Trash, Settings (six rows when closed).
- Compose has no sub-menu in its dropdown, so a fold **opens in place under its title** (accordion) instead of replacing the menu with a second page: nothing jumps and there is no "back" row; one fold is open at a time; both are closed at each opening so the menu always starts short. The mock-up showed Sort as a third level; it is flattened (the four keys sit directly in View, with a "Sort by" caption) so the most used choice costs three taps (menu, View, key) and not four. Sorting was two taps before: accepted for a menu of six rows; the grid and the hidden-files switches also cost one more.
- The active sort key shows its direction (↑ or ↓): choosing it again flips it, which nothing said before. Title rows carry a blank icon slot so their text lines up with the entries that have an icon, and a state description (expanded or collapsed) for screen readers.
- Not done: pull to refresh (would free the first entry; not asked), remembering which fold was last open.

## 2026-10-31 — Editing audio tags (F11, step 3): library and scope
- Library: `io.github.darkstar085:jaudiotagger-kt` 1.0.0 (Maven Central, LGPL-2.1; a Kotlin port of jaudiotagger 3.0.2; checked 2026-10-31: published 2026-10-07, two versions, no stars, its README says an AI model wrote the port). Chosen because it is the only candidate that needs no new Maven repository: the other Kotlin port (Anrimian) and the Java forks are on JitPack. Risk accepted because it is young: the app never writes to the original in place (see below), and the library sits behind a `TagWriter` interface so it can be swapped for another one (or a home-made writer) without touching the screens. Rejected: a home-made writer (corruption risk, a lot of work), JitPack.
- Scope of the first version: one song at a time; fields title, artist, album, album artist, track number, year, genre. Cover picture, lyrics and batch editing (a whole album) come later. Entry points: a long press on a song in the library and an "Edit tags" button in the player.
- Built the same day. ID3v1: an MP3 without an ID3v2 tag reads as its ID3v1 tag (30 Latin-1 characters per field, no album artist, which made the first test write fail); the editor carries the fields it has into a new ID3v2.4 tag and writes that. The trailing ID3v1 is left alone (players prefer the v2 tag). Only changed fields are written (a year stored as a full date and a track stored as "3/12" survive an unrelated edit). The working copy is ".name.part.ext", not ".name.ext.part": the library tells the format from the extension. The screen key carries a session, like Duplicates, because ViewModels are kept by key and a reused one is already in its "saved" state. The edit opens by a long press (exposed to TalkBack as a labelled action) and by a pencil in the player's top bar; it is a full screen, not a dialog, so the keyboard and a tablet width are handled. LGPL-2.1: the app is a personal APK that is not distributed; if that ever changes, the licence text and the way to swap the library (the `AudioTagEditor` interface) must be provided.
- Cover picture (added 2026-10-31, asked by the developer): in the same form, for one song at a time (an album's cover is applied song by song for now; a batch edit stays a later step). Chosen on three questions: the system image picker (no permission, nothing to build for browsing, over an in-app picker); reduced to 1000 px on the longest side and re-encoded as JPEG 90 (over keeping the file's bytes, which could add megabytes to every song, and over a crop step); written as the single front cover (ID3 picture type 3). Transparent pixels are flattened on white. The picture is verified byte for byte on the working copy like the tags. No new library (`ImageDecoder` is a platform API).
- Several songs (added 2026-10-31, asked by the developer: "changer la pochette de plusieurs chansons ou de tout un album", after songs of one album stayed apart because the library groups by album and artist, see the earlier answer). Chosen on three questions: batch fields = cover + album, album artist, year, genre (title, artist and track are one song's own; a "title for ten songs" is almost always a mistake); selection = a free selection in the song lists plus a long press on an album (over albums only or a selection only); a failing song does not stop the others, and a report lists them (over all-or-nothing, which would not be atomic anyway since the swap is song by song). The long press on a song, which opened the single form the same day, now starts a selection like in the explorer; one song picked and "Edit tags" still gives the single form (one more tap than before, accepted for one gesture meaning one thing). The chips and the Play row stay visible during a selection because hiding them made the list jump under the finger (seen on the emulator). A mixed field left empty means "keep each song's own value", so it cannot be cleared for all at once (rare, and a typed value covers the real need). The paths of a batch stay in the library ViewModel and only a session number goes in the navigation key (a long list of paths in the saved back stack risks the Binder limit); after a restart the screen finds no songs and closes. The batch runs in the ViewModel scope, not WorkManager: it is short (a song is a copy and a tag write), Back stops it, and a notification for it would be noise.
- Safety: write on a private temporary copy, read it back and compare, then replace the original (the old file goes to the trash first, as for a "Replace" paste); a failed write leaves the original untouched.

## 2026-10-26 — Music library and player folders (F11, step 2)
- Step 2 of the audio player is built as decided: a library read from MediaStore (no home-made scan), four lists (Songs, Albums, Artists, Folders), a tap plays the list shown from that song. Entry "Music" next to "Gallery", on the explorer's three entry points.
- The folders the library reads are stored like the excluded folders: a Room table (database version 5 to 6, automatic migration, migration test), followed by the file operations, in the export and the import. Chosen over a DataStore list (quicker, but not followed on rename and not exported). With none chosen it reads everything except the excluded folders; an exclusion only prunes below a chosen folder, as in every scan.
- Ringtones, notifications and alarms are left out of the library with the media flags; recordings, podcasts and audiobooks stay. No new library, no new permission.
- Pictures of albums in the lists (added the same day): a small Coil fetcher over `ContentResolver.loadThumbnail` (API 29+, so always available on minSdk 34), which returns the embedded picture or the cover file of the folder, at 256 px, cached in memory by song ids. No new library. An album tries the first four of its songs. The player screen, mini-player and notification show the library's title, artist and album at once (set on the `MediaItem`), replaced by the file's own tags when the player reads them; before, a file started from the library could show its file name.
- Rejected for now: playlists, favourites in the player, search in the library, a mini-player on every screen.

## 2026-10-26 — Third theme "Ink", from the launcher icon
- A monochrome theme made of the icon's two colours (midnight ink on paper, paper on midnight in dark): ink is text, icons and accent, so file kinds share one icon colour and selection is shown by tint and bar. Square corners. Chosen over a recoloured Ma (too close to it) and a midnight-ground-only variant. The icon's thick stroke is not reproduced: the glyph family keeps its 1.25 stroke, shared by every theme.
- The drawer header cannot use `R.mipmap.ic_launcher` (an adaptive icon is XML, which `painterResource` rejects: the app crashed at launch in the previous commit); it draws the raster foreground layer on the paper colour.

## 2026-10-26 — Version 0.5.0 (versionCode 6)
- The audio player (F11, step 1) makes a new minor version. Installed over 0.4.0 on the Nubia (release build, `adb install -r`, data kept) after the developer confirmed an export of the data.

## 2026-10-26 — Audio player and tag editing: scope and order (F11)
- Order: the player first, tag editing second. Tag editing needs a third-party library (Android can read audio tags but has no write API), so it is a separate step, with the library policy check (maintenance, licence) before anything is added.
- Background playback with a media notification (Media3 `MediaSessionService`, same family as the video player, no new library).
- Step 1: a tap on an audio file in the explorer plays it; the queue is the audio files of the folder or view it came from, in list order (like the media viewer).
- Step 2: a "Player" section built like the Gallery, reading the system media index (MediaStore): Songs, Albums, Artists (discography), Folders. Playlists and Favourites come after (they need Room tables, a migration with its test, and the export to extend).
- Rejected for now: named playlists in the first version, a home-made audio scan.
- Step 1 controls: seek, previous, next, play or pause, repeat (off, all, one), shuffle; not speed or a sleep timer. Full-screen player plus a mini-player at the foot of the explorer.
- Step 1 built (2026-10-26): added `androidx.media3:media3-session` 1.11.1 (same release as the other Media3 libraries; checked on Google Maven: 1.11.1 is the latest stable, 1.12.0 is alpha; Apache-2.0). Permission `FOREGROUND_SERVICE_MEDIA_PLAYBACK`. The service is not exported. Swiping the app away keeps a playing queue alive (`onTaskRemoved` only stops an idle service).

## 2026-10-25 — Version 0.3.0 (versionCode 4)
- The Gallery (F9), the image editor and the video editor with GIF and speed (F8) make a new minor version, so 0.2.1 becomes 0.3.0 and `versionCode` 3
  becomes 4 (it must go up at every install over an existing one). Not installed on a phone yet: the developer chose to check everything on an emulator.
  Before the first install over the phone's current version, ask for a data export (Settings, Export my data).

## 2026-10-25 — The viewer reads its list again at every opening (a copy opened as the original)
- Reported by the developer: after exporting a video with the Video tab, opening the copy from its folder showed the original. Cause, found by reproducing it: the media viewer's
  `ViewModel` is kept for the whole activity under a key made of the file's path, and takes the folder's list once (`open` does nothing the second time). Opening the same path
  again reused the old list: a viewer opened on "clip.mp4" showed "1 / 1" after "clip (1).mp4" had appeared, and when a file of the same name had been deleted and made again, its
  path was no longer in the old list, so the pager fell back to its first page, the original. Fix: `Screen.Media` carries a `session` (new at each opening, like the editors') in the key, a
  path missing from the list it is given is shown alone instead of falling back to page 0, and `release()` stops the viewer following the stars and tags when it is closed for good (not
  turned), because each opening now leaves a viewer model behind. Also added: "Refresh" as the first entry of the explorer's overflow menu (the explorer only re-read on resume).

## 2026-10-26 — "HTML" and "Audio" type shortcuts
- Asked by the developer: a fifth type scan like Images, Videos, PDF and APK, listing every `.html` and `.htm` file under every volume (excluded folders, hidden files and the trash skipped, as for the others),
  placed between PDF and APK. One new `TypeFilter` entry feeds the chips, the phone drawer and the tablet pane. Stored rules and the data export keep the filter by name, so an old file or an old rule is unaffected.
- Audio, asked right after: a sixth scan, after Videos (the order is the developer's for HTML; Audio follows Videos as the other media). New file kind `FileType.Audio` (`mp3 m4a aac wav flac ogg oga opus wma amr mid midi`;
  `mp4`, `webm` and the other video containers stay video), its own icon (two notes) and a terracotta tint (`#9A4A32` light, `#E0967A` dark; the contrast test asks 3:1 on the paper and on a selected row).
  A tap on an audio file still hands it to another app: playing sound in the app is a separate feature, which the developer says will be added: noted as F11 (`planned`) in the SPEC, with its open questions; it would need a background player and a notification.

## 2026-10-26 — HTML viewer (plain pages and Claude artifacts)
- Asked by the developer, who had trouble with artifacts in another project (Artefactor, `D:\DevW\ANDROID\A-STUDIO\Artefactor`); the fix found there is reused (its DECISIONS entry of 2026-10-10): an
  artifact is a fragment (no doctype) whose `body` sets a dark background and `html, body { height: 100% }` / `min-height: 100dvh`; a `WebView` with wrap-content layout params resolves those to 0, so the
  background is painted nowhere and the light text sits on a white page. Fix: explicit `MATCH_PARENT` params. Measured here on an emulator: `html` height 774 px, dark background shown.
- Served from a virtual https origin (`WebViewAssetLoader`), not `file://`: `localStorage` works and the app's files stay out of reach. Unlike Artefactor (files copied into the app), the page stays where it is,
  so a custom path handler serves **only the page's folder and below** (`servedFile`, canonical paths: `..` and symbolic links out of the folder are refused, unit-tested); relative styles, scripts,
  pictures and other pages therefore work. Rejected: copying the page into the app (breaks relative resources, duplicates files), `file://` (file access to everything the app can read, which with
  all-files access is the whole storage), `loadDataWithBaseURL` (opaque origin, no `localStorage`).
- Network (the developer's choice): the `INTERNET` permission is declared because artifacts load React, fonts and other libraries from CDNs, but everything is blocked unless allowed (Settings switch, or the globe
  in the viewer; one setting). Blocked = a refusal for any host other than ours, plus `blockNetworkLoads`. Alternatives rejected: always on (the "no network" promise would no longer mean anything), no permission at all
  (artifacts that load React would show empty). The permission is app-wide on Android, so the promise is now: **the app's code makes no network call; only a page the user opened, and only if allowed**.
- New dependency `androidx.webkit` 1.18.0 (stable, released 2026-10-21, checked that day; AndroidX, Apache-2.0), approved by the developer. Artefactor is on 1.17.1.
- Kept from Artefactor: themed `WebView` context (so `prefers-color-scheme` follows the phone), the app background behind pages that set none, links out to the browser, rebuild after a renderer crash, hardening
  (no file or content access, no JavaScript interface, no mixed content). Not kept: the idle-time WebView warm-up (nothing measured here; to do only if the first opening feels slow).
- Checked on an API 36 emulator (debug build): a plain page with a style and a picture in a sub-folder, accents ("Été"), a link to a second page and Back to the first, a `fetch` of `../secret.txt` refused;
  a fragment artifact with a dark background (height 774 px, not 0), `localStorage` working, the CDN script refused with the network off and loaded with it on (React 18.3.1), `prefers-color-scheme` light then dark with
  the phone's mode, the Settings switch and the explorer's icon in dark, the globe toggle. Not checked: a real Claude artifact (only a hand-made fragment), a very large page, a WebSocket with the network off,
  a card volume, a tablet, a real phone.

## 2026-10-26 — Version 0.4.0 (versionCode 5)
- Since 0.3.0: the Exports list and its notifications, names that say what a copy changed, a delete that asks first, the Refresh button, the mosaic layout of the Gallery, the "Frame" action and the
  duplicate finder. A new minor version, `versionCode` raised as the rule asks. Not installed on the phone yet: an export of the data comes first (the rule for installing over an existing install).

## 2026-10-26 — Duplicate finder
- Chosen by the developer from the idea list ("optimise for sharing" was explained, then set aside). Scope: the folder being browsed and below, from the overflow menu. A duplicate is a file with
  exactly the same bytes, whatever its name or folder; nothing else (no "looks alike", no same-name rule). Method: group by size, then SHA-256 of the first 64 KiB, then of the whole file only
  for what still matches, so most files are never read whole. The files read are never changed.
- Cleaning up: nothing picked for the user (the developer's choice); "Keep the oldest" is one tap away; the last copy of a group cannot be picked, so no pick can delete every copy. Delete asks
  first and goes to the trash (same rule as everywhere). Alternatives rejected: pre-picking all but the oldest (the automatic choice can surprise), a "same name and size" shortcut (can be wrong).
- No dependency, no database: a scan like the others, results only in memory. Not doing: scanning every volume at once, near-duplicate pictures, hard links, a result kept between visits.
- Checked on an API 36 emulator (debug build): three identical 8 MB videos and two identical text files in different folders, a different file left alone, "Keep the oldest", light and dark, the
  confirmation, the three copies in the trash and the originals in place. A first deletion started from a "/sdcard/..." path failed cleanly (message, nothing lost) because that path is in no
  volume; the app itself always uses "/storage/emulated/0/...". Not checked: a large tree (tens of thousands of files), a card volume, the cancel when leaving during a scan, a real phone.

## 2026-10-26 — "Frame": a picture taken from a video
- Chosen by the developer from the idea list. A "Frame" action in the viewer's bar (videos only) saves the picture at the current position as a JPEG (quality 95) next to the video, named
  "clip-frame-1m05s.jpg", with the video's date. Done with the platform's `MediaMetadataRetriever` (no new dependency), which gives the full-size picture already turned as the video is shown.
  It does not pause the video (one tap, fewest actions) and the position is read when the button is pressed, so a frame can be a few tens of milliseconds off the one seen. Not an export: no
  entry in the Exports list, since it takes well under a second. `MediaViewerViewModel` now takes the grabber and the media index (both required, faked in `MediaViewerViewModelTest`).

## 2026-10-26 — Tidying from the checkpoint: the editor's saving is tested, two big screens split
- From the checkpoint's deferred list. `ImageEditing` (an interface: `open`, `turned`, `hidden`, `save`) now sits in front of `ImageEditor`, so `ImageEditorViewModelTest` can drive the
  saving with a fake: the name of a copy (tags, taken name, PNG), a replacement (original to the trash, same name, picture caches told), a failed save and a second try, a replacement whose
  original cannot be trashed. What it cannot cover is the picture work itself and the "remove the location" switch (both need a decoded `Bitmap`, which a JVM test cannot make); those stay
  checked by hand on an emulator.
- The two files over 400 lines were cut where they already had a seam, with no change of behaviour: `ImageEditorScreen.kt` 490 to 327 lines (the option panels went to `EditorOptions.kt`) and
  `GalleryScreen.kt` 473 to 310 (the layout menu, the view selector and the filter chips went to `GalleryControls.kt`). Checked on an emulator: the layout menu and the editor's Light panel.

## 2026-10-26 — The private vault (phase 3) is set aside
- The developer chose to leave it aside after the first question ("on va laisser cette fonctionnalité de côté"). Nothing was built. What was discussed, for when it comes back:
  Android cannot lock an ordinary folder of shared storage (any app with file access, another file manager or a PC over USB can read it), so there are two real models. (1) A private
  folder of the app, files encrypted (AES-GCM, key in the Android Keystore, opened with the fingerprint or the screen lock): "move to the vault" copies, encrypts, verifies and deletes
  the original, so it leaves the Gallery; the app decrypts on the fly to show it; an encrypted export (password) saves it or moves it to another phone; uninstalling loses it unless
  exported. (2) Encrypting a folder in place (the SD card works, survives an uninstall) but the files stay visible and deletable by other apps. Recommended: (1). Hiding only (a leading
  dot, `.nomedia`) is not a protection. Open points then: unlocking (biometric or own password), the key's recovery, screenshot protection (`FLAG_SECURE`), encrypted thumbnails,
  playing an encrypted video (a custom Media3 data source) and a PDF (a temporary decrypted file), and how long a big file takes to move.

## 2026-10-26 — Copies are named after what they changed
- Asked by the developer ("renommer de manière plus intelligente les fichiers exportés"). Chosen among three: tags describing the edit (over a fixed "-edit" suffix or keeping
  "(1)"), for pictures as well as videos and GIFs. `domain/ExportName` (pure, tested): `taggedFileName` adds up to four tags before the extension ("clip-cut-2x.mp4"; "-edit" when
  there is none, so a copy never has the original's name; a long base is cut to stay under 240 bytes), and `videoNameTags`, `gifNameTags`, `imageNameTags` give them in a fixed
  order. The existing rule for a taken name still adds " (1)". Replacing the original keeps the name. Re-exporting a file that already has tags simply adds more ("clip-cut-cut.mp4");
  no attempt is made to merge them.

## 2026-10-25 — The explorer and the Gallery read again when an export ends
- The developer suspected that a GIF "missing from the Gallery" was just not finished (it takes a minute and exists only as a hidden ".part" file until the end). Likely, and nothing else
  explained it on the emulator. So that the end of an export is visible wherever the user is, `AppRoot` watches the exports list: when a new line becomes "done" (`doneIds`, tested), it
  calls `refresh()` on the explorer and the Gallery. Lines already done when the app starts do not trigger it.

## 2026-10-25 — An export that starts opens the list of exports
- Asked by the developer: instead of a banner ("Export started"), take the user to the list of exports. The editor is closed and the list is pushed on the stack (Back returns to
  the viewer); the line is already there because the starter records it before the work is queued. `EditOutcome.VideoStarted` and its string are gone.
- Audit, same request: every `viewModel(key = ...)` of the app was read. The activity-wide ones without a key (settings, explorer, Gallery, trash, rules, exports) are meant to
  live as long as the activity; the three keyed by a file (viewer, image editor, video editor) now all carry a `session`. The viewer's list is also chosen by `viewerList`
  (tested): a file that is not in the list it is given opens alone instead of the first page.

## 2026-10-25 — Deleting asks first, with no undo banner
- Asked by the developer: a confirmation before a deletion, and the banner with "Undo" removed. Every delete (explorer, viewer, Gallery) now shows the same dialog ("Delete n items?
  They will be moved to the trash and can be restored") and then moves the files to the trash; nothing is shown afterwards except a message when it failed. The trash and its
  restore remain, so nothing is lost. This reverses the earlier rule "always undoable" (CLAUDE.md and DESIGN.md updated). "Replace the original" in the editors keeps its "Undo".
  Before this, plain files went straight to the trash and only folders asked.

## 2026-10-25 — Exports list and per-export notifications
- Asked by the developer: a gauge in the export notification, a list of the exports in progress and finished, and a click (notification or list) that goes to the file
  or the folder. Chosen: a click opens the file in the viewer, the folder is the second action. Named "Exports" (the developer found "Transformations" poor; "Conversions"
  and "Tasks" were the other candidates). The list is a JSON file (`exports.json`) rather than a Room table: a history of 50 lines that is worthless if lost needs no
  schema or migration. Only the percentage of a running one stays in memory. One export at a time through a process-wide lock (two encoders at once are too much for a
  phone); waiting works have no notification (the foreground one starts when the lock is taken).
- Notifications: one per export (the old fixed ids made two exports overwrite each other), determinate gauge and "37 %" once Media3 reports progress, a tap opening the list;
  the end notification opens the file, with a "Show the folder" action. Where a tap goes travels as two intent extras (`AppLink`), through a channel read by the navigation,
  so it works with the app closed (it waits for the permission screen) and open (`singleTop` and `onNewIntent`).
- Not done here: the real notification tap was not tried (links were simulated), and no export history migration from the first test names.

## 2026-10-25 — Gallery mosaic: Aves's look-ahead rule (developer asked to look at how Aves lays it out)
- Read `computeMosaicRows` in `deckerst/aves` (lib/widgets/common/grid/sections/mosaic/section_layout_builder.dart). Two ideas taken, rewritten in our own words and
  tested (Aves is GPL-3.0, so no code was copied): (1) a row is closed *before* a picture joins it when the row would then be lower than the target or its narrowest
  picture narrower than the target, so rows stay at the target height or higher and a thin picture is not squeezed into a sliver; a row that would be too tall
  keeps growing instead of closing; (2) the last row is stretched to the width like the others, up to a maximum height.
- Our own values: a 10 % tolerance on the target (so 3 squares of 118 dp still make a row of 120 dp; without it a hard threshold doubled the row height on a
  360 dp screen) and Aves's own maximum of 2.4 times the target (1.6 was tried first so that a lone last picture would not get very large; the developer asked for 2.4). The aspect
  clamp stays 0.4 to 3 (Aves: 9:32 to 32:9), because the Column and Masonry layouts share it. Not taken: Aves's pinch to change the tile size, still in the SPEC's "not doing (yet)".
- Checked on an API 36 emulator (debug): 14 pictures of different shapes in the Dense size: justified rows, a last row of two pictures capped and short of the width, a thin picture sharing a row with a wide one.

## 2026-10-25 — Checkpoint after the editors (18 commits)
- Found: every dependency is at its latest stable version (checked 2026-10-25 on Google Maven, Maven Central and services.gradle.org; Kotlin 2.5.0, AGP 9.6
  and Media3 1.12 exist only as betas or alphas). No TODO, no unused or untranslated string, no secret in git, no new permission. Stale docs: the BRIEF
  still listed image editing as a non-goal and the SPEC did not mention the Gallery or the editors in its overview. `SPEC.md` weighed 55 KB (imported
  at every session) and `DECISIONS.md` was at 396 lines. `ImageEditorViewModel` has no test (it depends on the platform's `ImageEditor`). The release
  build compiles with R8 (APK 9.2 MB, no keep rule) but was not run since Media3 Transformer, the GIF encoder and the workers were added. The version
  is still 0.2.1 (versionCode 3). `ImageEditorScreen.kt` (490 lines) and `GalleryScreen.kt` (473) are over 400 lines. 9 lint warnings (the
  platform `ExifInterface`, KTX helpers), harmless.
- Done now (docs only): BRIEF and SPEC brought in line with the code; 17 older entries moved to `docs/archive/DECISIONS-2026.md`; the long "checked on
  an emulator" passages of the SPEC moved to `docs/CHECKS.md` (not imported), SPEC 55 KB to 45 KB.
- Release build smoke test, done the same day on an API 36 emulator (R8, no keep rule needed): the details panel, the image editor (contrast, hide, remove
  the location, save a copy: 640 x 480, camera kept, GPS empty), a video export (trim kept as is, 2 times, 50 %: 10.04 s, 640 x 360, sound kept) and a GIF
  (68 frames, 100 ms, looping) all work. One defect found and fixed: opened from a playing video, the video editor showed a black picture until play was
  pressed, because the viewer's player still held the decoder while the editor's player loaded (the log shows the codec resource error), and the video also
  kept playing behind the editor. The viewer now stops its player before opening an editor, and the editor asks for its first picture again once the video
  is ready; three openings in a row then showed the first picture each time.
- Deferred, not scheduled: bump to 0.3.0 / versionCode 4 before the
  next install on a phone; put an interface in front of `ImageEditor` so its view model can be tested; split `ImageEditorScreen` by tool and
  `GalleryScreen`; keep the lint warnings (the AndroidX `ExifInterface` would be a new dependency); the rest of the SPEC's verification sentences inside
  bullets could move to `CHECKS.md` too.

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
- V4 (video crop): Media3's `Crop` effect (sides from -1 to 1, the top up: `cropToNdc`, tested) then `Presentation.createForWidthAndHeight(w, h, SCALE_TO_FIT)`
  with the even size computed in the view model, so an odd crop never reaches the encoder. The frame, its aspect chips and its rules are the image editor's
  (`CropOverlay`, `draggedCrop`, `cropForAspect`), the overlay gaining an `interactive` flag to be drawn without taking touches. A GIF ignores the crop (frames
  come from `MediaMetadataRetriever` at the GIF's size, and cropping them would need much bigger frames for a tight crop). The developer chose crop only: no
  turn or flip for videos.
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
