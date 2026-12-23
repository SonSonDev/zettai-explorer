# Decision log
One entry per decision, newest first. A decision is only changed by a new entry that supersedes it.
Not logged: visual tweaks, tuning values, reverted trials.




## 2026-12-23 — Static shortcuts name their package in clear
- Found on a real launcher: a `@string/shortcut_package` in `targetPackage` reaches the launcher unresolved, so Comics, Gallery and Music did not start (the 2026-12-17 shortcuts never worked from a launcher). The package is written out in the release `shortcuts.xml` and in a debug copy under `src/debug/res/xml`; the per-build-type `resValue` is gone. Also: their icons are now drawn on the dark disc, since the launcher paints a static shortcut's icon on white.

## 2026-12-23 — Launcher menu: Comics, Gallery, Music and the last item opened
- Asked by the developer (which launcher features are worth having; "why not Music?"; "is it configurable?"): a launcher shows about four shortcuts on a long press, the static ones first, and an app cannot choose how many. Four fixed ones left no room for a dynamic one, so Recent (the page is on the home page) and FTP (it has its quick settings tile) were dropped for Music; the fourth place is the dynamic "Continue: name" shortcut of the last page or comic opened (F25), never from the vault. No setting for it. Rejected: 2 fixed + 2 dynamic, 4 fixed with no dynamic, a pinnable comic collection (declined), a quick settings tile to lock the vault (the vault already relocks 5 minutes after the app is left; asked and left out for now), a home screen widget (needs Glance or RemoteViews: later, if wanted).

## 2026-12-23 — Pinned shortcuts to pages, comics and folders
- Asked by the developer (can the launcher hold shortcuts to HTML files that open in the app?): yes, as pinned shortcuts (`ShortcutManagerCompat`, AndroidX already in use: no new library, no permission). One mechanism for a page, a comic and a folder, since the link (`AppLink.View` / `OpenFolder`) already existed for notifications and from other apps. Never for the vault (names on the home screen, and a skipped lock). The icon is drawn by the app (dark disc, white glyph, adaptive bitmap) because a white vector alone would vanish on a light launcher. A target that is gone gives a message and the nearest folder left, for every link, not only shortcuts. Rejected: HTML only (the cost of the others is one menu entry), every file type, a thumbnail of the page as icon, dynamic shortcuts of the last pages (they would crowd the long press menu).

## 2026-12-22 — Tidy up runs what does not need the locked vault
- Asked by the developer: The run used to be all or nothing: one line into the vault made the whole batch wait for the unlock, so lines unrelated to the vault could not run either. Now `splitWaiting` (pure, tested) separates the lines whose destination is in a locked vault; the others run at once, the waiting ones are shown as such and can be run after an unlock from the same confirmation. Rejected: unlocking automatically, and keeping the single batch with a clearer message.

## 2026-12-21 — Comic collections that nest, apart from the tags
- Asked by the developer (3 manga series, mostly one shots; `serie:` tags felt odd, and series have sub-series): a collection system of its own for comics, with sub-collections. A collection lists comics by path, in no order of its own (the wall's sort applies); a comic can be in several; nothing is copied or moved.
- This reverses the 2026-12-14 rejection of "series plus hand-made collections": lived with, the tags gave no order and no nesting. Tags stay for what crosses series (artist, parody, colour).
- Stored in Room (version 11, automatic migration): `comic_collection(id, name, parentId)` and `comic_collection_item(collectionId, path)`. Sibling names are unique ignoring case and accents (the store enforces it); a move never loops; deleting a collection deletes what is below, never a comic. Exported as `comicCollections`, each by its names from the top level.
- **Same day, asked by the developer: one collection per comic, and a "No collection" view.** Adding a comic to a collection moves it (the store takes it out of the others first; an import keeps a comic in the collection it is already in): a series is a list with an order, a cross-cutting group is a tag, and a comic never shows twice or counts twice. The top level of the Collections view then lists only the collections (the many one shots would drown a few series), and the loose comics have their own panel entry "No collection", the place to sort what is left; the one shots stay in "All comics". Rejected: a fake "No collection" collection cell (a special object that cannot be renamed, moved or deleted); several collections per comic. No schema change: the rule is kept by the store, so the Room version stays 11.
- **Same day: managing a collection from the wall.** Asked ("can't we organise the comics and the sub-collections?"): a long press on a collection's cover opens its actions (rename, move, delete) instead of making the user open it first. A hand-made order (sub-collections and comics) was offered and not chosen: names and the natural name sort already give the series' order; to be asked again if the sort gets in the way.
- **Same day, asked by the developer: no empty collection, and none that leaks the vault.** Rule: a collection is shown only if it holds a comic the wall lists now (`visibleFor`, in the pure domain code), counted through its sub-collections; the hidden ones are absent from the wall, the pickers and the trail. Hence collections are made only from a selection (inside the open collection when there is one), the menu entries "New collection" and "New sub-collection" are gone, and the store deletes a collection that has lost its last comic (only the ones that had comics before the change, so a collection just created is not swept). Collections whose comics are only out of sight (locked vault, absent card) are kept in the database. Rejected: keeping a just-created empty collection visible until left (more state for a rare need); pruning by what the screen sees (it would delete the vault's collections whenever it is locked). No schema change.
- **Same day: ordering by hand, optional.** Asked: "how do we order comics, collections and sub-collections?" Automatic stays the default (names; the wall's sort for comics). A nullable `position` on `comic_collection` and on `comic_collection_item` (Room 11 → 12, auto-migration, migration test) holds the hand-made order: null = automatic, so there is no mode flag and the top level needs no row; a level is "ordered" when any of its members has a position; a new member has none and comes last. The first arrow press writes positions for the whole level (hidden members included, so a locked vault's collections keep their place). Gesture chosen by the developer: a **Reorder** list sheet with ▲ ▼ arrows (reliable, accessible), no drag and drop (no approved library, a hand-made drag in a grid is fragile). The collection's cover and counts do not depend on the order.
- No conversion of the existing `serie:` tags (asked: "without conversion").
- Rejected: `serie:a/b` in the tags (a second hierarchy inside a flat system, tag tools would all need to understand `/`); the folder tree as the hierarchy (a comic is in one folder only).

## 2026-12-20 — Favourite and Share in the viewer's bar
The two most used actions took two taps ("more", then the row). They are now icons in the bottom bar next to "more"; the sheet keeps them too. Rejected: moving the whole sheet into the bar (too many icons for a phone width).

## 2026-12-20 — A Tools tile replaces the tools fold of the home menu
The seven tools (clean-up, vault, tidy up, rules, terminal, FTP, exports) were hidden two taps deep in the overflow menu's fold, which a new user never finds. They now have a tile in the Storage section (`HomeEntry.Tools`) opening a page of rows; the menu keeps Refresh, Trash, Settings. Rejected: a new bottom-bar tab (the bar is for the libraries), keeping both entries (duplicates).

## 2026-12-20 — Deleting vault comics from the Comics wall
- Decision (developer's request, wall including the vault): Delete on the wall also takes comics of the vault, deleting them for good (`FileOperations.erase`, as the vault page does) after a dialog that says so; a mixed pick trashes the others. Rename stays closed for vault comics. Rejected: a delete button in the reader (not asked), a trash inside the vault.

## 2026-12-20 — Removing comic pages inside the vault
- Decision (developer's request): the comic reader may remove pages from a comic of the vault. The rewrite is the same (copy aside, verify, swap), but the old version cannot go to the Trash, which lies outside the vault and would show it: it is set aside under a hidden name, the copy takes its place, then it is deleted (`ComicPageRemover.swapForGood`); the dialogs say it is final. Rejected: a trash inside the vault (a new feature for one use); refusing the edit (what was there). Renaming and deleting from the Comics wall stay closed for vault comics (the vault page does them).

## 2026-12-20 — Selection bars made consistent (first step of the UX review)
- Decision (developer's choice after the review of every button): Delete sits alone on the far right in the explorer, the Gallery and the comic wall (it was on the left in Comics); "Move to… / Copy to…" join the explorer's More menu, reusing the Gallery's folder picker and the explorer's paste (no clipboard involved); the results-list action "Folder" is renamed "Open folder". Rejected: a new destination flow of its own (the picker and the paste already existed); dropping Cut/Copy (still the way to pick a destination by browsing). Next in the review: tools and vault entry points, the viewer's direct actions, an explorer tree button.

## 2026-12-19 — The Vault row of a library panel unlocks and stays
- Decision (developer's choice): in Gallery, Music and Comics a locked vault is only unlocked by the panel's Vault row, so the library stays and the "Vault only" switch appears; an open vault leads to the vault page. Before, the row always opened the vault page, which threw the user out of the library they wanted to filter. Rejected: also turning "Vault only" on at once; keeping the redirect.

## 2026-12-19 — The home is a page of its own; folder tabs only in the explorer
- Decision (developer's request): the home leaves the explorer. `Screen.Home` + `HomeViewModel` (layout, counts, volumes) is the base of the back stack and the first tab of the bottom bar (**Home · Explorer · libraries**); the Explorer tab always shows the explorer as it was left. The folder tabs live in the explorer alone: a new tab opens at the root of the internal storage, Back at a tab's root closes it, Back on the last tab's root leaves the explorer for the home. Reverses "the Explorer tab always leads to the home" of the same day.
- Step 2 (same day): the types and Favourites get a page of their own, `Screen.Results`, which reuses the explorer's screen and ViewModel in a `resultsOnly` mode (no tabs, tree or panel) rather than a second ViewModel: a second one would not share the clipboard (cut in Images, paste in a folder). Leaving the page calls `leaveResults`, so the explorer never shows a type view. Rejected: a separate ViewModel and list screen (duplicates selection, tags, rename, vault, paste).
- Side fix: the explorer's Back handler stands aside while its panel is open (`LocalPanelOpen`), so Back closes the panel first.
- Rejected: a sixth "Types" tab (too tight on a phone).

## 2026-12-19 — Home is the front page again; the explorer's panel is the folder tree
- Reverses "Explorer opens on the folders" (below): the app opens on the home, the Explorer tab always leads to it (`leaveHome`, `startAtHome` and the home's recent files and fold of File types removed). Why: nearly everything the old panel offered is a tile of the home, so the panel on the home was redundant.
- No side panel on the home; the explorer's panel (phone drawer, tablet pane) holds only the folder tree. Section tabs are always at the bottom, on every width: the "Section tabs" setting (`tabsAtBottom`) and the bar in library panels are gone. Kept: the home's search field, Storage first, dimmed zero tiles, no orphan tiles, the root title "Explorer".
- The home's top bar is titled "Explorer" (like the tab and the folders' root); the tab strip still says "Home" for a home tab.
- The FTP page no longer opens with its explanatory paragraph (same rule as the other how-to texts); what stays out of the transfer (the vault, the trash) is in `spec/F22-ftp.md`.
- Rejected: keeping a shortcut list in the panel (duplicates the home); keeping the setting (two modes for little gain).

## 2026-12-19 — Top bar title "Explorer" at a volume's root
- The title and the path bar both said "Internal storage" at a root; the title now says "Explorer" there (like the bottom tab), the path bar names the volume. Rejected: hiding the path bar at the root (it holds the volume switcher).

## 2026-12-19 — Explorer opens on the folders; the home page is the new-tab page
- Decision: the app starts on the internal storage's folders and the Explorer tab leads to the folders (`BrowserViewModel.leaveHome`, `startAtHome = false` from `MainActivity`); the tile grid stays as the page of a new tab and of Back from a volume's root. Step 1 of 3: the home page's content (search, places first, recent files, no duplicates of Gallery and Music) and the landscape grid come next.
- Why: the Explorer was the only bottom tab that did not open its own content; Gallery, Music and Comics open on theirs. The panel (`DrawerPanel`) already lists places, types, Favourites, Recent and Tags.
- Step 2 (same day): the page puts Storage first, dims zero-count tiles and picks each section's row size to avoid orphan tiles (`domain/homeRowSize`, grid of 60 columns). Step 3: a search field (name search over the volume being browsed, not every volume) and the four newest recent files that still exist (`BrowserViewModel` takes the recents as a `Flow<List<String>>`; `BrowserState.homeRecents`). Step 4: the File types section is folded by default (a title with a triangle; the developer asked for one "Types" tile, a folding title does the same without a new screen); the panel and Settings → Home are untouched.
- Rejected: dropping the home page (a new tab would have no start page); a separate "Explorer library" screen (the folder view already is one).

## 2026-12-19 — No how-to text in the interface
- Asked by the developer: the FTP page told how to type the address in Windows Explorer or FileZilla; the user knows how to use FTP and wants a clean interface. Removed everywhere: that FTP line (and the 10 minutes note, still in the spec), the vault, favourites and tidy-up empty states' instructions, the hint of the picture editor's hide tool, the home page reorder hint of the Settings, the hint of the Tags page, the hint of an empty Music library, and the "how to add tags" half of the three empty tag states. The terminal keeps only its `rm` warning.
- Kept on purpose: what happens to the user's data (trash, copies, FTP not encrypted, vault password) and the one-line descriptions of Settings options. Rule added to `DESIGN.md`. The FTP page still opens with its paragraph on what the server does; left for the developer to say.

## 2026-12-19 — Checkpoint after the Compose 1.13 move and the comics page rule (12 commits since the last one)
- **Found**: every dependency of the catalog is at its latest stable release (checked today on Google Maven and Maven Central; Media3 1.12, Room 3.1 and Lifecycle 2.12 exist only as release candidates); no deprecation warning, no TODO, nothing private in Git, no open question. `TextEditViewModel` and `TagsViewModel` had no test. Nine files are over 400 lines (`ComicScreen` 645, then `Glyphs`, `BrowserViewModel`, `VideoEditorScreen`, `BrowserScreen`, `AppRoot`, `BrowserTopBar`, `GalleryViewModel`, `LibraryPanel`); `DECISIONS.md` 372 lines and `CHECKS.md` 363, both under the limit.
- **Done**: tests of both ViewModels (`TextEditViewModelTest` on real temp files: opening, refusals, changed flag, save, failed save; `TagsViewModelTest`: picks narrow and widen, clear, a deleted tag leaves the picks, a deleted file is not listed).
- **Done, later the same day**: `ComicScreen` (645 lines) split into `ComicScreen` (423: the reader, its bars and the reading state) and `ComicPages` (245: page by page, facing pages, the strip, what loads a page); no behaviour change.
- **Looked at, left as is (2026-12-19)**: `BrowserViewModel` (544 lines) is already a facade over about fifteen coordinators (paste, favourites, tags, rename, delete, tabs…); what remains is one-line delegations and the state transitions of browsing, so splitting it more would only add a layer. Only its misplaced comments and a fully qualified type were tidied. `BrowserScreen` (525 to 394 lines: `BrowserActions` and `BrowserMessages` moved out) and `GalleryViewModel` (459 to 341: the state, the events and `Shown` moved to `GalleryState.kt`) were split the same day; `AppRoot` is one 370-line composable that wires every screen of the navigation and is left whole. `Glyphs` is a list of icons.
- **Deferred**: the other long files, only when touched; archiving `CHECKS.md` at its next big addition; Media3 1.12, Room 3.1 and Lifecycle 2.12 once stable; the real-phone checks (FTP from Windows, vault fingerprint and lock, a physical card, a large vault, TalkBack).

## 2026-12-17 — A page without a partner lies where a pair starts
Decision: in two pages, a page that is alone only because no partner is left (12 pages with a lone cover: page 12) lies on the side a pair starts, left in left to right and right in right to left, instead of the cover's side. The cover, a page marked alone and a spread keep the old rule; a side chosen by the reader still wins. Why: a printed book puts a last odd page on the left of its spread, and the same side as the cover looked wrong. Alternative rejected: leaving it, with the side fixed by hand per page. Pure rule `partnerlessPages` + `loneOnRight(..., partnerless)` in `ComicSpreads.kt`, tested.

## 2026-12-17 — compileSdk 37.2, Compose BOM 2026.12.00 and Coil 3.7.0 together
- The deferred bump of the checkpoint, done: `compileSdk` 37 with minor API level 2 (SDK platform 37.2 was installed; `targetSdk` 37 and `minSdk` 34 unchanged), BOM 2026.12.00 (Compose 1.13) and Coil 3.7.0 (versions checked on Google Maven and Maven Central that day). Tests, lint and the debug build green; the Tags page was seen working on an emulator.
- Done the same day: the four `Slider`s go through `ui/theme/ControlledSlider` (Material's slider now keeps its value in a `SliderState`; the helper puts the caller's value in it at each composition, as the old overload did) and `ModalSheet` uses `rememberBottomSheetState` (hidden at first, hidden and expanded only). Seen working on an emulator: the comic page slider (right to left) and the viewer's actions sheet.
- Password fields done the same day: the FTP page and the vault export/import dialog use `OutlinedSecureTextField` with a `TextFieldState` held by the screen (not saved, as before), always fully hidden unless the FTP "Show" button is pressed. The text editor (`EditorField` in `TextEditScreen`) uses the state-based `BasicTextField` with a `TextFieldState` it starts from the loaded text, and reports every change to the ViewModel (unchanged: it keeps the text, the "changed" flag and what Save writes). No Compose deprecation warning is left.

## 2026-12-17 — Tags page: combinable tags with a result list (mock-up A)
- A home tile opens a page where tags are picked to narrow a list of everything that carries all of them, rather than a tag list with one result page per tag (no combination) or a mix with the Manage page (browsing and administering stay apart). The counts on the other chips are what would be left if they were picked too, so a pick never leads to an empty result unless asked. The tile counts the tags in use.

## 2026-12-17 — Launcher shortcuts: static, through the app links
- Four static shortcuts (Recent, Comics, Gallery, FTP) rather than dynamic ones: nothing to keep up to date and no code at run time. They reuse `AppLink`, so the activity has one way in. A static shortcut cannot use a manifest placeholder for its target package, hence a `shortcut_package` string per build type (`resValues` turned on).

## 2026-12-17 — Checkpoint after the comics, tags and recents work (225 commits, about 85 since the last one)
- **Found**: dependencies behind on 10 libraries; `DECISIONS.md` at 441 lines; `ComicLibraryScreen` at 401 lines (others over 400: `ComicScreen`, `BrowserViewModel`, `BrowserScreen`, `Glyphs`, `VideoEditorScreen`, `AppRoot`, `BrowserTopBar`, `GalleryViewModel`, `LibraryPanel`); the tags proposed by comic files (order, `takeFileTag`, `usedBy`) have no test of their own; no TODO, no secret in Git, no open question.
- **Done**: the log was archived up to 2026-11-12 (`docs/archive/DECISIONS-2026.md`, 352 lines left). Updated, one commit each, tests, lint and the debug build green, and the app started on an emulator: AGP 9.5.1 to 9.5.3; Navigation 3 1.2.2, Lifecycle 2.11.1, Core KTX 1.20.0; commonmark 0.33.0 and XZ 1.13; Kotlin 2.5.0 with KSP 2.3.16 (a feature release: it compiled without a change to the code).
- **Deferred**: Compose BOM 2026.12.00 and Coil 3.7.0 both pull Compose 1.13, which needs `compileSdk` 37.1 or later (the build stops at `checkDebugAarMetadata`: "compile against 37.1 or later"); tried and reverted. Moving `compileSdk` to 37.2 is a separate task (it only lets newer APIs be used; `targetSdk` and `minSdk` stay) and it needs that SDK platform installed. Compose 1.13 also deprecates the `Slider`, `VisualTransformation`, `BasicTextField` and `rememberModalBottomSheetState` forms the app uses (warnings only for now). The tests of the file-proposed tags (`ComicFileTagsTest`) and the split of `ComicLibraryScreen` into three files were done the same day.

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

## Archived entries
Moved unchanged to `docs/archive/DECISIONS-2026.md` (2026-10-25, every entry up to 2026-10-31 on 2026-11-12, then every entry up to 2026-11-12 on 2026-12-17); read it when one of these topics comes up.
- 2026-11-12 — New file, and editing any extension as text
- 2026-11-12 — Text files can be edited (≤ 1 MiB)
- 2026-11-12 — Video resume: automatic, long videos, kept across launches
- 2026-11-12 — The video player: an empty picture, one bar, a sheet, gestures
- 2026-11-12 — Checkpoint after the explorer basics, the buttons and the modals (124 commits, 17 in this session)
- 2026-11-12 — Move to / Copy to in the Gallery
- 2026-11-12 — Four button roles in the Ma style (decided on a mock-up, not built)
- 2026-11-12 — Modals: a bottom sheet for lists, refined centred dialogs for questions (decided, not built)
- 2026-11-11 — Go to path
- 2026-11-11 — A text viewer, native, first 1 MiB
- 2026-11-11 — Copy path
- 2026-11-11 — A "More" menu in the explorer's selection bar
- 2026-11-11 — Properties of a file or folder in the explorer
- 2026-11-11 — The explorer keeps its sort and list/grid choice
- 2026-11-11 — New folder from the overflow menu
- 2026-11-08 — Zip: browse, extract and create (slice 2 of the archives)
- 2026-11-08 — Markdown viewer and archives: scope and libraries
- 2026-11-08 — Gradle daemon pinned to JetBrains JDK 25
- 2026-11-08 — Android Gradle Plugin 9.4.1 → 9.5.1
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
