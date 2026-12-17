# F2 — Selection and file operations

Part of the product specification (`docs/SPEC.md` lists every feature and links here).

Status: `in progress` (checks and gaps: `docs/CHECKS.md`)
- Long-press a row to start a selection; a tap then toggles. Top bar shows the count and "All"; back or the close
  icon leaves the mode. Bottom bar (since 2026-11-11): Cut, Copy, Rename, Share and Favourite on the left, **More** (a menu: Zip in a folder, see F14; Process pictures, see F18; Tags; Copy path; Properties, see below) and Delete alone on the right. The bar fits a phone without scrolling; before that date it held seven actions and scrolled, which hid Tags and later Properties past the edge with no hint. In a list of results "Folder" replaces the clipboard actions; the Gallery's bar has Share, Favourite, More (Tags) and Delete.
- Cut/Copy fills a clipboard and leaves selection mode; the user browses normally; a bottom bar offers
  "Paste here" (disabled with a hint in the folder the files come from, or inside a copied folder) and Cancel.
  Moving a file = long-press, Cut, navigate, Paste here (4 actions plus the navigation).
- Name clashes are settled before anything starts, because the paste then runs in the background: "Paste here"
  checks the destination and asks once per clash (since 2026-11-12 the question shows the two files, "Existing" and "New", each with its size
  and date and the newer one marked, then three choices that each say what they do, none of them red: **Keep both** "The new one gets (1) in
  its name", **Skip** "The existing one stays as it is", **Replace** "The old one goes to the trash"; "Apply to the other clash" or "to the n
  other clashes" is offered only when others are waiting, and a folder shows "Folder" instead of a size). Dismissing counts as Skip. Copying into the same folder
  duplicates without asking. A name that appeared after the questions (no decision) is kept both, never overwritten.
- Cross-volume move = copy, verify (size and file count), then delete the source; a failed copy leaves the source and
  removes the partial result. Files are written under a hidden ".part" name and renamed when complete.
- **Rename several** (`done`, 2026-10-31; checks and gaps: `docs/CHECKS.md`): with two or more items selected, "Rename" opens its own page, modelled on the Finder's. Three modes, each keeping its own fields: **Replace** (find and replace text in the name, the extension or both; an "Ignore case" switch), **Add** (text before the name or after it, before the extension), **Format** (a name plus an index, a counter padded with zeros to the width of the last number with a minimum of two digits, a date `2024-10-31`, or a date and time `2024-10-31 14-05-09` taken from the modified date; the number or date after or before the name; a start number for the index and counter). The extension is kept unless the mode touches it. Under the form every selected item is listed (in the order of the list) with its current name and the one it would get, unchanged ones marked; nothing is touched until "Rename n items". A name that is empty or invalid, a name used by another item of the batch, or a name already in the folder (case ignored, other items of the batch included, so swapping two names is refused) is shown in red and keeps the button off for the whole batch (the Finder's choice: all or nothing). The renames are `FileOperations.rename`'s, one after the other in the application scope, so favourites, tags and exclusions follow as for a single rename and the work ends even if the page is closed; a rename the system refuses leaves that file as it was and is named in the final report. Folders can be in the batch (the extension rules never apply to them). Not doing: regular expressions, a rename by the date taken (EXIF), an undo of the batch, renaming from the Gallery.
- **Copy path** (`done`, 2026-11-11; checks: `docs/CHECKS.md`): "Copy path" in the selection bar's **More** menu (explorer and result lists, not the Gallery) puts the full path of every selected item on the clipboard, one per line, in the order of the list on screen. No message of its own: Android 13 and later confirm a copy themselves.
- **Properties** (`done`, 2026-11-11; checks: `docs/CHECKS.md`). The action sits in the bar's **More** menu, checked on an emulator): with exactly one item selected, "Properties" in the selection bar's **More** menu (explorer and result lists, not the Gallery) opens a dialog: name, size, modified date and folder, and for a folder its **total size** and its contents ("n files · m folders"). The dialog (rows of a small label over its value, with a hairline between rows, the values selectable to copy a path or a size; the media viewer's details use the same rows) opens at once with "Calculating…" and fills in when the walk of the tree ends; closing it stops the walk. The walk counts everything on disk (hidden files and the trash included) and does not follow symbolic links. No permissions, owner or type line.
- Rename: enabled for one selected item (file or folder); with several it opens the page above. A dialog pre-selects the name without its
  extension. It never overwrites: a taken name shows "A file already has this name" and nothing changes. Refused
  names: empty, containing "/", "." or "..", over 255 bytes. Changing only the letter case is allowed.
- Share: enabled when the selection holds only files (no folder). Opens the system share sheet with one file or
  several (mixed types are offered as any-type); the receiving app gets read access to those files only.
- Delete: always asks first (since 2026-11-12 the question says what it does: "Move n items to the trash?", then the room they take when the selection holds files only, "111 B. You can restore them from the Trash."; with a folder in the selection no size is given, a folder's size needing a walk; the confirm button reads "Move to the trash"), then the selection goes to the trash; there is no "Undo" banner afterwards (the Trash screen restores). The same dialog guards the viewer and the Gallery.
- The paste runs in a WorkManager foreground service: it goes on when the screen is closed. A notification shows
  "n / total · name" with a Cancel action, and the explorer shows a banner with the same numbers and a Cancel
  button; the "Paste here" button waits for the end (one operation at a time). The first paste asks for the
  notification permission; the paste starts whether or not it is granted.
- Cancel stops between items and inside a big file: what was already pasted stays, the item cut short leaves nothing
  behind (no ".part", and a file being replaced is brought back from the trash). A message gives "n of total done".
  After a cut, the clipboard is spent either way.
- A killed process resumes the paste at the first unfinished item (progress is stored in the app's private files).
