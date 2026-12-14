# Brief
- **Goal / what it does**: a file manager that is also a gallery — browse, move, organise all kinds of files (images, GIF,
  video, PDF, APK, documents) and view media/PDF in-app, and edit pictures and videos. Started as "local photo gallery", widened by the developer to
  "a kind of file browser that also does gallery".
- **Audience & what a good day looks like**: the developer only. Opens the app, browses folders, selects several files,
  moves/sorts them in a few taps, previews media and PDFs without leaving the app.
- **Ambition / tier**: T1 personal tool, solo, personal APK (not on Play).
- **Scale**: phones + tablets, `minSdk` 34 (Android 14+), up to tens of thousands of files per folder tree; long-lived
  personal tool.
- **Constraints**: all-files access (`MANAGE_EXTERNAL_STORAGE`) accepted, so no Play distribution; no network call by the app's own code; it listens for a computer on the local network only while the FTP transfer is on (see DECISIONS.md 2026-12-14) (the HTML viewer can let a page use the network, off by default, see DECISIONS.md 2026-10-26; the terminal runs what the user types with the app's rights, so such a command can reach the network, see DECISIONS.md 2026-11-14); no
  analytics; fr + en; light/dark/auto; UI must be restylable (several interface styles over time).
- **Non-goals**: cloud sync, being a client of network protocols (FTP/SMB; serving files over FTP was added on 2026-12-14), OCR, PDF text search/forms, Play release,
  Shizuku / `Android/data` access, foldable postures.
- **Phases**: 1 explorer + viewers (image/GIF/video/PDF) + trash + file operations · 2 organisation (search first, then favourites, tags, sort rules; the first stored data brings the Room database) · 3 private vault (set aside on 2026-10-26) · 4 editing. Status (2026-10-25): phases 1 and 2 done, with the Ma theme, the settings page and the media viewer; a Gallery (timeline, folders, collections) was added; phase 4 is done for pictures (crop, rotate, resize, light and colour, filters, hiding a zone, removing the location, a details panel) and for videos (trim, sound, size, speed, GIF); phase 3 (private vault) not started.

## Risks & assumptions to validate
| Assumption / risk | Impact if wrong | How to validate | Status |
|---|---|---|---|
| Half-finished move/delete loses a file | Data loss | Copy→verify→delete + unit tests on temp dirs | validated for same-volume moves and copies (tests, cancel, resume after kill -9 on an emulator); the cross-volume move is unit-tested and was run between the internal storage and a virtual SD card on an emulator |
| SD/USB volumes behave differently | Broken moves/listing | Test on emulator with secondary volume | validated on an emulator with a virtual SD card (browse, delete and restore on the card, cut across volumes, unmount and mount); a physical card or USB drive is still to try |
| Huge folders / big PDFs exhaust memory | Jank or crash | Paged listing, per-page PDF rendering, measure | type scan measured: 50,000 files in 500 folders scanned in about 4 s on an emulator (see DECISIONS.md); a 600-page, 9 MB PDF measured on a real phone (see DECISIONS.md): no leak, and by hand the reader felt very good (scripted fast swipes did show late frames); a scan on the real device is still to measure |
| Favourites, tags, rules and exclusions live only in the app database (not backed up by Android) | Lost on a reset or uninstall while the files stay | Export and import to a JSON file (F6c) | covered by the export; a restore after a real reinstall is still to try |
| Style abstraction too weak for very different skins | Rewrites later | Prototype a 2nd style after phase 1 | accepted |
| Scope (4 phases) too large for solo T1 | Never finishes | Each phase usable alone; phase 1 first | accepted |
