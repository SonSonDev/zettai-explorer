# Decision log
One entry per decision, newest first. A decision is only changed by a new entry that supersedes it.
Not logged: visual tweaks, tuning values, reverted trials.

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

## Archived entries
Moved unchanged to `docs/archive/DECISIONS-2026.md` (2026-10-25); read it when one of these topics comes up.
- 2026-10-25 — Saved navigation back stack
- 2026-10-25 — Default text colour set at the theme root
- 2026-10-25 — Own side drawer, 150 ms
- 2026-10-25 — One media viewer with player controls and actions
- 2026-10-25 — Faster animations
- 2026-10-25 — Icons and clearer differentiation (developer found the UI "not top")
- 2026-10-25 — Checkpoint after the settings page
- 2026-10-25 — Folder picker for the excluded folders
- 2026-10-25 — Settings page and excluded folders
- 2026-10-25 — Design direction: a minimalist "Ma" theme, switchable (built)
- 2026-10-25 — Side drawer on the phone
- 2026-10-25 — First install on the developer's phone: version 0.2.0 (versionCode 2)
- 2026-10-25 — Export and import of the organisation data: framed and built
- 2026-10-25 — Checkpoint after phase 2
- 2026-10-25 — Emulator checks of the phase 2 features
- 2026-10-25 — Sort rules: framed and built
- 2026-10-25 — Tags: framed and built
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
