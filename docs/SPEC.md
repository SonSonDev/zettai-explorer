# Product specification
Source of truth for scope and behaviour. Status: `planned` · `in progress` · `done` · `dropped`.

## Overview
Zettai Explorer is a file manager + media gallery for Android 14+ (phone and tablet). Home is a folder explorer; media
folders also offer a thumbnail grid. Files open in built-in viewers. A Gallery shows every photo and video by date, folder or collection (F9). Pictures and videos can be edited from the viewer (F8).

## Out of scope (v1)
Cloud/network storage, OCR, PDF text search/forms, Play release, Shizuku, foldable postures.

## Screens and navigation
- **Explorer** (home): the internal storage, with a switch to every mounted SD card or USB drive, type shortcuts (Images, Videos, Audio, PDF, HTML, APK, Downloads),
  breadcrumb, list/grid toggle, sort. Tablet: two panes (tree/folder + content).
- **Viewer**: image (zoom, swipe between siblings), GIF (animated), video (Media3), PDF (page by page).
- **Gallery** (F9): all photos and videos by date, by folder or by collection; opened from the drawer, the tablet pane or the shortcut chips.
- **Settings** ("Settings" in the explorer's overflow menu; since 2026-10-31 a short list of four categories, each opening its own page, Back returning to the list: **Appearance** (theme, typeface and the home page's entries), **Folders** (excluded folders and the player's folders), **HTML pages**, **Data**; each row has an icon, a title and a one-line summary). What the pages hold: the appearance (theme and typeface), whether HTML pages may use the network, the folders excluded from scans, the folders the audio player reads (see F11) and the export and import of the data (see F5, F6c, F6d). Language, trash retention and a forced light or dark mode are not settings yet.
- **HTML viewer** (F10): a tap on a `.html` or `.htm` file; the globe icon in its bar and the "HTML pages" section of Settings control the network.
- **Permission gate**: explains and requests all-files access; clear blocked state if refused.

## F1 — Folder explorer
Status: `in progress` (checks and gaps: `docs/CHECKS.md`). The tablet
layout was checked on the phone emulator resized to 1280 x 800 dp (`wm size` / `wm density`), not on a tablet image or a
real tablet: two panes, tree expanding to the folder opened on the right, chevron without navigation, folder name
opening the folder, Images shortcut with its highlight, selection bar across the width, and the one-pane phone layout
unchanged; at exactly 720 dp the tree shows. Not checked: rotation, a foldable, dark mode and a large font in two panes.
Measured on an API 36 emulator (release build, warm cache): the Images shortcut over 50,000 files in 500 folders showed its
first rows after about 2 s and finished after about 4 s, found all 30,000 images, and the app used about 11 MB of Java heap
- Several volumes: the internal storage and every mounted SD card or USB drive (as named by the system). When there is
  more than one, the first step of the path bar reads "Internal storage ▾" (or the volume's name) and opens a menu to
  switch; the title, Back, the path bar and the tree follow the volume being browsed; Back stops at its root. The
  volumes are re-read when the app comes back to the front and on refresh: if the volume being browsed is gone, the
  explorer returns to the internal storage; a card that was plugged in appears.
- **The side panel is on every page that lists things** (2026-10-31): the explorer, the Gallery, the music library, the Trash, the Settings, the exports, the rules and the duplicates. It opens by a **swipe from inside the screen** only: there is no menu (burger) button any more (removed at the developer's request on 2026-10-31, after having been added the same day). Choosing an entry closes it; Back closes it first. An entry that is a page of its own (Gallery, Music, Trash) replaces the page being shown, so Back returns to where that one was opened; any other entry (Home, a type, Favourites, Downloads, a volume) goes back to the explorer and shows it. The panel highlights the page being shown. Not on the full-screen pages: the media, PDF and HTML viewers, the image and video editors, the tag forms and the player (a swipe there would fight zoom and paging; they close with Back). On a tablet the explorer keeps its fixed pane and has no menu button; the other pages use the panel.
- Phone navigation drawer (window under 720 dp): a panel slides in from the left with the app's icon and name on one line at
  the top (the icon at the size of a list thumbnail), then "Home", the entries the user shows (Gallery, Music, Favourites, the file types, Downloads, Trash: the list of the home page, see F12) and one entry per mounted volume (the internal storage
  first; a card or drive by its name). There is no folder tree in it (the tablet's fixed pane keeps its tree). A swipe from inside the screen opens it (one from the very edge is the system's Back gesture); the menu button that used to open it is gone. Choosing an entry closes it; Back closes it first. The swipe is off while selecting or searching. Checked on an API 36 emulator (release):
  the button at the root and in a view, the swipe, Back, the header, and the internal storage and SD card entries. Checked at a 200 % font scale too (the name stays on one line, rows stay
  readable). The own 150 ms drawer checked on an API 36 emulator (release): the button, a tap on the scrim, Back, a fast swipe open
  and closed, a slow drag released before half-way (closes) and past it (opens), and the open drawer in dark mode. Not checked: rotation.
- Path bar under the top bar: the steps from the root of the current volume to the current folder; a tap on a step opens that
  folder (the last step is the current folder). Scrolls to the deepest step on a narrow screen.
- List or grid is chosen in the overflow menu (menu, "Grid view"), kept while navigating but not across app launches
  (not stored; the settings storage exists since F5, but keeping it is not decided). The grid fits as many columns as the cell size allows; each cell is a square thumbnail
  (type label for other files) with the name on up to two lines.
- Tablet (window at least 720 dp wide): two panes under the top bar. Left (280 dp): "Home" and the shortcuts (the same list as the drawer and the home page, see F12), then the folder
  tree from the storage root (folders only, by name ignoring case, hidden ones only when shown). A tap on a folder name
  opens it in the content pane; a tap on its chevron only opens or closes it; the folder being browsed is highlighted,
  and the tree opens every step down to it when a folder is opened from anywhere. Right: path bar and the list or grid.
  The selection bar, paste bar and progress banner span the full width. On a phone nothing changes.
- Type shortcuts (tiles of the home page, rows of the drawer and of the tablet pane; the row of chips that sat at the storage root was removed on 2026-10-31): Images (images and GIFs), Videos, Audio (`mp3`, `m4a`, `aac`, `wav`, `flac`, `ogg`, `oga`, `opus`, `wma`, `amr`, `mid`, `midi`; a tap plays it in the app's audio player, see F11), PDF, HTML (`.html` and `.htm` pages, whatever the case), APK, and Downloads
  (opens the "Download" folder). A type chip lists every file of that type found anywhere on every mounted volume,
  by walking the folders (no index, so it is right after any move or delete). Results appear while the walk goes on
  (a progress bar shows it is not finished); the list/grid, sort and hidden toggles apply; each row names its folder.
  Skipped: the internal trash, hidden files and folders (unless shown), symbolic links to folders, unreadable folders.
  Selection, cut, copy, rename, share and delete work on the results; "Paste here" does not (a result list is not a
  folder). The viewers swipe through the results. Back leaves selection, then the view.
- **Sort button and overflow menu** (reorganised 2026-10-31, the menu had grown to 12 flat entries): a **sort button** (⇅) sits in the top bar between the search and the menu. It opens a panel with the four keys (Name, Date, Size, Type, two by two, a check on the chosen one) and two buttons, Ascending and Descending (a check on the chosen one). The panel **stays open** while the user chooses: a key and a direction are one tap each, as many times as wanted, and the list follows at once; a tap outside closes it. Choosing a key keeps the direction; the two are independent. The sort applies in a folder, a type view, a search and the Favourites, as before (it is not shown while searching: the search bar has no room for it, the active sort still applies). The **overflow menu** (⋮) holds: "Refresh", the "Grid view" and "Hidden files" switches, one fold **Tools** that opens in place under its title (Duplicates, off in a result list; Rules; Exports), then a rule, then "Trash" and "Settings". Choosing an entry closes the menu; the Tools fold is closed again each time the menu opens; its title row tells a screen reader whether it is expanded or collapsed. The sections below name each entry by where it is.
- "Refresh" (first entry of the overflow menu): it reads the folder (or the type view, the search, the favourites) and the volumes again, for what changed while the app was open (an export that has just finished, a file added by another app). The folder is also read again when the app comes back to the front.
- **Duplicates** (`done`; checks in the DECISIONS entry of 2026-10-26): "Duplicates" in the Tools fold of the overflow menu (off in a result list: a type view, a search, the Favourites) looks for files with exactly the same content under the folder being browsed and its sub-folders. A group is two or more identical files, shown with "n identical files · size each", biggest first; each copy shows its name, its folder below the one searched and its date. Nothing is picked for the user: tapping a copy picks it, and the last copy of a group cannot be picked (so every copy can never go). "Keep the oldest" picks every other copy of every group at once (the oldest by date, then the shortest path). A bar shows "n copies picked · size freed", "Clear", and Delete, which asks first and moves the picked copies to the trash (restorable from the Trash screen). Skipped: empty files, hidden files and folders, the internal trash, excluded folders, symbolic links to folders. Read-only until the deletion. Results appear while the search goes on, with a progress bar and the count of files looked at. The explorer and the Gallery are read again when the screen closes after a deletion.
- Browse any folder of shared storage; list or grid; sort by name/date/size/type (choosing the active key again flips
  the direction; folders always first); hidden files (dot-prefixed) toggle, off by default.
- Permission gate: explains all-files access and opens the system settings screen; re-checked on resume.
- States: loading, empty folder, error (unreadable), content.
## F2 — Selection and file operations
Status: `in progress` (checks and gaps: `docs/CHECKS.md`)
- Long-press a row to start a selection; a tap then toggles. Top bar shows the count and "All"; back or the close
  icon leaves the mode. Bottom bar: Cut, Copy, Rename, Share on the left, Delete alone on the right.
- Cut/Copy fills a clipboard and leaves selection mode; the user browses normally; a bottom bar offers
  "Paste here" (disabled with a hint in the folder the files come from, or inside a copied folder) and Cancel.
  Moving a file = long-press, Cut, navigate, Paste here (4 actions plus the navigation).
- Name clashes are settled before anything starts, because the paste then runs in the background: "Paste here"
  checks the destination and asks once per clash: Replace (the old file goes to the trash first), Keep both
  ("name (1).ext"), Skip, with "Apply to the rest". Dismissing counts as Skip. Copying into the same folder
  duplicates without asking. A name that appeared after the questions (no decision) is kept both, never overwritten.
- Cross-volume move = copy, verify (size and file count), then delete the source; a failed copy leaves the source and
  removes the partial result. Files are written under a hidden ".part" name and renamed when complete.
- **Rename several** (`done`, 2026-10-31; checks and gaps: `docs/CHECKS.md`): with two or more items selected, "Rename" opens its own page, modelled on the Finder's. Three modes, each keeping its own fields: **Replace** (find and replace text in the name, the extension or both; an "Ignore case" switch), **Add** (text before the name or after it, before the extension), **Format** (a name plus an index, a counter padded with zeros to the width of the last number with a minimum of two digits, a date `2024-10-31`, or a date and time `2024-10-31 14-05-09` taken from the modified date; the number or date after or before the name; a start number for the index and counter). The extension is kept unless the mode touches it. Under the form every selected item is listed (in the order of the list) with its current name and the one it would get, unchanged ones marked; nothing is touched until "Rename n items". A name that is empty or invalid, a name used by another item of the batch, or a name already in the folder (case ignored, other items of the batch included, so swapping two names is refused) is shown in red and keeps the button off for the whole batch (the Finder's choice: all or nothing). The renames are `FileOperations.rename`'s, one after the other in the application scope, so favourites, tags and exclusions follow as for a single rename and the work ends even if the page is closed; a rename the system refuses leaves that file as it was and is named in the final report. Folders can be in the batch (the extension rules never apply to them). Not doing: regular expressions, a rename by the date taken (EXIF), an undo of the batch, renaming from the Gallery.
- Rename: enabled for one selected item (file or folder); with several it opens the page above. A dialog pre-selects the name without its
  extension. It never overwrites: a taken name shows "A file already has this name" and nothing changes. Refused
  names: empty, containing "/", "." or "..", over 255 bytes. Changing only the letter case is allowed.
- Share: enabled when the selection holds only files (no folder). Opens the system share sheet with one file or
  several (mixed types are offered as any-type); the receiving app gets read access to those files only.
- Delete: always asks first ("Delete n items? They will be moved to the trash and can be restored"), then the selection goes to the trash; there is no "Undo" banner afterwards (the Trash screen restores). The same dialog guards the viewer and the Gallery.
- The paste runs in a WorkManager foreground service: it goes on when the screen is closed. A notification shows
  "n / total · name" with a Cancel action, and the explorer shows a banner with the same numbers and a Cancel
  button; the "Paste here" button waits for the end (one operation at a time). The first paste asks for the
  notification permission; the paste starts whether or not it is granted.
- Cancel stops between items and inside a big file: what was already pasted stays, the item cut short leaves nothing
  behind (no ".part", and a file being replaced is brought back from the trash). A message gives "n of total done".
  After a cut, the clipboard is spent either way.
- A killed process resumes the paste at the first unfinished item (progress is stored in the app's private files).
- Checked on an API 36 emulator (release build): selection, cut, paste with a clash + Keep both (files, content and
  date correct on disk), delete + Undo. Not checked: copy of folders through the UI (unit-tested), Replace and
  Skip through the UI (unit-tested), cross-volume moves on a real second volume (the copy, verify, delete fallback is unit-tested by forcing the rename to
  fail: a file, a folder tree, a cancelled copy, a source that cannot be deleted; the unreadable-source case is skipped
  on Windows), very large files,
  a process kill mid-operation, tablet.
## F3 — Internal trash
Status: `done` (checked on an API 36 emulator, release build; not checked: "Empty" through the UI (unit-tested),
folders in the trash through the UI (unit-tested), a very large trash)
- Items live in `<volume root>/.trash/<id>/<name>` with an `origin.txt`, on the volume the file came from (so trashing is
  a rename, never a copy across volumes); the trash screen lists every mounted volume and a card's items are back with
  the card; hidden because the name starts with a dot.
  Restoring never overwrites: if the original name is taken, the item comes back as "name (1).ext".
- Trash screen (overflow menu of the explorer, "Trash"): newest first, thumbnail, name, original folder, size, date
  deleted, and a note about retention. A tap selects (nothing to open there); the bottom bar offers Restore (left)
  and Delete permanently (right, red); "Empty" in the top bar. Both permanent deletions ask first and say they
  cannot be undone. Restoring reloads the explorer when the trash screen closes.
- Retention: items trashed more than 30 days ago are deleted at each app launch (30 is a constant, not a setting yet),
  and so are leftovers of an interrupted trash (a folder holding only its `origin.txt`).
## F4 — Viewers (image, GIF, video, PDF)
Status: `done` (checks and gaps: `docs/CHECKS.md`)
- Image/GIF/video: see F4b. PDF via `PdfRenderer`: paged rendering, no search/forms.
- APK and other types: shown with type icon. A tap hands the file to another app (ACTION_VIEW through the
  FileProvider): the system installer for an APK (the system asks once to allow "install unknown apps" for this
  app), whatever is installed for other types (the system lists the candidates). With no candidate, a message says
  so. Checked on an API 36 emulator: a .txt file opens the "Open with" list; an APK reaches the system installer,
  which read it through our URI (the install itself failed only because the emulator disk was full). In the release
  build the system shows its "Permission required" prompt (unknown apps) with a Settings button. Not checked: a
  completed install, the "no app" message.
### F4b — One media viewer (images, GIFs, videos), with actions
Status: `done` (checks and gaps: `docs/CHECKS.md`)
- Opening an image, a GIF or a video opens the same viewer on the images, GIFs and videos of the folder or view it came from (the list as it is at that moment, read again at each opening), in list order
  (PDFs and other files are not in it). Swiping left or right goes to the next or previous one, whatever its kind: a photo, then a video, then a
  photo. "n / m" shows the position. A tap shows or hides the bars (they fade).
- Video: it plays by itself when its page settles and pauses when another page comes. The bottom bar has the position, a seek bar and the
  duration, then previous, play or pause and next (previous and next are the neighbouring items, images included, and are off at the ends).
  A double tap on the right half of the picture goes forward 10 seconds, on the left half back 10 seconds, with "+10 s" or "-10 s" shown on that
  side. The picture is a texture view, so it fades and slides with the rest of the screen when the viewer opens (it used to appear without a
  transition). The position and the playing state survive a rotation; playback pauses when the app goes to the background.
- Images keep the zoom (pinch, double tap) and pan only while zoomed, so the swipe between pages still works at 1x. The zoom is about the
  fingers (a pinch) or the tapped point (a double tap, 2.5x; a second one goes back to the whole image; both glide in 200 ms, and a pinch stops the glide), the pan follows the finger one to
  one, and the image never leaves the screen. Checked on an API 36 emulator (release): the double tap in and out, the tapped point staying
  in place, a 300 px drag moving the image 282 px (the rest is the touch slop), the zoom-in glide (slowed down 10 times: half-way at 1.59x with the
  tapped point in place). Not checked: the zoom-out glide on screen (same code). Not checked: a real pinch (the emulator cannot make one).
  Seen once, not reproduced: the zoomed image shifted between two captures with no input sent.
- Actions on the file on screen, in an icon-over-label bar under the controls: Favourite (the icon filled when starred), Tags (the same dialog as
  in the explorer), Share, Rename (the explorer's dialog, same checks), Delete (asks first, then to the trash, no "Undo" banner; the viewer then shows
  the next item, or closes when none is left). Renaming a file to a name that is no longer an image or a video takes it out of the viewer. When the
  viewer closes after a delete or a rename, the explorer reloads its list.
- **Frame** (video only, in the same bar): saves the picture on screen at that moment as a JPEG next to the video, at the video's full size and turned as it is shown, named "clip-frame-1m05s.jpg" (the position in the video; "(1)" if taken), with the video's date so it sits beside it in the Gallery. It does not pause the video; a snackbar gives the name, or says it could not. Written under a hidden ".part" name and renamed when complete. Checked on an API 36 emulator (debug build): a test video that shows its own timecode, the saved picture showed 8.833 s and was called "0m08s", 1280 x 720; the bar in light and dark. Not checked: a video turned by its orientation flag, a very long video (hours), a card volume, a real phone.
- Not doing: cut and copy from the viewer, a slideshow, a speed control, choosing the skip length (10 s).

## F5 — Swappable UI styles
Status: `done` for three themes (Ma, Ink, Sober)

- Three themes (**Ink** is described at the end of this list), chosen in the Settings page ("Appearance" section), applied at once and kept across launches (DataStore): **Ma** (default), the
  minimalist one, and **Sober**, the earlier plainer one. Light or dark follows the phone. A theme sets the colours (light and dark),
  the type scale, the corner radii and a few layout choices; the typeface is a separate choice: **Zen Kaku Gothic New** (default;
  a Latin subset of the open-licence font, about 57 KB, accented letters for French included) or the phone's own font.
- Ma: paper and ink (`#F7F4EE` / `#1C1B19`), one indigo accent (selection, tags, the one primary action), a dark "sumi" variant
  (`#161513` / `#ECE7DD`), corners of 2 dp, a hairline under each row, file types as small spaced capitals instead of filled tiles
  (a thin line drawing for folders; images and videos keep their thumbnail), a thin accent bar on the left of a selected row,
  rows 64 dp (Sober: 56 dp), names aligned on a column 72 dp from the left edge. Contrast: text on the background 15.7:1 (14.8
  in dark), secondary grey 5.1:1 (6.8 in dark), accent 8.4:1 (8.0 in dark), error 6.3:1 (7.9 in dark); the hairline (1.3:1) is
  decoration and never the only sign of a state.
- A row is at least as tall as its theme says and grows with the text: at a 200 % font the details line is no longer cut.
- Checked on an API 36 emulator (release build): Ma light and dark (list, selection bar with the accent bar and check, drawer),
  the choices (first as a dialog, now in the Settings page), an instant switch to Sober and back, the choice kept after a force stop, Ma at a 200 % font scale.
  Checked afterwards in Ma light: the grid (a thin folder drawing like the list), the trash and the rules screens, the image and PDF
  viewers (black ground for images and videos, a white page on the paper tint for a PDF, whatever the theme), the tablet two panes.
  Tags show in the accent colour in the details line, and a favourite shows a small accent star at the end of its row. In the grid, the tags are a line in the accent colour under
  the name (cut with "..." when long) and a favourite has the star in the top right corner of its thumbnail, on a small disc of the
  background colour so it reads over any photo.
  Rows of the explorer and of the trash share one look (`styledRow`).
  Not checked: the video player, the rules list with rules and the dialogs in Sober dark, a font scale between 1 and 2, the system font
  in Ma, the grid in dark.
- Icons and differentiation (done, same day): a family of 20 thin-line icons drawn in the app (no icon library). In the Ma theme every kind
  of file is an icon in its own soft colour (ochre folders, moss images, plum videos, terracotta audio, indigo documents, teal packages, stone for the
  rest; a GIF shares the image icon), folder names are in a heavier weight, and an image or video keeps its thumbnail with the icon
  under it while it loads or if it cannot be made. The drawer, the shortcut chips, the tablet pane (with a small folder icon on
  each tree row), the overflow menu entries (Rules, Settings, Trash), the Settings page (a heading icon per section, an icon per
  action and per excluded folder) and the empty states (a large outline icon: folder, search, star, the type) carry icons. The
  selection bar shows each action as an icon over its label (Cut, Copy, Rename, Share, Favourite, Tags, Delete), the favourite icon
  filled in the accent colour when everything selected is starred, Delete in the error colour. The Sober theme keeps its tiles
  (its type icons, where used, are one neutral grey). Contrast, guarded by a test: text 4.5:1 or more, icons 3:1 or more (4.2 to 9.2
  in practice), in light and dark, also on a selected row.
- Checked on an API 36 emulator (release): the list in light and dark, the drawer, the selection bar (seven actions fit a 411 dp
  phone, with a 200 % font it scrolls and Favourite and Tags are past the edge, as before), the Settings page. Not checked:
  the tablet pane and the grid with the icons, the empty states.
- The trash's selection bar uses the same icon-over-label actions: Restore (a turning-back arrow) on the left, Delete permanently
  (the bin, in the error colour) on the right. Checked on an API 36 emulator (release): light, dark, a 200 % font (both fit), and a restore.
  The grid's tags and star checked there too, in light and dark, and at a 200 % font (the tags line is cut).
- **Ink** (added 2026-10-26): the launcher icon's colours and nothing else. Midnight ink `#1B2433` on warm paper `#F2F0EB`; dark is paper on a deep midnight ground `#121824`. Ink is the text, the icons and the one accent, so every kind of file has the same icon colour (selection is told by the tint and the bar on the left, not by a hue); square corners, medium weights, same rows as Ma (64 dp, hairlines, spaced capitals). Contrast guarded by `InkContrastTest` (text 4.5:1, icons 3:1). Checked on an API 36 emulator (debug build): the explorer list, the drawer and the Settings choice in light, the list with a selected row and the selection bar in dark. Not checked: the viewers, the editors, the Gallery, the grid, the tablet and a 200 % font in this theme.
- Known gaps: the "#" is gone from the selection bar (a tag icon replaces it).

## F6 — Organisation (phase 2): search, favourites, tags, sort rules
Status: `done` (search, favourites, tags, sort rules, export and import, excluded folders; see each part below)
### F6a — Search
Status: `done` (checks and gaps: `docs/CHECKS.md`)
- A magnifier in the top bar replaces the title with a field. It looks in the current folder and all its sub-folders; in
  a type view (Images, Videos, Audio, PDF, HTML, APK) it filters that view on every volume.
- A name matches when it contains every typed word, in any order, ignoring case and accents ("ete" finds "Été 2024.jpg").
  Folders whose name matches are listed too. Empty text shows the folder or view as before.
- Results are a flat list (or grid) with each item's folder, appearing while the walk goes on, with a progress bar. The
  scan starts 250 ms after the last keystroke and a new keystroke cancels the previous scan. The hidden toggle applies, the
  internal trash is never searched, the active sort applies.
- Selection, rename, share, cut, copy and delete work on results; "Paste here" does not (a result list is not a folder).
  Back leaves selection, then closes the search (back to the folder or view it started from).
- Not doing: searching file contents, wildcards or regular expressions, history or saved searches, a background index,
  searching other volumes from a folder.
### F6b — Favourites, tags, sort rules
Status: `done` (favourites, tags and sort rules)
- Favourites (`done`): files and folders. A star button in the selection bar (filled when everything selected is starred)
  stars the selection, or removes the stars when all of it is starred. A "Favourites" chip with the type shortcuts (a row in
  the tablet's left pane) lists them, from every volume; search, the active sort and the list/grid
  toggle apply, hidden starred files are always listed. A favourite follows a rename or a move made by the app (a folder
  takes the stars below it along); a copy does not. A missing target (deleted outside the app, card removed) is greyed with
  "Not found", kept, and a tap offers "Remove". "Paste here" is unavailable there, like in any result list. Stars live in
  the app's database and survive restarts. Checked on an API 36 emulator (release build): starring a folder and a file,
  the view, persistence after a force stop, a file moved outside the app shown as not found then removed, a folder renamed
  in the app keeping its star. Checked later: the tablet row and the view in dark mode on two panes, the star following a
  move made by a sort rule, and the upgrade of a real version 1 install (the stars survived). Not checked: a card volume, a
  cut across volumes through the UI (the callback is unit-tested), a process kill between a move and the update of its star
  (the star would then show as not found), no star mark on the rows themselves.
- Tags (`done`): a "#" button in the selection bar opens a dialog listing every tag in use, checked when all selected items
  carry it, dashed when only some do; a tap adds or removes it on the whole selection; a field creates a new tag. A tag is a
  single word (spaces become "-", a leading "#" is dropped, at most 40 characters); "Été" and "ete" are the same tag and keep
  the first spelling. Closing the dialog leaves selection mode. Tags appear after the details in list rows ("#voyage"). In the
  search field a word starting with "#" is a tag: `#voyage` lists the items under the current folder (or in a type view, of
  that type, on every volume) carrying it, from the database and not by walking folders, so it is instant; several tags must
  all be present; plain words still match the name. A tag follows a rename or move made by the app (a folder takes the tags
  below it along); a tag on a missing file is kept and not listed. In the Favourites view the same query narrows the stars.
  Checked on an API 36 emulator (release build): tagging two files, tags in the rows, `#voyage` search from the root, tags
  kept after a force stop, the selection bar on a 411 dp phone. Checked later: tags added to a favourite after upgrading a real
  version 1 install, tags following a rule move, a tag search in dark mode on the tablet two panes. With a 1.5 font scale the
  selection bar scrolls (the star and "#" are past "Share", with no visible hint). Not checked: a rename of a tagged file through
  the UI (unit-tested), the dash state, a card volume, a process kill between a move and the update of its tags.
- Sort rules (`done`): a "+" in the search bar (shown while a search is active) saves it as a rule: a name (the query by
  default) and a destination folder typed relative to the volume being browsed ("Documents/Invoices"; empty, ".." and "." steps
  are refused). The rule keeps the query (words and `#tags`), the type of a type view, the folder searched (none in a type
  view: every volume) and the destination. "Rules" in the Tools fold of the overflow menu lists them (name, query, destination); a tap runs the
  search again and shows a preview (how many items, the first five names, the destination, "The folder will be created" when
  it is missing); "Move" hands the items to the explorer's paste as a cut, so name clashes are asked, it runs in the background
  and can be cancelled; the explorer is shown again with its progress banner. Items already inside the destination stay, an
  item nested in another match goes with its parent, hidden files are never moved. The Move button is off while another paste
  runs. Deleting a rule asks first and leaves the files. A rule does not follow a renamed or moved folder (it then finds
  nothing). Checked on an API 36 emulator (release build): saving a rule, the Rules list, the preview, the move (folder created,
  files moved, listing refreshed) and a second run finding nothing. Checked later: a rule on a tag, with a name clash in the
  destination (the usual question, "Keep both" gave "holiday (1).txt", the old file untouched). Not checked: a rule with a
  type, a rule on a card volume, cancelling a rule run, tablet, dark mode, the upgrade of a real version 2 install, many
  matches (thousands).
### F6c — Export and import of the organisation data
Status: `done` (the favourites, tags and sort rules live only in the app database, which Android does not back up: losing or
resetting the phone, or uninstalling, would lose them while the files stay)
- "Export my data" (Settings page, "Data" section) writes one JSON file (`zettai-data-<day>.json`: format version, date, favourites, tags,
  rules, excluded folders and Gallery collections, as stored) and opens the system share sheet, so it can be sent off the phone. "Import data" opens the system file
  picker and merges: it adds what is missing and deletes nothing; importing twice adds nothing the second time; an identical rule
  is not duplicated. The message lists what was added (favourites, tags, rules, excluded folders, collections).
- A file that is not a backup, is damaged, is bigger than 8 MB, holds a blank path or a rule with an unknown type, or comes from a
  newer version of the app is refused with a message and changes nothing (the whole file is checked before anything is written, and
  the write is one transaction). Paths stay absolute: the internal storage path is the same on every phone, an SD card's is not, so
  those entries import but show as missing.
- Checked on an API 36 emulator: the export reaches the share sheet from the release build (R8) and its content was read from the
  debug build; the import through the system picker of a valid file (1 favourite, 1 tag, 1 rule added), the same file again (nothing
  added), an invalid file and a file from a newer version (both refused). Not checked: a restore after a real reinstall, a file
  sent through a real share target and imported on another phone, an SD card path, very large data.
### F6d — Settings page and excluded folders
Status: `done` (checks and gaps: `docs/CHECKS.md`)
- The explorer's overflow menu gained "Settings" (its layout since the reorganisation of 2026-10-31 is described in F1). "Appearance", "Export my data"
  and "Import data" moved into the page, which has three sections: Appearance (theme and typeface radios, applied at once), Excluded
  folders, Data (export and import, unchanged).
- Excluded folders are skipped by every scan: the Images, Videos, Audio, PDF, HTML and APK shortcuts, the search by name and by tag, and the run of
  a sort rule (so a rule never moves what lies in one). Never by browsing: an excluded folder can always be opened. An exclusion only
  prunes what lies strictly below the folder a scan starts from, so a search started inside an excluded folder (or from it) is not
  cut short. A folder that is itself a result of a name search is left out too when excluded.
- To choose a folder without typing, "Choose a folder..." opens a small picker: the mounted storages first, then the sub-folders of the
  folder shown (hidden ones left out, sorted by name), "Parent folder" to go up (back to the storages from a storage root); the
  action under the list excludes the folder being shown, or stops excluding it when it already is, and folders already excluded are
  marked "excluded". Nothing can be excluded from the list of storages. The picker stays open so several folders can be chosen.
- To exclude a folder by typing, enter its path in the field of the section: relative to the internal storage ("DCIM/Cache"), or absolute for a
  card ("/storage/1234-ABCD/Photos"). It must be an existing folder in a mounted storage, not a whole storage and without "." or ".."
  steps; otherwise a message under the field says why and nothing changes ("Folder not found.", "This folder is not in any mounted
  storage.", "A whole storage cannot be excluded.", "Invalid path"). Each exclusion is listed with its full path and a cross to stop
  excluding it. The listings that are showing refresh at once when the list changes.
- An exclusion follows a rename or a move of its folder made by the app, like favourites and tags, and stays when its folder is
  missing. The list is stored in the database and is part of the export and the import (an older file has none).
- Not doing: an "exclude" action in the explorer's selection bar, honouring `.nomedia` files.
## F9 — Gallery
Status: `done` (G1 to G6; to check on a real phone)
A Gallery view of every photo, GIF and video on the device, read from the system media index (MediaStore), newest first, with three ways to
see it chosen by a selector at the top: **Timeline** | **Folders** | **Collections**. Opened from a "Gallery" entry at the head of the drawer,
of the tablet's left pane and of the shortcut chips.
- **G1 — Timeline** (`done`; checks and gaps: `docs/CHECKS.md`): a thumbnail grid grouped under date headers (one per day, newest first, in the phone's locale), photos
  and videos mixed, a filter All | Photos | Videos. Date = the date taken, else the date modified. Mounted volumes are all read. The excluded
  folders (F6d) are left out, hidden files and folders (any dot-prefixed step) never, and the internal trash never
  shows. A file that no longer exists is not listed. A tap opens the media viewer (F4b) on the Gallery's items, in the Gallery's order.
- **G2 — Favourites and tags** (`done`; checks and gaps: `docs/CHECKS.md`): a long press starts a selection, a tap then toggles, "All" selects what is shown, Back or the cross leaves it. The bottom bar offers Share (files only), Favourite (filled when everything selected is starred), Tags (the explorer's dialog) and Delete (asks first, then to the trash, no "Undo" banner). Cut, Copy and Rename are not offered here (no folder to paste into; rename stays in the viewer). Thumbnails show the star of a favourite. Under the date filter, a "Favourites" chip shows only the starred items and one `#tag` chip per tag in use shows only that tag (a second tap clears it); both follow the database live. After a delete or an undo the media index is asked to rescan the touched paths and the list is read again.
- **G3 — Folders** (`done`; checks and gaps: `docs/CHECKS.md`): a Timeline | Folders selector at the top of the Gallery. The Folders view lists the folders that directly hold media as albums, newest media first: the newest picture as cover, the folder name, then "parent folder · n items". The kind filter, "Favourites" and tag chips apply to it (counts follow them). A tap opens the folder as a timeline by date (its own media only, not its sub-folders, which are albums of their own); Back or the arrow closes it, the selection acts as in the Timeline. A folder that no longer holds anything that passes the filters closes by itself.
- **G4 — Collections** (`done`; checks and gaps: `docs/CHECKS.md`): a named group of folders, shown as one timeline by date. A collection copies and moves nothing: it lists the media lying in its folders or below them, with the exclusions, the hidden-file rule and the filters of the Gallery applied. Made two ways: in the Folders view, a long press then a tap select folders and "Collection" in the bottom bar asks for an existing collection or a new name; in the Collections view, "New collection" asks for a name, makes an empty collection and opens it. The pencil at the top of an open collection opens "Manage the collection": rename (an empty name or another collection's name, ignoring case and accents, is refused), a cross to take a folder out, "Add a folder…" (the folder picker of the settings page, any folder, whether it holds media yet or not; its button adds or removes the folder being shown), and "Delete the collection" (asks first and says the files are not touched). Stored in the app database (version 5, two tables; the migration from 4 is automatic and tested on a hand-built version 4 file), follows a folder renamed or moved by the app (a sub-folder with it), and is part of the export and the import (F6c; a collection already there with the same name gets the folders added). The cards show the folder and item counts and the newest picture of what passes the filters.
- **G5 — Tablet and date scroller** (`done`; checks and gaps: `docs/CHECKS.md`): **two panes** from a window of 720 dp (like the explorer): in the Folders and Collections views the list is on the left (300 dp, compact rows: a small cover, the name, the parent folder or the counts), and the timeline of the one chosen on the right, in the chosen layout. Choosing in the list does not leave the screen, so Back leaves the Gallery, the title stays "Gallery" and the Timeline | Folders | Collections selector stays visible. A long press on a folder row selects it (to add to a collection) as in the phone cards; "New collection" sits at the top of the collections list. The Timeline view stays one pane over the whole width. **Date scroller**: on every timeline with at least 30 items (days included) a handle appears at the right edge while the list moves and stays 2.5 seconds; dragging it jumps through the timeline and a bubble names the month under the finger ("June 2026", in the phone's language). Only the handle takes touches, so the pictures stay tappable.
- **G6 — Layouts** (`done`, checked on an API 36 emulator, debug build: 14 generated pictures of different shapes over two days; the menu, the four layouts, small and medium sizes, the choice kept after a restart, light and dark. Not checked: the Large size on screen, rotation, the tablet, a real phone, thousands of pictures, a wide panorama in a real photo): the Gallery's top bar has a layout button on every timeline (all media, a folder, a collection) with a menu of the **layout** (check mark on the current one) and the **picture size**. Layouts: **Grid** (square cells, the default), **Mosaic** (rows of equal height, each picture at its own shape, every row as wide as the screen, the last one too unless that would make it more than 2.4 times the target height, then it stops there and leaves room on its right; a row is closed before adding a picture that would make it lower than 0.9 times the target or its narrowest picture narrower than that, as in Aves), **Masonry** (columns of equal width, each picture at its own height), **Column** (one picture at a time, full width; a very tall portrait is cut a little). Sizes: Small, Medium (default), Large: they set the width of the cells of the grid and the masonry and the height rows of the mosaic aim at (the column ignores it). Both choices are kept across launches (the settings storage), whichever timeline is open. A picture's shape comes from the media index (its size and the turn it is displayed with); a missing size is a square, and a shape beyond 3:1 or 1:2.5 is held to those limits so one picture cannot spoil a row. Not doing (yet): pinch to change the size (the menu does it; a gesture is hard to test), a zoom from days to months and years, a compact mode without day headers.
- Not doing: albums by anything but folder, a map or places, faces, editing, a slideshow, searching file contents.
- Risks: the media index can lag behind the disk (a fresh copy, a card just inserted) and `MANAGE_EXTERNAL_STORAGE` may not be enough to
  read all of it without the media permissions: to check on a device in G1.

## F10 — HTML pages
Status: `done` (checks: DECISIONS entry of 2026-10-26)
A tap on a `.html` or `.htm` file in the explorer (or in a result list, a search, the Favourites) opens it in the app, like an image or a PDF: a plain page, or an artifact exported from Claude. "Open with" stays available through the system for other apps.
- The file is shown in a `WebView` served from a virtual address (`https://appassets.androidplatform.net/page/...`, not `file://`): the page's own `localStorage` and scripts work, and the files it refers to by a relative address (styles, scripts, pictures, fonts, other pages) are served from **its folder and the folders below it, never from outside** (a `..`, a path of separators or a link out of the folder gets a 404). A page that is a fragment without doctype (what Claude exports) keeps its dark background and full height; a text file that is valid UTF-8 is served as UTF-8 (accents), another encoding is left to the page's own declaration.
- **Network**: blocked by default. The globe icon in the bar and the "Allow the network for HTML pages" switch in Settings (section "HTML pages") are the same choice, kept across launches; changing it reloads the page. Blocked, any request to another host is refused at once (and the WebView's own block backs that up, for a WebSocket for instance); allowed, the page loads its libraries (React, fonts...) from the web. Only the page uses the network, never the app. Mixed content (http in an https page) is never allowed.
- Dark or light follows the phone: the page's `prefers-color-scheme` answers the phone's mode; behind a page that sets no background, the app's own background shows. Links to other pages of the folder open inside; other links (http, https, mailto) open in the browser; Back goes back through the pages followed before closing the screen. If the page's renderer process dies, the page is rebuilt, not the app. A thin bar shows until the first paint.
- Not doing: a library of artifacts, search inside pages, receiving a file shared from another app, a "view source", downloads from the page, camera or microphone for pages, printing.

## F7 — Private vault (phase 3)
Status: `planned` (set aside by the developer on 2026-10-26; nothing is built. Two models were discussed, see DECISIONS.md)
## F8 — Editing (phase 4)
Status: `in progress` (image editor E1 to E4 and video editor V1, video to GIF V2, speed V3, crop V4 and the exports list V5 done)
Edits start from the media viewer (F4b): an "Edit" action in its action bar opens the editor for the picture on screen (not for GIFs, which
are animated; videos get their own editor later). Nothing is ever lost: the result is saved as a **copy** next to the original, named after
what it changed ("photo-crop.jpg", see "Names of copies" below); "Replace the original" is offered too, and it sends the old file to the trash with an "Undo".
- **Names of copies** (`done`): a copy says what it changed, so copies can be told apart and two different exports do not end up as "(1)" and "(2)": the original name, a dash, then up to four tags in a fixed order, then the extension; when that name is taken, " (1)" is added. Videos: cut (part kept), crop, speed ("2x", "0.5x"), muted, height ("540p"); GIFs: cut, rate and size ("10fps-480"); pictures: crop, rotate, flip, size ("50pct" or "1280px"), light, the filter ("sepia"), hide, nogps. Examples: "clip-cut-2x-muted.mp4", "clip-crop-540p.mp4", "clip-10fps-480.gif", "photo-crop-rotate.jpg". A replacement keeps the original's name. Checked on an API 36 emulator: "clip-2x-muted.mp4" and "photo-rotate.jpg".
- **E1 — Image editor, base** (undo and redo of every step, and a hold-to-compare with the original, come with it): crop (free, 1:1, 4:3, 3:2, 16:9, with the picture's own shape), rotate by quarter turns, flip both ways, resize
  (by percentage or by the long side in pixels, keeping the shape), then save. The format is kept (JPEG, PNG, WebP); a copy keeps the date of the
  original so it sits next to it in the Gallery. Heavy work runs off the main thread, on a downsized preview while editing and on the full
  picture when saving.
  Status E1: `done` (checked on an API 36 emulator, debug build: opening from the viewer, a corner dragged (a 640 x 480 picture cropped to 494 x 353),
  rotation then 1:1, resize by percentage (EXIF-turned picture, 600 x 800 shown, 50 % gives 300 x 400), a copy keeping camera, date and place
  with the orientation reset to 1, "Replace the original" (file replaced, old one in the trash, "Undo" brings it back and the viewer shows it
  again), the discard dialog, the editor in dark mode, a new empty editor each time it is opened. The frame sits inside a margin so its
  handles are out of the system's Back-gesture zone. Not checked: the hold-to-compare, a very large picture, a card volume, tablet, a real pinch-free drag on a phone.)
- **E2 — Light and colour, filters** (`done`; checks and gaps: `docs/CHECKS.md`): two more tools in the tab bar. **Light**: Brightness, Contrast, Saturation; the picture follows the finger at once, one undo step per slider release, "Reset" puts the three back in one step. **Filters**: None, Black and white, Sepia, Vivid, Warm, Cool, Faded, applied before the sliders; the picture behind shows the choice at once. The same colour matrix draws the preview and the saved picture (applied last, after the crop and resize); holding "compare" shows the original uncoloured.
- **E3 — Hide a zone** (`done`, checked on an API 36 emulator, debug build: the Hide tab, a pixelated zone and a blurred zone drawn by a drag, both in the saved copy, light and dark. Not checked: a zone then a rotation through the UI (unit-tested), a real face or text, a very large picture, tablet): a "Hide" tab with two chips, Pixelate and Blur; a drag on the picture draws a rectangle and, when the finger lifts, that zone is hidden in the chosen style as one undo step (a drag under 2 % of the picture is ignored). The strength follows the zone (a sixth of its shorter side, at least 4 px), so a face stays unrecognisable and a line of text unreadable. Zones turn and flip with the picture; they are applied at full resolution when saving, before the crop. A zone cannot be moved or removed alone: undo takes the last one off.
- **E4 — Location and details** (`done`; checks and gaps: `docs/CHECKS.md`):
  - **Remove the location**: a switch row above the save buttons, shown only when the picture is a JPEG (or is saved as one) and carries a place. When on, the copy or the replacement keeps the camera and the dates but no GPS tags; with nothing else changed it still lets you save, so it doubles as "a copy without location". PNG and WebP copies never carry metadata.
  - **Details** (viewer, an "i" button at the right of the top bar, images and videos): a dialog listing only what the file has: size, dimensions (as displayed), duration (video), taken (from the metadata), modified, camera, settings (shutter, aperture, focal length, ISO), place as "48.8567° N, 2.3522° E", folder. The place is text only: no map, no network.
- **V1 — Video editor** (`done`; checks and gaps: `docs/CHECKS.md`): the viewer's "Edit" action now also opens a video editor. The video playing in the viewer is stopped first (it would play on behind the editor and hold the decoder). One screen: the video on its first frame with a play button, a **preview of the part kept** (a play button, a progress bar and "elapsed / length" above the range; a tap on the picture does the same; playing starts at the start of the part kept, stops exactly at its end and leaves its last picture on screen so the cut can be judged, and a new press starts again from the start; moving a handle pauses it; checked with a test video that shows its own timecode: the last picture shown was the one the end handle showed, and a second press started again at the start), a two-handle range for the **part kept** (the picture follows the handle being moved, at least half a second kept), "Remove the sound", the size (Original, 75, 50, 25 %, the result shown in pixels, always an even width and height, never enlarged), then "Export a copy" or "Replace the original". Output is always MP4 (H.264, AAC): a copy is named after what it changed ("clip-cut-2x.mp4", see "Names of copies" in F8) and takes the original's date; a replacement sends the original to the trash and takes the name `name.mp4`. The export runs in a WorkManager foreground service with a progress notification and a Cancel action, so it goes on when the editor is closed; starting an export takes the user to the list of exports (see V5), where the new line is already waiting or running; Back returns to the viewer, and the notification says when it is done or if it failed. There is no "Undo" snackbar after a replacement (the editor is gone): the old video is in the Trash screen. The explorer and the Gallery list the new file the next time they refresh. Not doing (yet): speed, rotating or cropping a video, choosing the quality, merging.
- **V2 — Video to GIF** (`done`; checks and gaps: `docs/CHECKS.md`): in the video editor a "GIF" chip turns the options into a rate (8, 10 or 15 images a second), a size (longer side 320, 480 or 640 px, never enlarged) and the part kept (the same trim handles); "Result" shows the size and the number of pictures. A GIF holds at most 300 pictures (30 s at 10 a second): a longer part shows how long it may be and the button stays off. A GIF is always a new file next to the video (named like "clip-10fps-480.gif") with its date; it never replaces the video. Same background service, notification and Cancel as the video export. Pictures are written whole, each with its own 256-colour palette (median cut, no dithering): sharp for graphics and screen recordings, banded on smooth gradients, and bigger than a tuned GIF. Not doing (yet): dithering, difference coding between pictures, a frame-rate or palette choice beyond the three, animated WebP.
- **V3 — Speed** (`done`; checks and gaps: `docs/CHECKS.md`): a "Speed" row in the video editor. The picture and the sound play faster or slower together (the sound's pitch is kept); with "Remove the sound" only the picture changes. The preview plays at the chosen speed and still stops exactly at the end of the part kept. "Result" gives the size and the length after the speed. A speed alone is enough to export. Not in the GIF mode (a GIF keeps the speed as filmed).
- **V4 — Crop a video** (`done`, checks and gaps: `docs/CHECKS.md`): a "Crop" chip next to Video and GIF opens the same frame as the image editor over the video's first picture (drag a corner, a side or the inside; Free, Original, 1:1, 4:3, 3:2, 16:9 and 9:16, "Reset" gives the whole picture back). The result line shows the cropped size (each side even, never enlarged) and the length. The frame stays drawn, dimmed outside, when another chip is open; the crop applies to the exported video (with the trim, the sound, the speed and the size) but not to a GIF, which is always the whole picture. A crop alone is enough to export. The picture is shown inside a 24 dp margin so the frame's handles stay out of the system's Back gesture zone; while the frame is being placed a tap on the picture no longer plays.
- **V5 — Exports list** (`done`, checks and gaps: `docs/CHECKS.md`): "Exports" in the Tools fold of the explorer's overflow menu lists every video export and GIF, newest first: a line for each, with its kind (Video or GIF), its state (Waiting, a percentage with a gauge, Saved next to the original or Replaced the original with how long ago, Failed, Cancelled) and, for the finished, its file. A tap on a finished one opens its file in the viewer (alone, not swiping through a folder); the folder icon on its line opens the explorer in its folder; the cross on a waiting or running one stops it; "Clear finished" empties the finished, failed and cancelled lines (the files stay). The list is kept across launches (up to 50 finished). While an export runs its file does not exist yet (it is written under a hidden ".part" name), so it is in no folder or Gallery list; when it ends, the explorer's folder and the Gallery are read again by themselves. Only one is made at a time, the others wait their turn. The notification of a running export shows its title, the file name, a gauge and "37 %", a Cancel button, and opens the list when tapped. Each export has its own notification when it ends: a tap opens the file in the viewer and "Show the folder" opens its folder (a failure opens the list). Deleting or replacing the original later does not change a line.
- Ideas kept for later (recommended by Claude, 2026-10-25; none is decided, each would be asked before it is built):
  - *Batch, from the explorer or the Gallery selection (fits a file manager best)*: "Optimise for sharing" on many pictures at once (resize,
    strip the location, recompress), convert the format (HEIC to JPEG, PNG to WebP), compress to a target size ("under 1 MB"), rename by date.
  - *Quick wins*: "Share without location" in the viewer (the copy sent has no GPS and the original is untouched), set as wallpaper or contact
    photo, copy or move to a folder from the viewer, a still frame captured from a video, extract the sound of a video.
  - *Image editor*: straighten by a few degrees with a grid, one-tap auto-enhance, draw and write on the picture (arrows, text, emoji), a text or
    picture watermark, crop presets (story 9:16, avatar, the phone's own screen for a wallpaper), stitch several pictures side by side or end to end
    (a long screenshot from several).
  - *Specific to this app*: "Trim the system bars" of a screenshot (finds the plain bands at the top and bottom and crops them, a pure algorithm that
    can be tested); document mode (four corners of a paper page, a perspective correction and a black-and-white threshold, saved as an image or as a
    PDF with the platform's `PdfDocument`); finding near-duplicate pictures by a small visual fingerprint (extends the duplicate finder idea).
  - *Video*: animated WebP besides GIF, reverse and loop, merge clips, a thumbnail strip to trim by eye, compress to a target size, fix a wrong
    orientation flag.
  - *With the vault (phase 3)*: "Move to the vault" from the viewer, and an editor that never leaves a clear copy of a vault picture.

## F12 — Home page and folder tabs
Status: `in progress` (decided 2026-10-31, see DECISIONS; slice 1, the home, is `done`; slice 2, the folder tabs, is `planned`)
- **Home page** (`done`, checks: `docs/CHECKS.md`): the app opens on it. A grid of tiles in three titled sections: **Libraries** (Gallery, Music, Favourites), **File types** (Images, Videos, Audio, PDF, HTML, APK) and **Storage** (every mounted volume first, always shown, then Downloads and Trash). A tile is a coloured badge with the entry's icon, the **count in large figures** at the top right, the name and a line of detail: the **weight** of what it holds (the sum of the sizes, for the types, Gallery, Music, Downloads and Trash) or, for a volume, a thin **gauge** of its use and the room left ("10 GB free"); Favourites has no weight. The tile is a thin frame on the page's own ground, with no fill and no large background picture; a tap opens the tile (Gallery and Music as screens, Trash as its screen, Favourites and the types as views of the explorer, Downloads and a volume as folders). Each entry has its own colour, the soft colour of its kind in the lists (Gallery and Images the pictures' green, Music and Audio the sounds' terracotta, Favourites the folders' ochre, Videos plum, PDF and HTML indigo, APK teal, Downloads the theme's accent, Trash the error colour, volumes stone), on the badge and the frame only; in a single-colour theme (Ink) the tiles differ by their icons. Three ordinary tiles across on a phone, fewer as the font grows (two at 200 %), more on a wider window; the **Storage tiles are one and a half times as wide** (two across on a phone), so a volume's name and gauge have room. A section with nothing left to show is not drawn.
- **Counts** come from the system media index in one pass (a path list of `MediaStore.Files`, the same classification and rules as the explorer's type views: nothing hidden or in the trash, nothing in an excluded folder), made again each time the home opens, on Refresh and when the app comes back to the front; the tiles show them as soon as they are known. Gallery and Music use the lists of their own screens (same rules, so the numbers match), Favourites the database, Trash the trash folders, Downloads every file under the internal storage's Download folder; the weights come from the same index (the sizes it holds), the space of a volume from the file system. A source that fails leaves its tiles without that figure. The index can lag a little behind the disk: a count can be off by a few units from the list a tap opens (that list walks the folders).
- **Navigation**: Back leaves selection or a search, then climbs from a folder to the root of its volume, then to the home; from the home the app is left. A type view or the Favourites opened from the home goes back to the home; opened from the drawer while in a folder, it goes back to that folder. "Home" is the first entry of the drawer and of the tablet pane; a thin rule separates it from the blocks that follow, and the blocks (Libraries, File types, Storage entries: Downloads and Trash) from each other (a block with nothing left to show leaves no rule), and in the drawer the volumes come after one more rule. **Music** has a headphones icon, **Audio** (the file type) keeps the musical note, so the two are told apart on the tiles, in the drawer and in the settings. On the home the top bar has the title and the overflow menu, which holds Refresh, the Tools fold, Trash and Settings (no search, no sort, no grid or hidden-files switches, no duplicates: there is no folder); on a tablet the left pane stays and the grid fills the right side.
- **Settings, "Home" section**: the entries by section, each with a drag handle (drag it up or down inside its section; a row never leaves its section) and a switch that shows or hides it; "Restore the default order" puts everything back. A screen reader gets "Move up" and "Move down" on each row. The choice (order and hidden entries, two strings in the settings file) applies to the home, the drawer and the tablet pane and is kept across launches; an entry a later version adds appears at the end of its section. The mounted volumes are not listed: they follow what is plugged in.
- Not in slice 1: the folder tabs (slice 2), free space on the volume tiles, a "Resume" row.

## F11 — Audio player
Status: `done` for steps 1 to 3 (scope decided 2026-10-26, see DECISIONS)
- Decided: plays in the background with a media notification (Media3 `MediaSessionService`); order = player first, tag editing second.
- **Step 1 — play from the explorer** (`done`; checks: `docs/CHECKS.md`): a tap on an audio file plays it; the queue is the audio files of the folder or view it came from (the list as it is when tapped, in list order), starting at that file. The player screen ("Player") shows the cover embedded in the file (an audio icon on a quiet square when there is none), the title (the tag's, else the file name without extension), artist and album when the tags have them, a seek bar with the position and the duration, then shuffle, previous, play or pause, next and repeat (off, all, this track); "n / m" and a close cross sit in the top bar (the cross stops the music and empties the queue). Layout (2026-10-26): on a phone the picture takes the room left over, full width and square, and the title (left-aligned on the picture's edge), the seek bar and the controls sit at the bottom within the thumb's reach, with play or pause as a large filled disc; in landscape the picture is on the left and the rest on the right; in a short window or at a large font the page scrolls instead. Checked on an API 36 emulator (debug): portrait light, dark and landscape, the Ink theme. Not checked: a cover picture, a tablet, a 200 % font. Leaving the screen keeps the music going and shows a **mini-player** at the foot of the explorer (title, artist, play or pause, close; a tap reopens the player). The music continues with the screen off or the app left, with a media notification (lock-screen and Bluetooth controls through the media session); swiping the app away keeps it playing, closing the player or the notification ends it. A track that cannot be read is skipped; only when it is the last one does the screen say "This file cannot be played". Audio focus is honoured (a call pauses it) and unplugged headphones pause it. Not in step 1: speed, sleep timer, a mini-player in the Gallery or other screens, remembering the queue after the app is killed, the Gallery-like Player section.
- **Step 2 — the music library** (`done`, 2026-10-26; checks: `docs/CHECKS.md`): a "Music" entry beside "Gallery" (drawer, tablet pane, shortcut chips) opens a screen read from the system media index (MediaStore), with four lists chosen by chips: **Songs** (by title, ignoring case and accents), **Albums** (the same album name by two artists is two albums; a compilation with an album artist stays one), **Artists** (their songs by album then track) and **Folders** (the songs lying directly in each folder). Every song, album and artist row starts with the picture of its album (the one embedded in the file or the cover file the system finds in its folder; the first song of the album that has one gives it) in a small square, with the audio icon under it while it loads and when there is none; a folder row keeps its folder icon. A song row shows the title, "artist · album" and the duration; an album, artist or folder row shows its counts; a tap on an album, artist or folder opens its songs (Back or the arrow closes it). A tap on a song plays the list it was tapped in, from that song, and opens the player; the top of every list of songs has **Play** (from the first) and **Shuffle** (shuffle mode on, from a random song). The mini-player shows at the foot of the screen while a queue is loaded. Ringtones, notification sounds and alarms are not listed (they are not music); recordings, podcasts and audiobooks are. Hidden files and folders and the internal trash never show, nor a file that no longer exists on disk. A missing tag shows as "Unknown artist" or "Unknown album" (Android itself fills a missing album with the folder name). The library is read again each time the screen opens; loading, empty (with a button to the Settings page), error (with Retry) and content states are all drawn.
- **Player folders** (`done`, a section of the Settings page, "Player folders"): the folders the library reads. With none chosen, it reads everything that is not in an excluded folder (F6d). With some chosen (a folder picker like the exclusions one, or the cross on a listed folder to remove it), it reads only the music lying in them or below them; an excluded folder strictly below a chosen one still applies, but an exclusion above a chosen folder does not empty it (the same rule as every scan). The change shows at once. The folders are stored in the database (version 6, one table; the migration from 5 is automatic and tested on a hand-built version 5 file), follow a folder renamed or moved by the app, and are part of the export and the import (F6c; an older file has none).
- **Step 3 — edit tags** (`done`, 2026-10-31; checks: `docs/CHECKS.md`): the pencil in the player's top bar (the song on screen), or a song picked in the library, opens "Edit tags": title, artist, album, album artist, track number, year and genre, one song at a time (in the library a long press now starts a selection, see "Several songs" below; one song picked and "Edit tags" gives this form). The form shows what the file itself holds (a file with no title tag shows an empty title, while the list shows its file name). Track and year are empty or whole digits from 1 to 9999 (the field says so otherwise); texts are trimmed and cut at 200 characters. Save is off until something changed; it sits at the bottom, above the keyboard; Back with typed changes asks first. Only the fields that changed are written, so a year kept as a full date or a track kept as "3/12" is not rewritten by an unrelated edit, and the cover picture and every other field of the file stay. The old file is never written into: a hidden working copy is written and read back, and only a copy that holds what was asked replaces the original, whose old version goes to the trash (restorable). A failure leaves the song exactly as it was and says why (format not editable, unreadable, not written, check failed, trash refused). Formats written: MP3, M4A/MP4, FLAC, Ogg Vorbis and Opus, WAV, AIFF, WMA, APE, WavPack, DSF (library `jaudiotagger-kt`, behind a swappable interface; see DECISIONS 2026-10-31). An MP3 with no ID3v2 tag gets one (ID3v1 cannot hold an album artist or accents). After a save the library is read again and the queue entry of the song in the player is replaced, playing on from the same position. **Cover picture** (added the same day): at the top of the form, the picture the song holds (a square preview, the audio icon when there is none) with "Add a cover" or "Change the cover" and "Remove the cover". The picture is chosen with the system's image picker (no new permission), reduced to 1000 px on its longest side (never enlarged, same shape, no crop) and encoded as JPEG at quality 90, transparent parts becoming white; it becomes the one front cover of the file and replaces any other picture it held. Choosing or removing only changes the preview: the file is written on Save, with the tags, and a cover alone is enough to save. The save is checked like the tags: the picture must come back byte for byte (or be gone, for a removal). A picture left alone is never rewritten. An image that cannot be read says so and changes nothing. **Several songs** (added the same day, asked by the developer): in the library a long press on a song starts a selection (a tap then picks or drops, "All" picks the list on screen, the cross or Back leaves it); the chips and the Play row stay in place so the list does not jump. The bottom bar offers "Edit tags": one song picked gives the single form, several the batch form. A long press on an album in the Albums list opens the batch form for all its songs at once. The batch form edits the **cover, album, album artist, year and genre** (title, artist and track stay each song's own): a field whose value is the same on every song starts filled, a field that differs starts empty with "Different values" under it. A field left as it started keeps each song's own value; a filled-in or changed field is set on every song; emptying a field that started filled clears it on all of them (a mixed field cannot be cleared for all at once, only set). The cover row shows the picture the songs share ("Different covers" when they differ) and chooses or removes one for all. "Apply to n songs" reads every song first (a progress line), then writes them one at a time with the same safe save as the single form (each song is entirely changed or left as it was; its old file goes to the trash), with a progress line, the song in hand and a Stop button (Back also stops: the song being written is finished first). A song that fails does not stop the others: the report afterwards says how many songs changed, whether it was stopped and how many were not reached, and lists the songs left as they were with the reason (files that could not be read at the start are in that list too). Closing the report refreshes the library and the queue of the player. Not in this step: lyrics, title, artist or track for several songs, a batch edit from the Artists and Folders lists or from the explorer, cropping the picture, an automatic lookup of tags or covers online.
- The title the player shows (screen, mini-player and notification) is the title the library knows, with the artist and the album, from the first moment, also when a song is started from a folder in the explorer; the tags read from the file by the player replace it when it has them. A file with no tag shows its name without the extension.
- Not in step 2: playlists, favourites in the player, a search in the library, a mini-player in screens other than the explorer and the library. Still to ask later (one at a time): speed and sleep timer, whether favourites show in the player.

## Idea backlog (not committed)
Duplicate finder, storage clean-up (large files, old APKs, screenshots), zip archives, recents, rule-based auto-sort.

## Open questions
See `docs/QUESTIONS.md`.
