# Checks and known gaps

**Names of copies, 2026-10-26, API 36 emulator (debug)**: a 2x export without sound saved as `clip-2x-muted.mp4`, a rotated photo as `photo-rotate.jpg`. The other tags, the collision " (1)" and the GIF name are unit-tested only. Not checked: a copy of a file that already carries tags, a very long name, the release build.

**Lists refreshed when an export ends, 2026-10-25, API 36 emulator (debug)**: a 2x export started, the explorer's folder list left on screen showing one file, and 25 seconds later "clip (1).mp4" had appeared with no touch. Not checked: the Gallery (same call), a GIF export, a folder other than the one on screen.

**Export opens the exports list, 2026-10-25, API 36 emulator (debug)**: starting a 2x export from the video editor landed on the list with the new line at 28 %, and Back returned to the viewer. Not checked: a GIF export (same code), the release build, dark mode of the list.

**Refresh and the viewer's fresh list, 2026-10-25, API 36 emulator (debug)**: the menu with "Refresh" first (light only); a file added with `adb` shown after Refresh; the viewer reopened on the same video showing "2 / 3" with the new file (it showed the old count before the fix, "1 / 1" in the case reproduced). Not checked: the exact sequence reported (export, delete the copy, export again under the same name) on a phone, dark mode of the menu, Refresh inside a search or a type view, the tablet.

**Exports list and delete confirmation, 2026-10-25, API 36 emulator (debug)**: a GIF running at 33 % with its gauge while a video export waited ("Waiting"); the same GIF in the notification shade as "Creating the GIF - 38 % - now" with a bar; the finished lines; a tap on a finished line opening the file alone in the viewer ("1 / 1"); Delete in the viewer asking "Delete 1 item?", Cancel keeping the file; a link to a folder opening the explorer in it and a link to the list reaching it from an app already open (what a notification tap sends). Not checked: tapping the real notification (links simulated with `am start` extras), the Cancel button of the notification or of a line, "Show the folder" in the notification, the delete dialog in the explorer and the Gallery by hand (unit-tested), dark mode of the list, a failure line, a tablet.

**Video crop (V4), 2026-10-25, API 36 emulator**: debug: the Crop tab with its frame (light and dark), 1:1 then the frame dragged to the left edge, an export of 720 x 720, 20.02 s, sound kept, the pictures being exactly the framed zone (red, green, yellow, blue bands); 4:3 on 1280 x 720 gave 960 x 720. Release (R8): a 1:1 crop export gave 720 x 720, 20.02 s with sound. Not checked: a portrait or turned video, a crop with the speed at 4 times, the 9:16 chip on screen (it sits past the right edge of the chip row), a long video, tablet.

**Release build (R8), 2026-10-25, API 36 emulator**: details panel, image editor, video export and GIF creation checked (see the Checkpoint entry in DECISIONS.md). Not run in release: the Gallery, the explorer, the PDF viewer and the trash (checked in release earlier, before the editors).

How each feature of `docs/SPEC.md` was checked (emulator, build, date) and what was not. Moved out of the SPEC on 2026-10-25
to keep the file that is read at every session short. Not imported with `@`: read it when a feature is touched.

## F1 — Folder explorer

- list view, grid view, thumbnails for images/GIF/video, sort, hidden toggle, back to parent,
tappable path bar, type shortcuts, tablet two panes: done. Checked by hand on an API 36 emulator: permission gate, root
listing, open folder, back, hidden file filtered, image thumbnails (light and dark); grid with image thumbnails,
two-line names, selection in the grid, path bar taps up to a parent and to the root; shortcuts Images, PDF, Videos
(empty state) and Downloads on a small tree, opening an image from the Images view and swiping across folders,
Back leaving the view (light only). Not checked: video and GIF thumbnails, grid in dark and with a large font,
a scan on a real device or with a cold file cache, shortcuts APK and with hidden files shown through the UI

## F2 — Selection and file operations

- select, cut, copy, paste, delete with undo, rename, share, background paste with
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
the UI, an SD/USB volume, long names, tablet

## F4 — Viewers (image, GIF, video, PDF)

- images, GIFs and videos are one viewer, see F4b. PDF reader: checked on an emulator (release build) with a generated
5-page PDF incl. one landscape page: pages in a vertical list rendered on demand at screen width, "Page n / N" in the top bar, a damaged
file shows an error message and back returns to the folder. Large PDF checked on a real phone (see DECISIONS.md, 2026-10-25): 600 pages open and render, memory stays bounded, scrolling is jerky. Not checked: password-protected PDFs,
rotation, tablet; the pinch with a real finger. GIF animation checked on a real phone (Xperia XZ2 Compact, Android 14+, debug build, 2026-10-25): a generated 12-frame GIF loops, and keeps playing while zoomed by double tap, then returns to the whole image. Known limits: no PDF zoom, no text search or
selection, no links, placeholders use the first page's shape so the list can jump when pages differ in size

## F4b — One media viewer (images, GIFs, videos), with actions

- checked on an API 36 emulator, release build, with two videos recorded on the device: a photo then a video then a photo,
swipe from page to page, the player starting by itself on a video page, the controls, the double tap on both halves, previous and next,
favourite, tags, rename dialog, delete and undo, the explorer list afterwards; also a slowed-down transition frame showing the video
picture sliding and fading with the screen. Checked on an API 36 emulator (debug build 0.2.1, 2026-10-25): H.264 and H.265 (both with sound tracks) play, and a rotation keeps the position, but it paused a video that was playing (bug, fixed the same day, see DECISIONS.md; with the fix a second emulator, API 36, keeps a playing video playing through a rotation: 0:09 then 0:13 after it). Not checked: a long video, audio heard by ear, a large or damaged file, the
tablet, dark mode, a card volume, the swipe at the end of the list

## F6a — Search

- release build checked on an API 36 emulator: results with their folder, nested files, the accent and case match,
the clear and back controls, Back closing the keyboard, then the search, then going up, a search inside a sub-folder staying
in it, a search inside the Images view keeping only images. Measured on 50,000 files in 500 folders, about 6 s from the last
keystroke to the end of a walk with no match, first results after about 2 s when there are many; about 7 MB of Java heap.
Checked later on an emulator: a tag search in dark mode on the tablet two panes. Not checked: a large font in the search bar,
a card as the searched volume, results with real thumbnails

## F6d — Settings page and excluded folders

- checked on an API 36 emulator, release build: the page and its three sections, a mistyped folder refused, a real one
excluded, the Images shortcut and the name search skipping it, the search still working from inside it, the list kept after a force
stop, an exclusion removed, the export from the page, the folder picker (storages, going into a folder, excluding it, the "excluded"
mark, going up). Not checked: an exclusion on a card, a tag or rule run with an exclusion through
the UI (unit-tested), a very long exclusion list, the upgrade of a real version 3 install

## F1 — Sort button (2026-10-31, after the menu below)
Checked on an API 36 emulator (debug build): the ⇅ button in the top bar; the panel (Name, Date, Size, Type; Ascending, Descending), left open while choosing Date then Descending (the list reordered newest first), Descending again, then Ascending (the list reordered oldest first), closed by a tap outside; the simplified menu (Refresh, Grid view, Hidden files, Tools, Trash, Settings); the panel in dark mode, and in French (app locale) in dark mode, where "↓ Décroissant" fits after the width was raised to 296 dp and each chosen item gained a check. Not checked: Size and Type through the panel (same code), the sort inside a type view, a search or the Favourites, a 200 % font, a tablet, TalkBack on the panel.

## F1 — Overflow menu (reorganised 2026-10-31, the View fold described here was replaced the same day by the sort button above)
Checked on an API 36 emulator (debug build): the closed menu (Refresh, View, Tools, a rule, Trash, Settings); View opened (the four sort keys with the active one marked, Grid view, Hidden files) and its text aligned with the other rows after two fixes (a blank icon slot on the title rows, a 24 dp spacer on the two switch rows); Tools opened (Duplicates, Rules, Exports with their icons) and closing View; sorting by Date and again by Date (the arrow went from up to down and the list reordered); the menu in dark mode; the Grid view switch (the grid appeared and the menu closed, then back to the list), Trash and Duplicates opened through it. Not checked: Rules, Exports, Settings, Refresh and the Hidden files switch through the new menu (same handlers as before), Duplicates greyed in a result list, a 200 % font, a tablet, TalkBack on the fold titles.

## F11 — Music library and player folders, step 2
Checked on an API 36 emulator (debug build, 2026-10-26, Ink theme): the three WAV files of a folder (no tags): the "Music" entry in the drawer, the Songs list with Play and Shuffle and the durations, the Albums list (the folder name as album, "Unknown artist · 3 songs", 2:00), the album opened with its songs, a tap on the second song starting it at "2 / 3" with the player opening, Back returning to the album with the mini-player, the Settings section "Player folders" (empty message, the picker with its own title and "Include this folder", the chosen folder listed with its cross), the library then showing "No music found." with the "Open Settings" button and the mini-player, and the library back to its three songs once the folder was removed; the Songs list in dark. Unit-tested: the filtering by chosen folders and exclusions (a neighbour folder with the same prefix, an exclusion below and above a chosen folder, hidden, missing and duplicate files), the sort by title, the grouping and order of albums, artists and folders, the cleaning of the raw index columns, the stored folders (real SQL), the move following, the export and the import, and the migration from a hand-built version 5 file. Checked afterwards with three generated MP3 files carrying a title, an artist, an album and a cover picture (two songs of one album, one of another): the three songs with their pictures, the albums list with the two pictures and the files with no picture keeping the icon, and a tap on a tagged song opening the player with its title, "artist · album" and the cover (not the file name). Not checked: a cover file in the folder instead of an embedded picture, a compilation with an album artist, a very long list scrolling, a card volume, Shuffle through the UI, the error state, thousands of songs, the tablet, a 200 % font, rotation.

## F11 — Audio tag editing, step 3
Checked 2026-10-31. Unit tests: the form rules (`SongTagsTest`), the safe save with a fake editor (`SongTagUpdaterTest`: new tags in place under the same name, the old file in the trash, a failed write, a result that reads back wrong, a file the trash refuses, a missing file, no change), the real library on generated files (`JaudiotaggerTagEditorTest`: an MP3 and a WAV take all seven fields, a field can be cleared, the sound bytes stay identical, an unknown or damaged file is refused), the whole save with the real library (`SongTagUpdaterRealTest`) and the ViewModel (`SongTagEditViewModelTest`).
Checked on an API 36 emulator (debug build): a generated MP3 with ID3v2 tags (title, artist, album, year, "1/10", genre): the form opened by a long press shows them (the track as 1); a new title and an album artist saved, the library lists the new title, the file holds the new frames, the old file is in `.trash`; a generated MP3 with no tag: saved with a title, artist and track as a new ID3v2 tag; from the player, on a 62 s song playing: the pencil, a new title, Save, the player shows it at once and goes on playing from the same position (0:12 then PLAYING); an invalid track marks its field with the message, in dark mode; the form in light and dark.
Two bugs found on the emulator and fixed the same day: the working copy was named ".name.mp3.part", so the library took its format from "part" and refused every file (the original was left intact, as designed; the fake editor now also tells the format from the extension, and a test uses the real library), and a second edit of the same song opened the saved ViewModel of the first and closed at once (the screen key now carries a session).
Cover picture (same day): unit tests `CoverArtTest` (the sizing), the real library (an MP3 takes a picture and returns it byte for byte, a tag edit keeps it, a new one replaces it, Remove takes it out), the safe save with the fake (a cover alone saves, a picture that does not come back is thrown away, removal, a kept picture survives a tag edit) and the ViewModel (a chosen picture shows and enables Save, an unreadable image, removing the file's own picture, removing a picture just chosen). On an API 36 emulator (debug): a 1600 x 1200 PNG with transparent squares chosen in the system picker; the preview showed it with the squares white; saved: the file holds an APIC frame, `image/jpeg`, type 3, 1000 x 750, 35 KB, the library list shows it as the song's picture; the form opened again shows the file's own picture, in dark mode too; "Remove the cover" then Save left no picture in the file.
Several songs (same day). Unit tests: the shared values and the patch (`SongTagsBatchTest`: shared fields filled and mixed ones empty, nothing typed changes nothing, a typed value on every song with their titles kept, a shared field emptied clears it, a bad year), the runner with the fake editor (`SongTagBatchTest`: an album set on every song while titles stay, a cover for all, a failing song reported while the others are written, a stop between songs, unreadable songs left out and named, the shared cover found and differing ones flagged, progress) and the ViewModel (`SongTagBatchViewModelTest`). On an API 36 emulator (debug): the situation reported by the developer reproduced with generated MP3s ("Mix" by three artists listed as three albums); three songs picked (long press, two taps), the bar "Edit tags", the batch form (album "Mix" filled, year and genre "Different values", album artist empty), album artist "Collectif" and a cover chosen, "Apply to 3 songs": "3 songs changed"; the Albums list then shows one "Mix · Collectif · 3 songs" with the cover; the files hold the new album artist and picture on each song and kept their own title, artist, year, track and genre. A long press on an album opens the batch form, in dark mode; Back without a change returns to the library. A first run showed the list jumping when the selection started (chips and Play row hidden): fixed.
Not checked: a batch with a failing song or a stop through the UI (unit-tested), a batch of hundreds of songs (time, memory), songs on an SD card, a tablet, the selection with the list scrolled far down, a 200 % font in the batch form, the new tags reaching the notification of a song of the batch that is playing, one song picked then "Edit tags" (the single form, same code path as before).
Not checked: a cover on M4A, FLAC, Ogg, WMA files (and WAV, whose tag may not take a picture: it would then fail with "not written" and the file stays as it was), a very large or animated image, a CMYK or 16-bit JPEG, the image picker on a phone that has Google Photos, a cover shown in the notification after a change while the song plays.
Not checked: M4A, FLAC, Ogg, WMA files (the library writes them; only MP3 and WAV were tried, on generated files), a file with a cover picture (the picture is meant to stay), a file with ID3v2.4 or compressed frames, a card volume, a very large file, a tablet, a 200 % font, a failure after the old file left the folder (the swap is not interrupted by cancelling, but a kill at that instant was not tried), TalkBack on the long press.

## F11 — Audio player, step 1
Checked on an API 36 emulator (`umineko-test` AVD, release build, then the debug previews built): three 40 s WAV files in a folder; a tap on the third started at "3 / 3" with that file's name as title; next and previous (disabled at the ends); the mini-player after Back, with play or pause and the close cross; the media session and a `mediaPlayback` foreground service still `PLAYING` after Home; light and dark. The mini-player's bottom padding follows the system bar (checked with no selection bar). Not checked: tags and a cover (the test files are WAV with none), repeat and shuffle behaviour through the UI, a failing file, the notification's buttons, Bluetooth, a call, rotation, the tablet, the mini-player above the selection or paste bar, a real phone. The first AVD (`Medium_Phone_API_36.1`) is full (95 %) and refused every install.

## F9 — Gallery

- **G1 — Timeline**: `done`, checked on an API 36 emulator, debug build: 24 generated photos over 4 days and 2 videos, plus a hidden folder; the days and their counts, the All, Photos and Videos filters, the end of the list, light and dark, a tap opening the viewer at "1 / 26" and a swipe following the Gallery's order. Not checked: a real phone, a card volume, tens of thousands of files, the excluded folders through the UI (unit-tested), a delete or rename made in the viewer then reflected here, tablet

- **G2 — Favourites and tags**: `done`, checked on an API 36 emulator, debug build: a long press selecting with the check and the count, a second item added by a tap, the star on two items, the Favourites filter, the tag dialog (a tag created, shown checked, its chip appearing and filtering to the one tagged item), delete to the trash with its Undo and the file back on disk. Not checked: Share through a receiving app, dark mode of the selection bar, the tablet, a card volume, a delete made in the viewer reflected in the Gallery

- **G3 — Folders**: `done`, checked on an API 36 emulator, debug build: the selector, cards with cover, name, parent folder and count, two folders both named "Screenshots" told apart by their parent, a folder opened as a timeline with its name as title, Back and the arrow returning to the list, light and dark. Not checked: a real phone, a card volume, many folders, the viewer opened from a folder

- **G4 — Collections**: `done`, checked on an API 36 emulator, debug build: two folders selected in the Folders view and put in a new collection through the dialog, the Collections view with its card (cover, "3 folders · 8 items"), the collection opened as a timeline of only those folders' media grouped by day, the manage dialog (folders with a cross, "Add a folder…", delete), a folder added through the folder picker (the button turning into "Remove this folder") and its media appearing, a new empty collection opening at once on its "no media" message, the delete with its confirmation, the collection kept after a restart, light and dark. Not checked: renaming through the dialog by hand (unit-tested), the collections in the export and import through the UI (unit-tested), a card volume, a folder renamed by the app while in a collection through the UI (unit-tested on the store), a real phone, the tablet

- **G5 — Tablet and date scroller**: `done`, checked on an API 36 emulator resized to 1600 x 1000 px at 213 dpi (about 1200 dp wide) and on the phone-size screen, debug build: the two panes for Folders and Collections, the current folder highlighted, "Choose a collection in the list.", Back leaving the Gallery, and 60 pictures over eight months for the scroller: the handle appearing while the list moves, dragged to June with its bubble "June 2026" and the list on June. Not checked: a real tablet, rotation, a foldable, the scroller with a very long list, dark mode of the two panes

## F8 — Editing (phase 4)

- **E2 — Light and colour, filters**: `done`, checked on an API 36 emulator, debug build: the Light tab with three sliders from -100 to 100 (value shown, "Reset"), saturation at -100 turning the picture grey live, brightness at 53 read back in the saved copy (207 against 208 on screen), Sepia and Vivid chips, light and dark. Not checked: the other filters by eye, a huge picture, tablet

- **E4 — Location and details**: `done`, checked on an API 36 emulator, debug build: the details of a picture with a camera, a date and a GPS point (size, dimensions, taken, modified, camera, place, folder), light and dark; the "Remove the location" switch on a plain copy (saving is allowed with no other step), the copy keeping camera and date but with an empty GPS block. Not checked: the shutter and ISO line on a real camera picture, a video's details, a HEIC picture, a picture without metadata through the UI, tablet

- **V1 — Video editor**: `done`, checked on an API 36 emulator, debug build, with a 20 s 1280 x 720 H.264 video with sound: the editor opening from the viewer's "Edit" on a video, both trim handles dragged (0:04 to 0:15, the picture following the handle), 50 % and "Remove the sound", the export running in the background, the copy `clip (1).mp4` with the original's date and 640 x 360, 10.9 s, no audio track, the original untouched; "Replace the original" (muted only): the file replaced, the old one in the trash; light and dark. Not checked: a release (R8) build, a long or large video, H.265 or a turned (portrait) video, cancelling from the notification, a card volume, the notification permission prompt, tablet

- **V2 — Video to GIF**: `done`, checked on an API 36 emulator, debug build, with the 20 s test video: the Video | GIF chips, the rate and size chips, the result line, "Create the GIF" on a 7 s part at 15 images a second and 320 px: `clip.gif` of 320 x 180, 109 frames, 70 ms each, looping forever, 889 KB, the video untouched; light and dark. The encoder is also tested by decoding its output with the JDK's GIF reader. Not checked: a release (R8) build, a long clip near the frame limit, a portrait or H.265 video, cancelling, a real phone (the emulator took about a minute for 109 frames, one `MediaMetadataRetriever` seek per picture; a phone is expected to be faster, not measured)

- **V3 — Speed**: `done`, checked on an API 36 emulator, debug build, with the 20 s test video: the speed chips 0.5, 0.75, 1, 1.5, 2 and 4 times, the result line showing the new length (0:10 at 2 times, 0:40 at half speed), the preview playing at the chosen speed (3.5 s of video in about 2 s at 2 times), an export at 2 times: 10.04 s with the sound kept, 1280 x 720; light and dark. Not checked: 4 times or 0.5 times exports, a long video, the sound's quality by ear, a release build
