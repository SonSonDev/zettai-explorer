# Product specification
Source of truth for scope and behaviour. Status: `planned` · `in progress` · `done` · `dropped`.

## Overview
Zettai Explorer is a file manager + media gallery for Android 14+ (phone and tablet). Home is a folder explorer; media
folders also offer a thumbnail grid. Files open in built-in viewers.

## Out of scope (v1)
Cloud/network storage, image editing, OCR, PDF text search/forms, Play release, Shizuku, foldable postures.

## Screens and navigation
- **Explorer** (home): the internal storage, with a switch to every mounted SD card or USB drive, type shortcuts (Images, Videos, PDF, APK, Downloads),
  breadcrumb, list/grid toggle, sort. Tablet: two panes (tree/folder + content).
- **Viewer**: image (zoom, swipe between siblings), GIF (animated), video (Media3), PDF (page by page).
- **Gallery** (F9): all photos and videos by date, by folder or by collection; opened from the drawer, the tablet pane or the shortcut chips.
- **Settings** ("Settings" in the explorer's overflow menu): the appearance (theme and typeface), the folders excluded from scans, and the export and import of the data (see F5, F6c, F6d). Language, trash retention and a forced light or dark mode are not settings yet.
- **Permission gate**: explains and requests all-files access; clear blocked state if refused.

## F1 — Folder explorer
Status: `in progress` (list view, grid view, thumbnails for images/GIF/video, sort, hidden toggle, back to parent,
tappable path bar, type shortcuts, tablet two panes: done. Checked by hand on an API 36 emulator: permission gate, root
listing, open folder, back, hidden file filtered, image thumbnails (light and dark); grid with image thumbnails,
two-line names, selection in the grid, path bar taps up to a parent and to the root; shortcuts Images, PDF, Videos
(empty state) and Downloads on a small tree, opening an image from the Images view and swiping across folders,
Back leaving the view (light only). Not checked: video and GIF thumbnails, grid in dark and with a large font,
a scan on a real device or with a cold file cache, shortcuts APK and with hidden files shown through the UI). The tablet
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
- Phone navigation drawer (window under 720 dp): a panel slides in from the left with the app's icon and name on one line at
  the top (the icon at the size of a list thumbnail), then the entries Favourites, Images, Videos, PDF, APK, Downloads and one entry per mounted volume (the internal storage
  first; a card or drive by its name). There is no folder tree in it (the tablet's fixed pane keeps its tree). A menu button opens it: it takes the empty slot left of the title at the root, and sits next to the search
  where the back arrow is shown (sub-folders, shortcut views, Favourites); a swipe from inside the screen also opens it (one from
  the very edge is the system's Back gesture). Choosing an entry closes it; Back closes it first. The swipe is off while selecting or searching. Checked on an API 36 emulator (release):
  the button at the root and in a view, the swipe, Back, the header, and the internal storage and SD card entries. Checked at a 200 % font scale too (the name stays on one line, rows stay
  readable). The own 150 ms drawer checked on an API 36 emulator (release): the button, a tap on the scrim, Back, a fast swipe open
  and closed, a slow drag released before half-way (closes) and past it (opens), and the open drawer in dark mode. Not checked: rotation.
- Path bar under the top bar: the steps from the root of the current volume to the current folder; a tap on a step opens that
  folder (the last step is the current folder). Scrolls to the deepest step on a narrow screen.
- List or grid is chosen in the overflow menu ("Grid view"), kept while navigating but not across app launches
  (not stored; the settings storage exists since F5, but keeping it is not decided). The grid fits as many columns as the cell size allows; each cell is a square thumbnail
  (type label for other files) with the name on up to two lines.
- Tablet (window at least 720 dp wide): two panes under the top bar. Left (280 dp): the five shortcuts, then the folder
  tree from the storage root (folders only, by name ignoring case, hidden ones only when shown). A tap on a folder name
  opens it in the content pane; a tap on its chevron only opens or closes it; the folder being browsed is highlighted,
  and the tree opens every step down to it when a folder is opened from anywhere. Right: path bar and the list or grid.
  The selection bar, paste bar and progress banner span the full width. On a phone nothing changes.
- Type shortcuts: at the storage root (on a phone; on a tablet they sit in the left pane), a row of chips: Images (images and GIFs), Videos, PDF, APK, and Downloads
  (opens the "Download" folder). A type chip lists every file of that type found anywhere on every mounted volume,
  by walking the folders (no index, so it is right after any move or delete). Results appear while the walk goes on
  (a progress bar shows it is not finished); the list/grid, sort and hidden toggles apply; each row names its folder.
  Skipped: the internal trash, hidden files and folders (unless shown), symbolic links to folders, unreadable folders.
  Selection, cut, copy, rename, share and delete work on the results; "Paste here" does not (a result list is not a
  folder). The viewers swipe through the results. Back leaves selection, then the view.
- Browse any folder of shared storage; list or grid; sort by name/date/size/type (choosing the active key again flips
  the direction; folders always first); hidden files (dot-prefixed) toggle, off by default.
- Permission gate: explains all-files access and opens the system settings screen; re-checked on resume.
- States: loading, empty folder, error (unreadable), content.
## F2 — Selection and file operations
Status: `in progress` (select, cut, copy, paste, delete with undo, rename, share, background paste with
notification, cancel and resume: done. Background paste checked on an API 36 emulator (debug build): a foreground
service of type data sync with a "Copying n / total · name" notification, the in-app banner with Cancel, a cancel
of 3000 small files (62 done, none partial, source intact, snackbar "Cancelled: 62 of 3000 done"), and a resume
after `kill -9` of the process (new process, 3000 files at the end, no duplicate, no ".part", contents equal).
The release build (R8) was also checked on an emulator: a full copy of 1503 files, a cancel ("Cancelled: 347 of 1503
done", no ".part"), rename, share, open with, image viewer, damaged PDF message, the Images shortcut, no crash.
Not checked: the Cancel button of the notification itself, a cut across volumes, huge files, the permission prompt
(the permission was granted by adb), tablet. A resumed run does not copy twice an item that the killed run had
copied but not recorded (an identical copy counts as done; unit-tested, not reproduced on a device). Known limit:
after a process kill the final message counts only the items handled after the restart. Rename and share checked on an API 36 emulator (debug build):
base name pre-selected, taken name refused with the dialog kept open and both files untouched, valid rename
updates the list and leaves selection mode, Share greyed out when a folder is selected, share sheet opens with
2 files of mixed types. Not checked: a receiving app actually reading the shared files, renaming a folder through
the UI, an SD/USB volume, long names, tablet)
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
- Rename: enabled for exactly one selected item (file or folder). A dialog pre-selects the name without its
  extension. It never overwrites: a taken name shows "A file already has this name" and nothing changes. Refused
  names: empty, containing "/", "." or "..", over 255 bytes. Changing only the letter case is allowed.
- Share: enabled when the selection holds only files (no folder). Opens the system share sheet with one file or
  several (mixed types are offered as any-type); the receiving app gets read access to those files only.
- Delete: plain files go straight to the trash with an "Undo" snackbar; a selection containing a folder asks first.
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
Status: `done` (images, GIFs and videos are one viewer, see F4b. PDF reader: checked on an emulator (release build) with a generated
5-page PDF incl. one landscape page: pages in a vertical list rendered on demand at screen width, "Page n / N" in the top bar, a damaged
file shows an error message and back returns to the folder. Large PDF checked on a real phone (see DECISIONS.md, 2026-10-25): 600 pages open and render, memory stays bounded, scrolling is jerky. Not checked: password-protected PDFs,
rotation, tablet; the pinch with a real finger. GIF animation checked on a real phone (Xperia XZ2 Compact, Android 14+, debug build, 2026-10-25): a generated 12-frame GIF loops, and keeps playing while zoomed by double tap, then returns to the whole image. Known limits: no PDF zoom, no text search or
selection, no links, placeholders use the first page's shape so the list can jump when pages differ in size)
- Image/GIF/video: see F4b. PDF via `PdfRenderer`: paged rendering, no search/forms.
- APK and other types: shown with type icon. A tap hands the file to another app (ACTION_VIEW through the
  FileProvider): the system installer for an APK (the system asks once to allow "install unknown apps" for this
  app), whatever is installed for other types (the system lists the candidates). With no candidate, a message says
  so. Checked on an API 36 emulator: a .txt file opens the "Open with" list; an APK reaches the system installer,
  which read it through our URI (the install itself failed only because the emulator disk was full). In the release
  build the system shows its "Permission required" prompt (unknown apps) with a Settings button. Not checked: a
  completed install, the "no app" message.
### F4b — One media viewer (images, GIFs, videos), with actions
Status: `done` (checked on an API 36 emulator, release build, with two videos recorded on the device: a photo then a video then a photo,
swipe from page to page, the player starting by itself on a video page, the controls, the double tap on both halves, previous and next,
favourite, tags, rename dialog, delete and undo, the explorer list afterwards; also a slowed-down transition frame showing the video
picture sliding and fading with the screen. Checked on an API 36 emulator (debug build 0.2.1, 2026-10-25): H.264 and H.265 (both with sound tracks) play, and a rotation keeps the position, but it paused a video that was playing (bug, fixed the same day, see DECISIONS.md; with the fix a second emulator, API 36, keeps a playing video playing through a rotation: 0:09 then 0:13 after it). Not checked: a long video, audio heard by ear, a large or damaged file, the
tablet, dark mode, a card volume, the swipe at the end of the list)
- Opening an image, a GIF or a video opens the same viewer on the images, GIFs and videos of the folder or view it came from, in list order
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
  in the explorer), Share, Rename (the explorer's dialog, same checks), Delete (to the trash, with an "Undo" in a snackbar; the viewer then shows
  the next item, or closes when none is left). Renaming a file to a name that is no longer an image or a video takes it out of the viewer. When the
  viewer closes after a delete or a rename, the explorer reloads its list.
- Not doing: cut and copy from the viewer, a slideshow, a speed control, choosing the skip length (10 s).

## F5 — Swappable UI styles
Status: `done` for two themes (a third would reuse the same mechanism)

- Two themes, chosen in the Settings page ("Appearance" section), applied at once and kept across launches (DataStore): **Ma** (default), the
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
  of file is an icon in its own soft colour (ochre folders, moss images, plum videos, indigo documents, teal packages, stone for the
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
- Known gaps: the "#" is gone from the selection bar (a tag icon replaces it).

## F6 — Organisation (phase 2): search, favourites, tags, sort rules
Status: `done` (search, favourites, tags, sort rules, export and import, excluded folders; see each part below)
### F6a — Search
Status: `done` (release build checked on an API 36 emulator: results with their folder, nested files, the accent and case match,
the clear and back controls, Back closing the keyboard, then the search, then going up, a search inside a sub-folder staying
in it, a search inside the Images view keeping only images. Measured on 50,000 files in 500 folders, about 6 s from the last
keystroke to the end of a walk with no match, first results after about 2 s when there are many; about 7 MB of Java heap.
Checked later on an emulator: a tag search in dark mode on the tablet two panes. Not checked: a large font in the search bar,
a card as the searched volume, results with real thumbnails)
- A magnifier in the top bar replaces the title with a field. It looks in the current folder and all its sub-folders; in
  a type view (Images, Videos, PDF, APK) it filters that view on every volume.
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
  view: every volume) and the destination. "Rules" in the overflow menu lists them (name, query, destination); a tap runs the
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
Status: `done` (checked on an API 36 emulator, release build: the page and its three sections, a mistyped folder refused, a real one
excluded, the Images shortcut and the name search skipping it, the search still working from inside it, the list kept after a force
stop, an exclusion removed, the export from the page, the folder picker (storages, going into a folder, excluding it, the "excluded"
mark, going up). Not checked: an exclusion on a card, a tag or rule run with an exclusion through
the UI (unit-tested), a very long exclusion list, the upgrade of a real version 3 install)
- The explorer's overflow menu keeps Sort, Hidden files, Grid view, Rules, Trash and gains "Settings". "Appearance", "Export my data"
  and "Import data" moved into the page, which has three sections: Appearance (theme and typeface radios, applied at once), Excluded
  folders, Data (export and import, unchanged).
- Excluded folders are skipped by every scan: the Images, Videos, PDF and APK shortcuts, the search by name and by tag, and the run of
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
- **G1 — Timeline** (`done`, checked on an API 36 emulator, debug build: 24 generated photos over 4 days and 2 videos, plus a hidden folder; the days and their counts, the All, Photos and Videos filters, the end of the list, light and dark, a tap opening the viewer at "1 / 26" and a swipe following the Gallery's order. Not checked: a real phone, a card volume, tens of thousands of files, the excluded folders through the UI (unit-tested), a delete or rename made in the viewer then reflected here, tablet): a thumbnail grid grouped under date headers (one per day, newest first, in the phone's locale), photos
  and videos mixed, a filter All | Photos | Videos. Date = the date taken, else the date modified. Mounted volumes are all read. The excluded
  folders (F6d) are left out, hidden files and folders (any dot-prefixed step) never, and the internal trash never
  shows. A file that no longer exists is not listed. A tap opens the media viewer (F4b) on the Gallery's items, in the Gallery's order.
- **G2 — Favourites and tags** (`done`, checked on an API 36 emulator, debug build: a long press selecting with the check and the count, a second item added by a tap, the star on two items, the Favourites filter, the tag dialog (a tag created, shown checked, its chip appearing and filtering to the one tagged item), delete to the trash with its Undo and the file back on disk. Not checked: Share through a receiving app, dark mode of the selection bar, the tablet, a card volume, a delete made in the viewer reflected in the Gallery): a long press starts a selection, a tap then toggles, "All" selects what is shown, Back or the cross leaves it. The bottom bar offers Share (files only), Favourite (filled when everything selected is starred), Tags (the explorer's dialog) and Delete (to the trash, with an "Undo" snackbar, no confirmation: media only). Cut, Copy and Rename are not offered here (no folder to paste into; rename stays in the viewer). Thumbnails show the star of a favourite. Under the date filter, a "Favourites" chip shows only the starred items and one `#tag` chip per tag in use shows only that tag (a second tap clears it); both follow the database live. After a delete or an undo the media index is asked to rescan the touched paths and the list is read again.
- **G3 — Folders** (`done`, checked on an API 36 emulator, debug build: the selector, cards with cover, name, parent folder and count, two folders both named "Screenshots" told apart by their parent, a folder opened as a timeline with its name as title, Back and the arrow returning to the list, light and dark. Not checked: a real phone, a card volume, many folders, the viewer opened from a folder): a Timeline | Folders selector at the top of the Gallery. The Folders view lists the folders that directly hold media as albums, newest media first: the newest picture as cover, the folder name, then "parent folder · n items". The kind filter, "Favourites" and tag chips apply to it (counts follow them). A tap opens the folder as a timeline by date (its own media only, not its sub-folders, which are albums of their own); Back or the arrow closes it, the selection acts as in the Timeline. A folder that no longer holds anything that passes the filters closes by itself.
- **G4 — Collections** (`done`, checked on an API 36 emulator, debug build: two folders selected in the Folders view and put in a new collection through the dialog, the Collections view with its card (cover, "3 folders · 8 items"), the collection opened as a timeline of only those folders' media grouped by day, the manage dialog (folders with a cross, "Add a folder…", delete), a folder added through the folder picker (the button turning into "Remove this folder") and its media appearing, a new empty collection opening at once on its "no media" message, the delete with its confirmation, the collection kept after a restart, light and dark. Not checked: renaming through the dialog by hand (unit-tested), the collections in the export and import through the UI (unit-tested), a card volume, a folder renamed by the app while in a collection through the UI (unit-tested on the store), a real phone, the tablet): a named group of folders, shown as one timeline by date. A collection copies and moves nothing: it lists the media lying in its folders or below them, with the exclusions, the hidden-file rule and the filters of the Gallery applied. Made two ways: in the Folders view, a long press then a tap select folders and "Collection" in the bottom bar asks for an existing collection or a new name; in the Collections view, "New collection" asks for a name, makes an empty collection and opens it. The pencil at the top of an open collection opens "Manage the collection": rename (an empty name or another collection's name, ignoring case and accents, is refused), a cross to take a folder out, "Add a folder…" (the folder picker of the settings page, any folder, whether it holds media yet or not; its button adds or removes the folder being shown), and "Delete the collection" (asks first and says the files are not touched). Stored in the app database (version 5, two tables; the migration from 4 is automatic and tested on a hand-built version 4 file), follows a folder renamed or moved by the app (a sub-folder with it), and is part of the export and the import (F6c; a collection already there with the same name gets the folders added). The cards show the folder and item counts and the newest picture of what passes the filters.
- **G5 — Tablet and date scroller** (`done`, checked on an API 36 emulator resized to 1600 x 1000 px at 213 dpi (about 1200 dp wide) and on the phone-size screen, debug build: the two panes for Folders and Collections, the current folder highlighted, "Choose a collection in the list.", Back leaving the Gallery, and 60 pictures over eight months for the scroller: the handle appearing while the list moves, dragged to June with its bubble "June 2026" and the list on June. Not checked: a real tablet, rotation, a foldable, the scroller with a very long list, dark mode of the two panes): **two panes** from a window of 720 dp (like the explorer): in the Folders and Collections views the list is on the left (300 dp, compact rows: a small cover, the name, the parent folder or the counts), and the timeline of the one chosen on the right, in the chosen layout. Choosing in the list does not leave the screen, so Back leaves the Gallery, the title stays "Gallery" and the Timeline | Folders | Collections selector stays visible. A long press on a folder row selects it (to add to a collection) as in the phone cards; "New collection" sits at the top of the collections list. The Timeline view stays one pane over the whole width. **Date scroller**: on every timeline with at least 30 items (days included) a handle appears at the right edge while the list moves and stays 2.5 seconds; dragging it jumps through the timeline and a bubble names the month under the finger ("June 2026", in the phone's language). Only the handle takes touches, so the pictures stay tappable.
- **G6 — Layouts** (`done`, checked on an API 36 emulator, debug build: 14 generated pictures of different shapes over two days; the menu, the four layouts, small and medium sizes, the choice kept after a restart, light and dark. Not checked: the Large size on screen, rotation, the tablet, a real phone, thousands of pictures, a wide panorama in a real photo): the Gallery's top bar has a layout button on every timeline (all media, a folder, a collection) with a menu of the **layout** (check mark on the current one) and the **picture size**. Layouts: **Grid** (square cells, the default), **Mosaic** (rows of equal height, each picture at its own shape, every row as wide as the screen, the last row not stretched), **Masonry** (columns of equal width, each picture at its own height), **Column** (one picture at a time, full width; a very tall portrait is cut a little). Sizes: Small, Medium (default), Large: they set the width of the cells of the grid and the masonry and the height rows of the mosaic aim at (the column ignores it). Both choices are kept across launches (the settings storage), whichever timeline is open. A picture's shape comes from the media index (its size and the turn it is displayed with); a missing size is a square, and a shape beyond 3:1 or 1:2.5 is held to those limits so one picture cannot spoil a row. Not doing (yet): pinch to change the size (the menu does it; a gesture is hard to test), a zoom from days to months and years, a compact mode without day headers.
- Not doing: albums by anything but folder, a map or places, faces, editing, a slideshow, searching file contents.
- Risks: the media index can lag behind the disk (a fresh copy, a card just inserted) and `MANAGE_EXTERNAL_STORAGE` may not be enough to
  read all of it without the media permissions: to check on a device in G1.

## F7 — Private vault (phase 3)
Status: `planned`
## F8 — Editing (phase 4)
Status: `in progress` (image editor E1 to E4 and video editor V1, video to GIF V2 and speed V3 done)
Edits start from the media viewer (F4b): an "Edit" action in its action bar opens the editor for the picture on screen (not for GIFs, which
are animated; videos get their own editor later). Nothing is ever lost: the result is saved as a **copy** next to the original, named like a
name clash ("photo (1).jpg"); "Replace the original" is offered too, and it sends the old file to the trash with an "Undo".
- **E1 — Image editor, base** (undo and redo of every step, and a hold-to-compare with the original, come with it): crop (free, 1:1, 4:3, 3:2, 16:9, with the picture's own shape), rotate by quarter turns, flip both ways, resize
  (by percentage or by the long side in pixels, keeping the shape), then save. The format is kept (JPEG, PNG, WebP); a copy keeps the date of the
  original so it sits next to it in the Gallery. Heavy work runs off the main thread, on a downsized preview while editing and on the full
  picture when saving.
  Status E1: `done` (checked on an API 36 emulator, debug build: opening from the viewer, a corner dragged (a 640 x 480 picture cropped to 494 x 353),
  rotation then 1:1, resize by percentage (EXIF-turned picture, 600 x 800 shown, 50 % gives 300 x 400), a copy keeping camera, date and place
  with the orientation reset to 1, "Replace the original" (file replaced, old one in the trash, "Undo" brings it back and the viewer shows it
  again), the discard dialog, the editor in dark mode, a new empty editor each time it is opened. The frame sits inside a margin so its
  handles are out of the system's Back-gesture zone. Not checked: the hold-to-compare, a very large picture, a card volume, tablet, a real pinch-free drag on a phone.)
- **E2 — Light and colour, filters** (`done`, checked on an API 36 emulator, debug build: the Light tab with three sliders from -100 to 100 (value shown, "Reset"), saturation at -100 turning the picture grey live, brightness at 53 read back in the saved copy (207 against 208 on screen), Sepia and Vivid chips, light and dark. Not checked: the other filters by eye, a huge picture, tablet): two more tools in the tab bar. **Light**: Brightness, Contrast, Saturation; the picture follows the finger at once, one undo step per slider release, "Reset" puts the three back in one step. **Filters**: None, Black and white, Sepia, Vivid, Warm, Cool, Faded, applied before the sliders; the picture behind shows the choice at once. The same colour matrix draws the preview and the saved picture (applied last, after the crop and resize); holding "compare" shows the original uncoloured.
- **E3 — Hide a zone** (`done`, checked on an API 36 emulator, debug build: the Hide tab, a pixelated zone and a blurred zone drawn by a drag, both in the saved copy, light and dark. Not checked: a zone then a rotation through the UI (unit-tested), a real face or text, a very large picture, tablet): a "Hide" tab with two chips, Pixelate and Blur; a drag on the picture draws a rectangle and, when the finger lifts, that zone is hidden in the chosen style as one undo step (a drag under 2 % of the picture is ignored). The strength follows the zone (a sixth of its shorter side, at least 4 px), so a face stays unrecognisable and a line of text unreadable. Zones turn and flip with the picture; they are applied at full resolution when saving, before the crop. A zone cannot be moved or removed alone: undo takes the last one off.
- **E4 — Location and details** (`done`, checked on an API 36 emulator, debug build: the details of a picture with a camera, a date and a GPS point (size, dimensions, taken, modified, camera, place, folder), light and dark; the "Remove the location" switch on a plain copy (saving is allowed with no other step), the copy keeping camera and date but with an empty GPS block. Not checked: the shutter and ISO line on a real camera picture, a video's details, a HEIC picture, a picture without metadata through the UI, tablet):
  - **Remove the location**: a switch row above the save buttons, shown only when the picture is a JPEG (or is saved as one) and carries a place. When on, the copy or the replacement keeps the camera and the dates but no GPS tags; with nothing else changed it still lets you save, so it doubles as "a copy without location". PNG and WebP copies never carry metadata.
  - **Details** (viewer, an "i" button at the right of the top bar, images and videos): a dialog listing only what the file has: size, dimensions (as displayed), duration (video), taken (from the metadata), modified, camera, settings (shutter, aperture, focal length, ISO), place as "48.8567° N, 2.3522° E", folder. The place is text only: no map, no network.
- **V1 — Video editor** (`done`, checked on an API 36 emulator, debug build, with a 20 s 1280 x 720 H.264 video with sound: the editor opening from the viewer's "Edit" on a video, both trim handles dragged (0:04 to 0:15, the picture following the handle), 50 % and "Remove the sound", the export running in the background, the copy `clip (1).mp4` with the original's date and 640 x 360, 10.9 s, no audio track, the original untouched; "Replace the original" (muted only): the file replaced, the old one in the trash; light and dark. Not checked: a release (R8) build, a long or large video, H.265 or a turned (portrait) video, cancelling from the notification, a card volume, the notification permission prompt, tablet): the viewer's "Edit" action now also opens a video editor. One screen: the video on its first frame with a play button, a **preview of the part kept** (a play button, a progress bar and "elapsed / length" above the range; a tap on the picture does the same; playing starts at the start of the part kept, stops exactly at its end and leaves its last picture on screen so the cut can be judged, and a new press starts again from the start; moving a handle pauses it; checked with a test video that shows its own timecode: the last picture shown was the one the end handle showed, and a second press started again at the start), a two-handle range for the **part kept** (the picture follows the handle being moved, at least half a second kept), "Remove the sound", the size (Original, 75, 50, 25 %, the result shown in pixels, always an even width and height, never enlarged), then "Export a copy" or "Replace the original". Output is always MP4 (H.264, AAC): a copy gets a free name ("name (1).mp4") and the original's date; a replacement sends the original to the trash and takes the name `name.mp4`. The export runs in a WorkManager foreground service with a progress notification and a Cancel action, so it goes on when the editor is closed; the viewer says "Export started" and the notification says when it is done or if it failed. There is no "Undo" snackbar after a replacement (the editor is gone): the old video is in the Trash screen. The explorer and the Gallery list the new file the next time they refresh. Not doing (yet): speed, rotating or cropping a video, choosing the quality, merging.
- **V2 — Video to GIF** (`done`, checked on an API 36 emulator, debug build, with the 20 s test video: the Video | GIF chips, the rate and size chips, the result line, "Create the GIF" on a 7 s part at 15 images a second and 320 px: `clip.gif` of 320 x 180, 109 frames, 70 ms each, looping forever, 889 KB, the video untouched; light and dark. The encoder is also tested by decoding its output with the JDK's GIF reader. Not checked: a release (R8) build, a long clip near the frame limit, a portrait or H.265 video, cancelling, a real phone (the emulator took about a minute for 109 frames, one `MediaMetadataRetriever` seek per picture; a phone is expected to be faster, not measured)): in the video editor a "GIF" chip turns the options into a rate (8, 10 or 15 images a second), a size (longer side 320, 480 or 640 px, never enlarged) and the part kept (the same trim handles); "Result" shows the size and the number of pictures. A GIF holds at most 300 pictures (30 s at 10 a second): a longer part shows how long it may be and the button stays off. A GIF is always a new file next to the video ("name.gif", "name (1).gif" when taken) with its date; it never replaces the video. Same background service, notification and Cancel as the video export. Pictures are written whole, each with its own 256-colour palette (median cut, no dithering): sharp for graphics and screen recordings, banded on smooth gradients, and bigger than a tuned GIF. Not doing (yet): dithering, difference coding between pictures, a frame-rate or palette choice beyond the three, animated WebP.
- **V3 — Speed** (`done`, checked on an API 36 emulator, debug build, with the 20 s test video: the speed chips 0.5, 0.75, 1, 1.5, 2 and 4 times, the result line showing the new length (0:10 at 2 times, 0:40 at half speed), the preview playing at the chosen speed (3.5 s of video in about 2 s at 2 times), an export at 2 times: 10.04 s with the sound kept, 1280 x 720; light and dark. Not checked: 4 times or 0.5 times exports, a long video, the sound's quality by ear, a release build): a "Speed" row in the video editor. The picture and the sound play faster or slower together (the sound's pitch is kept); with "Remove the sound" only the picture changes. The preview plays at the chosen speed and still stops exactly at the end of the part kept. "Result" gives the size and the length after the speed. A speed alone is enough to export. Not in the GIF mode (a GIF keeps the speed as filmed).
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

## Idea backlog (not committed)
Duplicate finder, storage clean-up (large files, old APKs, screenshots), zip archives, recents, rule-based auto-sort.

## Open questions
See `docs/QUESTIONS.md`.
