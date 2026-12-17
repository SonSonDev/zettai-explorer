# Decision log
One entry per decision, newest first. A decision is only changed by a new entry that supersedes it.
Not logged: visual tweaks, tuning values, reverted trials.

## 2026-12-17 — Manage tags: one page, one database update per change
- Asked by the developer: rename, delete, rename a namespace, merge. Placed on its own page (not long-press in the panel, which sits beside the taps that put tags on), opened from the tag panel and from Settings through a `CompositionLocal` (`LocalOpenTagManager`, backed by `AppLink.ManageTags`) so the four screens sharing the panel pass nothing down.
- Renaming onto an existing tag is a merge, announced in the dialog; `UPDATE OR REPLACE` on `(path, name)` keeps one row per item. A namespace rename is one update per tag, not one transaction: a crash halfway leaves a half-renamed group that can be renamed again, and nothing is lost.
- The plan (what becomes what, what merges) is pure functions in `domain/TagManage.kt`, tested without a database.

## 2026-12-17 — Comics wall: rename and delete reuse the explorer's flows
- Chosen by the developer among rename, delete, move or copy to, and share or mark read (only the first two). Delete goes to the trash after a question, never forever; rename is the explorer's dialog (one) or batch rename page (several), so there is one rename rule in the app.
- Not offered for vault comics (their files are managed from the vault). Moving or copying to a folder, sharing and "mark unread" are left for later.
- The wall comes from the system media index, which lags: after a rename or a trash the paths are rescanned before the wall reads the index again.

## 2026-12-17 — Recent files: a tile and a page, no "Resume" card
- Chosen by the developer from three mock-ups: a **tile** in the home Libraries plus a **page grouped by day** with type filters (a strip of recents on the home page and a "Resume" card were turned down).
- Noted in one place (`AppRoot`, from the screen on top of the back stack), so every way into a viewer counts and each viewer stays unaware. Cost: a file swiped to in the media viewer is not noted, only the one opened.
- Room table `recent_file(path, openedAt)`, schema 10 by an automatic migration, capped at 200. Out of the data export on purpose: it is history, not what the user organised. The vault never records.
- A new `HomeEntry.Recents` is added at the end of the Libraries section (existing layouts get it appended); the library side panels do not list it.

## 2026-12-17 — FTP quick settings tile
- A `TileService` (`work/FtpTileService`) starts the existing `FtpService` and stops `FtpShare`; it holds no server logic. It starts read and write like the page's defaults, since a tile has no switches (the trash still catches every delete or replace).
- Without the notification permission a tap opens the FTP page (`AppLink.Ftp`) instead of starting: a running server must never go unseen, and only a page can ask for the permission.

## 2026-12-17 — Share to the app: read into the cache first, then the explorer's move
- A share link is valid only while the app is open and has no path, so the files are copied to the cache at once (with progress), then the user chooses a folder or the vault.
- The last step reuses the explorer's background move (clash questions, progress, cancel) instead of a second copy engine; the cache copy is what gets moved. Back before choosing deletes the copies.
- Rejected: saving straight into a fixed folder (no choice), and a copy engine of its own.

## 2026-12-17 — Open with: real path when there is one, else a copy in the cache
- Offered for pictures, PDF, CBZ, archives and Markdown (the developer's list); not for video, audio, HTML or text, which would compete with the apps that already own them.
- The app works on file paths (all-files access), not on streams. A link that names a real file of the shared storage is used in place; any other is copied to `cache/incoming` and opened from there. Rejected: refusing what has no path (a mail attachment is the usual case), and reading everything through the stream (every viewer would change).
- Only paths under `/storage/` or `/sdcard/` are taken from a link, so a provider cannot make the app show its own private files.

## 2026-12-17 — AppRoot split into screens by family
- `AppRoot` was 844 lines, 690 of them one composable. The screens of the navigation moved, unchanged, into three files (libraries, tools, viewers) as extension functions of `EntryProviderScope`; what they share travels in a plain `AppNav` holder rebuilt at each recomposition, so they read the same values as before. The explorer and the batch rename stay in `AppRoot`, which keeps the back stack, the vault logic and the panels.
- Rejected: one file per screen (about 30 tiny files for little gain) and a ViewModel for the navigation (a change of behaviour, not a split).

## 2026-12-17 — The SPEC is split by feature
- `SPEC.md` had grown to 124 KB, and it is imported into every session. It now holds the scope, the screens and a table of features with their status (7 KB); each feature's detail lives in `docs/spec/<feature>.md`, read on demand. Text moved word for word, nothing reworded.
- Rejected: shortening the text (it records choices that are hard to rebuild), and importing every file (the same cost as before).

## 2026-12-17 — Comic page grid: thumbnails to jump, pages deleted from the CBZ
- Asked for: a page of thumbnails to move fast through a comic and to pick pages to remove from it. Opened from a button of the reader; a tap goes to the page, a long press selects, Delete asks first.
- Deleting rewrites the zip: kept entries are copied as they are into a hidden `.part`, read back, then the old CBZ goes to the trash (restorable) and the copy takes its name, as the text editor saves. Chosen over a copy next to it: the comic keeps its name, tags and favourites. Reading place, "pages on their own" marks and the cover cache are shifted to the new numbering.

## 2026-12-14 — FTP: the login can be chosen
- Asked for: retyping a new password each time is tiresome. A user and password can be set; an empty password keeps the old behaviour, which stays the default.
- The password is stored encrypted (AES-GCM, key in the Android Keystore, no library). At least 6 characters: FTP lets a device on the network try again and again.

## 2026-12-14 — FTP transfer: the phone as a server
- Asked for to move files to and from a computer. Lifts part of the "no FTP/SMB" non-goal: the app serves, it still connects to nothing.
- FTP rather than SFTP (heavier library, needs a dedicated client) or a web page (clumsy for folders): the Windows Explorer and FileZilla speak it. Not encrypted, hence off by default, a new password each start, local network only, stops by itself.
- Apache FtpServer 1.2.1 (Apache-2.0) with MINA forced to 2.2.10, the 2.2.4 it asks for having critical flaws; slf4j-api comes with it, without a backend (silent). Rejected: writing the protocol ourselves.
- The server's own file system is not used: a view of ours sends every change through `FileOperations`, so the data rules (no half file, trash before delete) hold from the computer too.
- The whole storage is shared (a read-only switch for caution), not a chosen folder.

## 2026-12-14 — Tags in the library panels: folded lists and "None"
- One line per namespace instead of chips with a small turning arrow, which was hard to see. Long values are listed one per line, because as chips each took a line anyway; short ones stay chips.
- A list grows with the number of tags, so only the most used show, then all of them with a field to find one; rows are 40 dp, lower than the 48 dp target, the developer's choice for a panel in landscape.
- "None" (no tag of this namespace) is a filter, dashed so it stands apart without a colour of its own, in the Comics only.
- The fixed panel is 360 dp from 840 dp of width, so long names fit.
- Rejected: two columns (long names wrap or are cut), a wider panel alone.

## 2026-12-14 — Vault in the libraries: only the folders chosen
- Each library gets its own list of vault folders, empty by default, so nothing of the vault appears by surprise. Refines "its files also show in the libraries while open".
- Rejected: the whole vault shown, with exclusions.
- Built without a schema change: the choices are rows of `section_folder` whose path is in the vault, kept apart from the folders read on the storages. The libraries have their own tag and favourite stores, which hide the vault only while it is closed; everywhere else it stays hidden.
- The vault now also closes on a timer while the app is away, because the music service can keep the process alive.

## 2026-12-14 — Vault, steps 1 and 2: how it is built
- Open or closed lives in memory only: a killed process starts closed, and restored vault pages are removed. The check is the platform's `BiometricPrompt` (strong biometrics or screen lock), no library added; `USE_BIOMETRIC` added.
- Moving in and out is the existing background paste (copy, verify, delete the source), so no second way of moving files; the notification hides the names. `FileOperations.erase` is the one new mutation (no trash).
- Favourites, tags and the data export filter the vault's paths rather than storing them elsewhere: one database, follow-the-move for free.
- The export runs on the application scope, not WorkManager: the password would otherwise be written in the job's data.
- `hasFragileUserData`, so that uninstalling offers to keep the data: a safety net against losing the vault.

## 2026-12-14 — Tidy up: a page of its own for files by type
- Asked by the developer (Download piling up). Chosen over extending the sort rules, which keep their search-based role.
- One background paste job with a destination per item, rather than one job per folder: one progress, one Cancel. Name clashes keep both, so a batch never stops to ask.
- Lines are stored in the database (version 9) and in the export.

## 2026-12-14 — Vault: the app's private storage with a lock (not built)
- Chosen by the developer: files moved into the app's private storage, opened with the fingerprint or screen lock, so that images, videos, comics and PDF work as elsewhere. No encryption of its own (Android already encrypts the storage).
- Rejected: encrypted files (protects a rooted phone too, but every viewer must decrypt and a lost key loses the files); hidden folders (no protection).
- Uninstalling or resetting erases it: an export is needed before real use.
- Then chosen: its files also show in the libraries while it is open (over staying inside the vault, recommended); it locks after 5 minutes outside the app (over at once, recommended); export as a password archive (over taking files out, or none).
- The export is to be a 7z (the zip writer at hand cannot set a password; no new library) wrapping one tar, so that file names are hidden too.

## 2026-12-15 — Comic reader: a real page curl in place of the rotating board
- The developer found the page turn on the spine unnatural (the page stayed straight like a board) and wanted a page held by its corner or edge, as in a photo of a book page being lifted. The rotation (`FlipSpread`, two earlier entries) is replaced by a curl drawn by an AGSL shader (`RuntimeShader`, Android 13 and later, so no guard at `minSdk` 34), applied to the leaving page as a render effect.
- The sheet is rolled over a cylinder around a fold line: front flat, roll, back lying flat over the front. For each pixel the source point of the sheet is found, so one pass draws it all. The back shows what is behind the sheet, mirrored: in two pages the page that lies on the other side of the spine (so a landed page shows exactly what the next screen then shows, with no jump), in one page the sheet itself, pale. The shadow is drawn in the pixels past the roll, only over the page underneath.
- The fold leans with the finger's height (tracked in the initial pointer pass, never consumed), which gives the corner grab with no gesture of its own: the pager still drives the progress. The lean fades to straight as a page lands in two pages.
- Pages are curled as their picture (`fitted`, from the page's shape), not as the full screen, so the black bars do not curl. The shapes are read when Curl is chosen.
- Rejected: a flat fold with a clip path (a straight crease, no roll, still a board), a mesh of the page in a canvas (more code for the same look), a library. Cost: a shader error would crash at the first curl; it was checked on an API 37 emulator, not on the phone.
- A page alone and not wide (cover, page set apart) is no longer centred over the full width in two pages: it lies on one side at the size of a page in a pair, so going from the cover or a single page to a double page no longer jumps in size, and the curl turns that page alone instead of cutting it in two. A double page still fills the screen and is cut in halves.
- Filler page for a page alone (developer's proposal, asked 2026-12-15): beside a page alone that is not the cover, a plain page of the same size fills the empty half. Side (Like a book, Left, Right) and colour are per comic (stored like the pages alone, last 50 comics, a default entry is not stored); the colour has a global default (DataStore key `comic_fill`, White). Colours: White, Black, Paper, Gray, as swatches. Rejected: a colour taken from the page edges (less predictable), a global side (the right side depends on how each scan was made).
- A side per page, on top of the comic's side (developer, 2026-12-15): the row only offers the page on screen when it is alone, like the "pages on their own" chips; stored in the same line as the comic's filling (`Side,Fill,3:Left;7:Right`). Planned next, agreed: a Settings "Comics" page for the defaults, the reading panel then changing only the comic being read, with "Like the default" (not built yet).
- Reading defaults in Settings, own choices per comic (developer, 2026-12-15): a new "Comics" category holds the defaults (direction, pages, turn, landscape, first page alone, filler colour); the reading panel writes the comic's own overrides (`ComicOverrides`, one record per comic: side, filler colour, side per page, reading, pages, turn, first alone, landscape; same DataStore key `comic_filling` as before, longer lines, older lines still read), and the ViewModel combines default and override. Rejected: the defaults in the library's side panel (settings belong in Settings), in Appearance (a reading direction is no appearance). The panel keeps no link to Settings yet.
- Comic bars (developer, 2026-12-15): hidden when a comic opens, and a 100 ms fade instead of the default spring (which felt slower than the reader of another app, where the menu is not animated at all). Instant was rejected: the bars would blink over a light page.
- Comic reader, a tap shows the bars sooner (developer, 2026-12-15, still felt long after the fade was cut): a single tap is only known once no second tap follows, so the double tap delay of the system (about 300 ms) was added to every tap. `ZoomableBox` takes an optional `doubleTapMillis`; the comic reader passes 180 ms, the other viewers keep the system's. Cost: a double tap to zoom must be quicker.
- Double page opening (developer, 2026-12-15): showing one page until every shape was known made the layout jump to two pages. The reader now shows a spinner until the shapes are known, and reads them with four handles of the archive in parallel (one handle reads one entry at a time). Measured on an API 37 emulator with 200 pages of 2 MB (430 MB): about 3.3 s to the page before, under 1.4 s after (screenshots every 0.5 s). Not done, an idea if it still feels long: keeping the shapes per comic (path, size and date) so a second opening needs no reading.
- Vault and Settings from every panel (developer, 2026-12-15, the backlog idea turned into a decision): two rows at the foot of each side panel (`PanelFooter`), not a fifth tab (the vault stays discreet) and not a menu per library; they stay in the panel when the tabs are at the bottom, so one place to remember. Not done: hiding the Vault row like a home entry.
- Vault only (developer, 2026-12-15): a switch in each library panel, shown only while the vault is open, rather than a view or a chip (it combines with any view and filter). It reads the whole vault (`VaultLibrary.everything()`), not the per-library folder lists of the settings, which keep their role of mixing some vault folders with the other files. Not kept across sessions or after the vault closes. Rejected: a state kept on disk (a closed vault must leave no trace).
- Fixed after the developer's look on a tablet: the shade of the back of the sheet was upside down (a hard grey band at the end of the roll), it now matches the roll and the flat back; the page is no longer darkened in front of the fold (paper does not); the page underneath is darkened less (0.2); the shape of a page is read when the page is decoded, so the fold starts at the page's own edge even before the headers of the whole comic are read (it started at the screen's edge until then).
- The panel's buttons now keep one height and one line (names that do not fit are cut): "Page turn" on two lines had made its button taller than the others.

## 2026-12-15 — Comic reader: the page turn in two pages turns on the middle (fix)
- The developer saw the turn start from the right edge of the right page instead of the middle of the book. In two pages a screen is now two halves and a turn is a half swinging over the middle (`FlipSpread`); the half landing on the other side is drawn by the screen before it, because the pager draws whole screens in one order and the two halves need opposite orders. A page alone on a screen is drawn as two clipped halves of one picture.
- Pages are decoded once and kept (the last four, `ComicViewModel.page`): the two halves of a picture, the pair and the half a turn lands with would otherwise decode the same page several times.
- Rejected: custom drawing with a camera matrix on a canvas (more code for the same look), a pager of half pages (breaks the swipe by screen).

## 2026-12-15 — Comic reader: page turn animations
- Asked by the developer: a choice of animations in the panel. Four: None, Slide (the pager's, the default), Fade, Page turn.
- One mechanism for the three others: each page of the pager cancels the sideways move the pager gives it and the lower page lies on top (a fixed `zIndex` by number), so one rule serves both directions; it is read while drawing (`getOffsetDistanceInPages` in a `graphicsLayer`), with no recomposition. No library.
- Rejected: a true curl with a folding corner (needs a custom shader or canvas mesh, with no gain for reading); turning only the right half in two pages (the pager moves whole screens; to do later if wanted).

## 2026-12-15 — Comic reader: double page, spreads told by their shape
- Asked by the developer, who feared that comics holding double pages already would shift the pairs. Chosen: automatic by shape plus a manual correction.
- A page wider than tall stands alone and the pairing restarts after it: the double page stands for two printed pages, so the pairs that follow stay as in the book. The cover stands alone by default (a switch). Rejected: a fixed "pair every two pages" (every spread would shift the rest), and marking every page by hand (too long on a big comic).
- The rare page alone in the scan (advertisement, blank) is corrected by a chip per page on screen, kept per comic. Kept in the settings file by path, last 50 comics, as the video places are, rather than a database column (a Room migration, its test and the export format for a convenience mark). Cost: a renamed or moved comic loses its marks, and they are not exported.
- Shapes are read for every page before the layout shows (the strip already did it); until then one page at a time, so the pairs do not move while reading. Only the paged scroll has it: the vertical scroll and the horizontal strip already show pages side by side or in a column.

## 2026-12-15 — Comic reader: a reading panel in place of three text buttons
- Asked by the developer: a reader settings interface like another reader's panel (joined buttons over the page). A layout icon in the top bar opens it: above the slider upright, on the side (340 dp) in landscape.
- Same stored settings (direction, scroll, landscape), no new one: "Top to bottom" is the vertical scroll shown as a third direction, so the direction and the scroll read as one choice. In the horizontal strip only the direction changes (the portrait choice is kept) and top to bottom is off.
- Rejected: a bottom sheet (hides the page and cannot be tried while reading), new settings (page layout, zoom, brightness) with no request behind them.

## 2026-12-14 — Comics: a button for the next one
- Chosen by the developer over swiping past the end. The list that follows is fixed at opening and travels with the screen key, because "In progress" reorders while reading.
- PDF smoothness, proposed the same day, was dropped: the 2026-10-25 entry already records that the developer found the reader very good.

## 2026-12-14 — Comics: no "Continue reading" row
- It repeated covers already in the wall, and the panel has "In progress". Removed; "In progress" lists the last read first and offers no sort.
- Rejected: a switch to keep the row.

## 2026-12-14 — Tag panel on the right
- The developer disliked the bottom panel. It is now a panel on the right over the whole height: more tags in sight, also with the keyboard. Short menus and the other pickers stay at the bottom.
- `ModalBottomSheet` has no side form in the Material version used: `ui/theme/SideSheet` is a full-screen dialog with its own scrim, slide and swipe.

## 2026-12-14 — File tags are offered in the user's own namespaces
- A file writes `english` where the user tags `language:english`: the offer becomes the tag in use, from the existing tags only (nothing to configure).
- Not done: reading `LanguageISO` to propose a language; an alias table.

## 2026-12-14 — Comics: short titles
- Asked by the developer: hide what is in brackets in the wall's titles. A chip of the comics panel (chosen over the settings page), off by default.
- Display only; the name order follows the short title, or the hidden prefixes would decide it. Japanese brackets are included.

## 2026-12-14 — Tag panel: chips grouped by namespace
- With many tags the one-row-per-tag list was unreadable. Chosen by the developer: what the selection carries first, then chips grouped by namespace, most used first, eight per group.
- Rejected: folded groups (one more tap for every tag); grouped rows (still long).
- Tapping a group's title replaces the row of namespace filter chips: same role, including creating inside the namespace.

## 2026-12-14 — Section tabs can sit at the bottom of the screen
- Asked by the developer, as a setting; the default stays the panel.
- Chosen: everywhere files are browsed, sub-lists included. Rejected: main pages only; tool and settings pages too.
- A wide window ignores the setting (the fixed panel has the bar, and height is what is short there).
- Plain composable under the `NavDisplay`, not a Material `NavigationBar`, so it looks the same as in the panel.

## 2026-12-14 — Library panels: the shape of a control says what it does; a section bar at the bottom
- The developer found the first panels unreadable: views, filters, settings and links were all the same text row. Now: tall rows for views, joined buttons for one choice, chips for on/off, a bottom bar for the sections.
- "Folders read" left the panel (the developer did not want it there); it stays in Settings.
- The bar follows the home page's order (chosen by the developer, over a fixed order), with Explorer first, so an entry keeps its place from one library to the next.
- Rejected: keeping rows with icons; moving layout and order back to a top bar button.

## 2026-12-14 — Player: "next" always offered and looping, "close" in the notification
- Android shows "next" only when there is a next track, so it vanished on the last one. The developer chose to keep it, looping to the first, and to add a close button.
- `LoopingNextPlayer` (Media3 `ForwardingSimpleBasePlayer`) adds the command for the session; only the button loops, not playback. Close is a custom session command with a stop icon.
- Both are Media3 unstable API: the `@UnstableApi` opt-in now covers the playback package as well as the video screen.

## 2026-12-14 — Gallery, Music and Comics each get a panel and a menu button
- Asked by the developer: the three libraries as if they were apps of their own. Each panel replaces the explorer's there and takes over the selectors and chips of the top of the screen.
- A menu button comes back in these three screens only, in place of the back arrow (the system's Back still leaves): a panel reachable by swipe alone would not be found, and here it is the only way to the views. The explorer keeps its swipe without a button.
- Rejected: swipe only; a bottom bar per library (takes height, and no room for filters).
- A wide window keeps the panel fixed, as the explorer does with its pane.

## 2026-12-14 — Comic library: one flat wall, namespaced tags (built the same day)
- Chosen by the developer: all comics in one wall of covers, organised by `namespace:value` tags on top of the existing tags. This replaces the "no library of its own" of the reader.
- Rejected: one folder per series, series plus hand-made collections.
- The wall reads the system media index, like the music library (fast, but a file it has not indexed yet is missing), and keeps each cover as a small JPEG in the app cache.
- Reading state in Room (version 8, automatic migration, one new table) instead of the settings file, which only kept 50 places and no "read".
- A namespace is only the text before a colon in an ordinary tag: no schema change, old tags and exports unchanged. A space in a value still becomes "-", so that `#artist:big-boss` stays one searchable word.

## 2026-12-14 — Comic reader: horizontal strip through an "In landscape" setting (built the same day)
- Chosen by the developer: in landscape, the same layout as in portrait or a horizontal strip, so turning the phone adapts and portrait is left alone. The zoomable list now works on both axes (`ZoomableStrip`; `ZoomableColumn` is its vertical case).
- Rejected: a third value of the scroll button (to be switched by hand at each rotation). A double page in landscape stays possible besides it.

## 2026-12-14 — PDF zoom, then a CBZ reader (F19)
- Asked by the developer; built in steps, one commit each.
- PDF zoom widens the layout of the list (not a scaled layer), so scrolling stays exact to the edges and pages are rendered again when the fingers lift. Rejected: a `graphicsLayer` scale over the list (ends out of reach, blurry text).
- CBZ: two settings, the scroll (page by page, continuous vertical) and the direction (left to right, right to left). Continuous horizontal scroll is wanted later. Rejected for now: a turned view (the phone rotates), a direction remembered per file, a comic library of its own.

## 2026-11-24 — GitHub releases: version from Git, `release.ps1` + `/release` skill
- Asked by the developer: publish signed APKs as GitHub releases without editing anything by hand.
- Version from Git: `versionCode` = number of commits (154 at this date, above the old hand-kept 15, so installs still update), `versionName` = latest `v*` tag without the "v" (no tag: "0.0.0-dev"). Rejected: a counter edited by hand.
- `release.ps1 -Version X [-Publish]` and the `/release` skill (APK named `zettai-explorer-X.apk`): checks, tag, build, version and signature check (debug key refused), then push and `gh release create` only after the developer's yes. Rejected: GitHub Actions (the key would have to live in repository secrets).
- **Debug and release are two apps** (chosen by the developer): the debug build is `com.sonson.zettaiexplorer.debug`, named "Zettai Explorer Dev" with an inverted icon, paper on ink (`src/debug/res`), with its own data and signature; the release keeps `com.sonson.zettaiexplorer`. A dev build can no longer replace or erase the release on the daily phone. Nothing in the code depends on the package name (the FileProvider authority is built from it). Rejected: signing the release with the debug key to update the old install in place (no data import, but a public key and a release that a dev build could overwrite).
- Signing key: **a key of its own** for this app (`zettai-explorer.jks`, outside the repository, with `keystore.properties` ignored by Git; the certificate carries only the app's name). `release.ps1` refuses an APK signed with the debug key. Rejected: a key shared with anything else (a loss or leak would reach further). **Back the key up**: without it no later release can update the installed app.
- Consequence, once: the installs made so far (package `com.sonson.zettaiexplorer`, debug key) cannot be updated by a release signed with the new key. Export the data first (Settings, Data), install the release (the old app is uninstalled), then import. Later releases update in place. The first release `v1.0` was published signed with the debug key before this choice: it must not be installed (superseded by `v1.1`).

## 2026-11-15 — Picture batch (F18): reuse the archive job machinery
- Asked by the developer (chosen from the backlog, framed one question at a time): resize + convert + remove the location, combinable (over adding "compress under a target size" or a single "optimise for sharing" button); started from the selection bar's More menu in the explorer **and** the Gallery (over the explorer only); **copies next to the originals, never a replacement** (over a replace switch or a dedicated folder); **in the background with a notification and Cancel** (over running on the page).
- Chosen without asking: the job rides the existing archive pipeline (`ArchiveKind.Images`, `ArchiveJob.images`) instead of a second store, tracker, runner, worker and notification: a few lines against several hundred, at the price of a name ("archive") that now covers any file job, kept to avoid a rename across ~15 files; the copy is the image editor's own `save` (decoder, `.part`, EXIF kept, date kept), so there is one image writer; a PNG or WebP copy never carries a place, so the "no location" tag is only added for JPEG; GIFs are excluded (the editor does not take them either); no free-space check (unlike an extraction, the copies are not larger than their originals, except a PNG conversion of a photo, which can be: not guarded); one job at a time with the zip and extractions.
- Added the same day at the developer's request: the viewer's actions sheet has the same entry for the picture on screen (still pictures only), reusing the dialog and the job; no new logic.
- Checked: 16 unit tests (7 on the options and names, 9 on the processor with a fake editor: next to the original, never overwrites, a failure named and the rest done, a stop keeps what was written, progress); on an emulator two PNGs became `*-50pct.webp` next to their originals, which were untouched, with their date. Not checked: a photo with a location (the EXIF tags), a HEIC, a big batch (memory and time), the Gallery entry, the notification, Cancel mid-batch, the output size (pixels) read back.

## 2026-11-15 — Storage clean-up page (F17)
- Asked by the developer (chosen from the backlog, then framed one question at a time): three lists, **large files, APK, screenshots** (over also adding old downloads); one page with three chips in the Tools fold (over three home tiles or stacked sections); large files above a size chosen in four steps, 100 MB by default and kept (over a fixed size or the N biggest); **all** APKs and screenshots by folder name (over APKs older than 30 days or screenshots by file name).
- Chosen without asking: it scans every volume with the global exclusions only (not the per-view folders, which are about what the views show); the list is sorted biggest first for large files and oldest first for the others; a list is scanned when its chip is first chosen; the selection is dropped when the chip changes; deletion goes to the trash like everywhere else (never permanent) and reuses the shared delete question; `FileSource.scan` was extended (`minSizeBytes`, `accept`) rather than writing a second walker. No new permission or dependency.
- Checked: 10 unit tests on the view model and the pure part, 2 on the scan; on an emulator the three chips, a 120 MB test file listed, picked and moved to the trash (found in `.trash`). Not checked: a large real volume (walk time), light theme, tablet, a screen reader.

## 2026-11-15 — Checkpoint after the tabs and the archives (5 commits since the morning's checkpoint)
- **State**: gates green at the last commit (`testDebugUnitTest`, `lintDebug`; R8 release compiles), no TODO, no secret in Git, no open question, no new permission. Versions checked online that day (Google Maven, Maven Central, services.gradle.org, stable only): all 22 catalogue versions and Gradle 9.9.1 current. Security advisories not searched.
- **Found and fixed**: `CLAUDE.md` still said "three patches behind" and the SPEC's overflow-menu list lacked "New tab" (both corrected); the Back-on-a-tab's-home bug found on the emulator had no test (`BrowserTabsTest`, 5 tests on the ViewModel, added).
- **Deferred**: files over 400 lines: `BrowserViewModel` 546 (the tabs added ~30), `VideoEditorScreen` 542, `AppRoot` 516, `BrowserScreen` 488, `Glyphs` 473 (data), `BrowserTopBar` 423, `AudioLibraryScreen` 409; the `TabCoordinator` split was done the same day (`BrowserViewModel` 546 to 529 lines: a small gain, the file is still over 400; what remains is spread over many small delegating methods, so the next real cut would be a group of related methods, e.g. the selection or the search, to be decided when the file is touched again). Still to measure on a real phone: a scan, an export restored after a reinstall, a physical SD card.

## 2026-11-15 — Archives, slice 3: 7z, tar, gz, bz2, xz with Apache Commons Compress; no rar
- Libraries (versions checked on Maven Central that day): `org.apache.commons:commons-compress` 1.28.0 (Apache-2.0, Apache Software Foundation; released 2025-07-29) and `org.tukaani:xz` 1.12 (0BSD; needed by Compress for 7z LZMA and xz). Approved by the developer, one question. **rar rejected**: junrar 8.1.2 would add the restrictive UnRar licence and `slf4j-api`; a rar still opens with another app.
- Design: each format only walks its entries (`CompressFormats.kt`), so the extractor's safety rules are unchanged. A failure while an entry's content is read becomes a `ZipException` (the extractor already reports it as a damaged entry). Tar links and device files are unsafe entries. Memory: dictionaries above 96 MiB are refused (`MemoryLimitKiB`), chosen without measuring as a heap-safe bound for the default (non-large) heap. Known gap: a single `.gz`/`.bz2`/`.xz` has no declared size, so a decompression bomb is not caught by the free-space check (the same holds for a zip that lies about its sizes).
- Checked: 11 unit tests (7z, tar, tgz, tar.bz2, tar.xz, single gz/bz2/xz, zip-slip, symlink, truncated gzip, junk), R8 release build compiles, a `tar.gz` made on an emulator browsed and extracted. Not checked: a real 7z or xz on a device, a release APK smoke test.

## 2026-11-15 — Folder tabs: one ViewModel, the live fields are the active tab
- Why: the clipboard and paste progress must be shared, and ~15 coordinators are bound to one `BrowserState`; a list of per-tab `TabView` snapshots swapped into the live state touches none of them (a ViewModel per tab would have needed a shared clipboard and re-wiring each coordinator). Back on a tab's home closes the tab (browser habit, chosen without asking). Tabs are not persisted.

## 2026-11-15 — Gradle 9.8.2 → 9.9.1
- Why: 9.9.1 is the current release on services.gradle.org (checked that day); wrapper regenerated with `./gradlew wrapper` and the checksum of the `-bin` zip from the same site.
- Checked: `./gradlew testDebugUnitTest lintDebug` green. Release build and emulator smoke test not re-run.

## 2026-11-15 — Checkpoint after the terminal (140 commits, 16 since the last one)
- **State**: 958 tests and the lint green, no TODO, no secret in Git, no open question, no permission added. Versions checked online that day (Google Maven and Maven Central, stable only): everything current except `ksp` 2.3.13 to 2.3.14 (patch) and `kotlinx-serialization-json` 1.12.0 to 1.13.0 (minor). Security advisories were not searched.
- **Found and fixed**: tapping a page's Back arrow three times quickly emptied the navigation stack and crashed the app (`pop()` now keeps the explorer, commit `3df7489`); a quick double tap can still close two stacked pages. Docs: `BRIEF.md` and `CLAUDE.md` said the app makes no network call; they now say the terminal's commands can reach the network (the app's own code still does not).
- **Deferred, to ask one at a time**: (1) none left of the dependencies: `ksp` 2.3.13 to 2.3.14 and `kotlinx-serialization-json` 1.12.0 to 1.13.0 were done the same day (versions checked on Maven Central; 1.13.0 is a rollback of 1.12.0's wrapping of serializer exceptions in `JsonException` plus a faster `JsonElement.toString`, read on GitHub; the import catches any `Exception`, so it does not depend on the type; tests, lint and the debug build green); (2) `AndroidShell` has no automated test (it starts a real process: only the emulator covered it); (3) `AppRoot` was 589 lines (549 at the last checkpoint): the `Screen` keys (75 lines, declarations only) moved to `ui/Screen.kt` the same day, leaving 516; the entries of the `NavDisplay` are the next cut if it grows again.
- Other files above 400 lines, known and left: `VideoEditorScreen` 542, `BrowserViewModel` 515, `BrowserScreen` 481, `Glyphs` 473 (drawings), `BrowserTopBar` 414, `AudioLibraryScreen` 409.

## 2026-11-14 — A built-in terminal (plain Android shell, no dependency)
- Asked by the developer ("a terminal, in which I could use Claude Code"). Chosen (asked): a terminal **inside the app, on the Android shell**, and **no new dependency**: a home-made Compose page (log + one input line) over `ProcessBuilder("/system/bin/sh", "-c", line)`, one process per line. Rejected: a bridge to Termux (the only way to really run Claude Code, which needs Node or a glibc binary, git and the network; offered first, not chosen), Termux's `terminal-view` library (a real emulator and PTY, but published only on JitPack, a new Maven repository the library policy forbids without approval; offered, not chosen), copying Termux's emulator code into the project (about 10,000 lines plus JNI to maintain).
- **Consequences, told to the developer**: no PTY, so no full-screen programs (vim, top), no colours (ANSI sequences are stripped), no input once a command started (its stdin is closed); **Claude Code does not run in it** (Android 10+ refuses to execute binaries from the app's writable storage, and Claude Code needs Node or a glibc build). A lone `cd` is handled by the page (each line is its own process, so a `cd` could not carry over); `cd x && ls` runs in the shell and does not move the page. Commands run with the app's own rights (all-files access): **`rm` does not go through the trash**; the page's empty state says so. The app's own code still makes no network call; a command the user types can.
- Decided without asking (conventional): entry "Terminal" in the Tools fold (off in a result list), starting in the folder being browsed; HOME and TMPDIR point to the app's private folders; the log keeps the last 5,000 lines and cuts a line at 4,000 characters; output is sent in batches (everything waiting, up to 200 lines) so a fast command does not flood the UI; a command can be stopped (the process is destroyed). Not doing: tab completion, several tabs, input to a running command, a saved log. Command history (↑ / ↓ buttons, session only) was added the same day at the developer's request.
- **Keyboard (2026-11-14)**: the activity now has `android:windowSoftInputMode="adjustResize"`. Without it the system also panned the window up when the field at the bottom took focus, on top of `imePadding`, which left a huge gap above the keyboard and pushed the top bar off screen (seen on an emulator, reported by the developer). The terminal's field is no longer disabled while a command runs: that dropped its focus and closed the keyboard after every command.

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

## Archived entries
Moved unchanged to `docs/archive/DECISIONS-2026.md` (2026-10-25, then every entry up to 2026-10-31 on 2026-11-12); read it when one of these topics comes up.
- 2026-10-31 — Home page and folder tabs (F12): decisions
- 2026-10-31 — Video editor: a trim strip and a preview of the result
- 2026-10-31 — "Folder" in the selection bar of the lists of results
- 2026-10-31 — Folders to include or exclude for each view
- 2026-10-31 — The settings split into a list of categories and sub-pages
- 2026-10-31 — Renaming several files, modelled on the Finder
- 2026-10-31 — The burger button removed: the panel opens by swipe only
- 2026-10-31 — The side panel opens from any list page
- 2026-10-31 — Separators in the drawer and the pane, a headphones icon for Music
- 2026-10-31 — Home tiles: the background removed (supersedes the faint icon and the wash of the entry below)
- 2026-10-31 — Home tiles made fuller and easier to tell apart
- 2026-10-31 — Home page, slice 1 built (F12)
- 2026-10-31 — Sort button in the top bar (supersedes the View fold of the entry below)
- 2026-10-31 — Explorer overflow menu reorganised (two folds)
- 2026-10-31 — Editing audio tags (F11, step 3): library and scope
- 2026-10-26 — Music library and player folders (F11, step 2)
- 2026-10-26 — Third theme "Ink", from the launcher icon
- 2026-10-26 — Version 0.5.0 (versionCode 6)
- 2026-10-26 — Audio player and tag editing: scope and order (F11)
- 2026-10-25 — Version 0.3.0 (versionCode 4)
- 2026-10-25 — The viewer reads its list again at every opening (a copy opened as the original)
- 2026-10-26 — "HTML" and "Audio" type shortcuts
- 2026-10-26 — HTML viewer (plain pages and Claude artifacts)
- 2026-10-26 — Version 0.4.0 (versionCode 5)
- 2026-10-26 — Duplicate finder
- 2026-10-26 — "Frame": a picture taken from a video
- 2026-10-26 — Tidying from the checkpoint: the editor's saving is tested, two big screens split
- 2026-10-26 — The private vault (phase 3) is set aside
- 2026-10-26 — Copies are named after what they changed
- 2026-10-25 — The explorer and the Gallery read again when an export ends
- 2026-10-25 — An export that starts opens the list of exports
- 2026-10-25 — Deleting asks first, with no undo banner
- 2026-10-25 — Exports list and per-export notifications
- 2026-10-25 — Gallery mosaic: Aves's look-ahead rule (developer asked to look at how Aves lays it out)
- 2026-10-25 — Checkpoint after the editors (18 commits)
- 2026-10-25 — Image editor (F8)
- 2026-10-25 — Gallery (F9)
- 2026-10-25 — A rotation no longer pauses the video
- 2026-10-25 — Large PDF measured on a real phone
- 2026-10-25 — Image zoom about the fingers
- 2026-10-25 — Checkpoint after the media viewer and the drawer (10 commits)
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
