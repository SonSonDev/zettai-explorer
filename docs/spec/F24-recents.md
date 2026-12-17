# F24 — Recent files

Part of the product specification (`docs/SPEC.md` lists every feature and links here).

Status: `done` (2026-12-17; checks: `docs/CHECKS.md`; choices: DECISIONS 2026-12-17)
A **"Recent" tile** in the home page's Libraries section (and in the drawer and the tablet pane, like any home entry, so it can be hidden or moved in Settings → Home) opens the page of the files opened lately.
- **What is noted**: a file shown by one of the viewers (picture, GIF, video, PDF, comic, text, HTML or Markdown page, archive), when its viewer opens: from the explorer, the Gallery, the Comics library, a link from another app or this page. Only the file opened is noted, not the ones swiped to in the media viewer. Songs, APKs and unknown types are not. **Nothing from the vault is ever noted.** Opening a file again moves it to the top; the latest 200 are kept.
- **The page**: the files under "Today", "Yesterday", "This week" (the last 7 calendar days) and "Earlier", newest first, each with its badge or thumbnail, folder name and time (or date). A tap opens the file in its viewer. Filter chips: All, Images, Videos, PDF, Comics, Documents (text, pages and archives). "Clear" (asks first) empties the list; the files are not touched.
- **Gone files**: a file that no longer exists is left out of the page and the count, and forgotten. A file the app renames or moves is followed.
- **The tile** shows the number of files in the list.
- **Stored** in the app's database (table `recent_file`, version 10) and **not part of the data export**.
- Not doing: a "Resume" card, a note of the page or the position in the file (the comic reader and the video player keep their own), recording from the audio player.
