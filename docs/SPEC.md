# Product specification
Source of truth for scope and behaviour. Status: `planned` · `in progress` · `done` · `dropped`.

## Overview
Zettai Explorer is a file manager + media gallery for Android 14+ (phone and tablet). Home is a page of tiles leading to the explorer, the libraries and the tools; media
folders also offer a thumbnail grid. Files open in built-in viewers. A Gallery shows every photo and video by date, folder or collection (F9). Pictures and videos can be edited from the viewer (F8).

## Out of scope (v1)
Cloud storage and reaching other machines' files (FTP, SMB clients), OCR, PDF text search/forms, Play release, Shizuku, foldable postures.

## Screens and navigation
- **Home**: a page of tiles (storage, libraries, file types) and a search field, the app's first screen (F12).
- **Explorer**: the internal storage, with a switch to every mounted SD card or USB drive, type shortcuts (Images, Videos, Audio, PDF, HTML, APK, Downloads),
  breadcrumb, list/grid toggle, sort. Tablet: two panes (tree/folder + content).
- **Viewer**: image (zoom, swipe between siblings), GIF (animated), video (Media3), PDF (page by page).
- **Gallery** (F9): all photos and videos by date, by folder or by collection; opened from the drawer, the tablet pane or the shortcut chips.
- **Settings** ("Settings" in the explorer's overflow menu; since 2026-10-31 a short list of five categories, each opening its own page, Back returning to the list: **Appearance** (theme, typeface and the home page's entries), **Folders** (excluded folders and the player's folders), **Comics** (the reading defaults of every comic, see F19), **HTML pages**, **Data**; each row has an icon, a title and a one-line summary). What the pages hold: the appearance (theme and typeface), whether HTML pages may use the network, the folders excluded from scans, the folders the audio player reads (see F11) and the export and import of the data (see F5, F6c, F6d). Language, trash retention and a forced light or dark mode are not settings yet.
- **HTML viewer** (F10): a tap on a `.html` or `.htm` file; the globe icon in its bar and the "HTML pages" section of Settings control the network.
- **Permission gate**: explains and requests all-files access; clear blocked state if refused.

## Features
Each feature has its own file in `docs/spec/` (the detail of what it does, its limits, what it does not do). Read the file of a feature before changing it; when a behaviour changes, change that file in the same commit. The status is the feature's own (`done`, `in progress`); how it was checked is in `docs/CHECKS.md`.

| Id | Feature | Status | File | What it covers |
|---|---|---|---|---|
| Panels | Library panels (Gallery, Music, Comics) | done | [spec/library-panels.md](spec/library-panels.md) | The side panel of Gallery, Music and Comics, the bottom section tabs, the vault switch, tags in a panel. |
| F1 | Folder explorer | in progress | [spec/F01-explorer.md](spec/F01-explorer.md) | Folder explorer: volumes, path bar, list and grid, type shortcuts, sort, new folder or file, go to path, duplicates. |
| F2 | Selection and file operations | in progress | [spec/F02-selection-operations.md](spec/F02-selection-operations.md) | Selection, cut, copy, paste in the background, rename (also several), share, delete to the trash, copy path, properties. |
| F3 | Internal trash | done | [spec/F03-trash.md](spec/F03-trash.md) | The internal trash: where items live, restore, retention. |
| F4 | Viewers (image, GIF, video, PDF) | done | [spec/F04-viewers.md](spec/F04-viewers.md) | Image, GIF, video and PDF viewers; the one media viewer, its actions sheet, gestures and resume. |
| F5 | Swappable UI styles | done | [spec/F05-styles.md](spec/F05-styles.md) | Swappable styles: the themes Ma, Ink and Sober, typefaces, icons, contrast. |
| F6 | Organisation (phase 2): search, favourites, tags, sort rules | done | [spec/F06-organisation.md](spec/F06-organisation.md) | Search, favourites, tags, sort rules, export and import of the data, Settings page and excluded folders. |
| F9 | Gallery | done | [spec/F09-gallery.md](spec/F09-gallery.md) | Gallery: timeline, folders, collections, move and copy to, layouts, date scroller. |
| F10 | HTML pages | done | [spec/F10-html.md](spec/F10-html.md) | HTML pages in a WebView: local assets only, the network off by default. |
| F13 | Markdown viewer | done | [spec/F13-markdown.md](spec/F13-markdown.md) | Markdown viewer (CommonMark), read-only. |
| F15 | Text viewer | done | [spec/F15-text.md](spec/F15-text.md) | Text viewer and editor (up to 1 MiB, safe save). |
| F16 | Terminal | done | [spec/F16-terminal.md](spec/F16-terminal.md) | Terminal: one shell line at a time, with the app's rights. |
| F17 | Storage clean-up | done | [spec/F17-cleanup.md](spec/F17-cleanup.md) | Storage clean-up: large files, APKs, screenshots. |
| F18 | Picture batch | done | [spec/F18-picture-batch.md](spec/F18-picture-batch.md) | Batch of picture copies: size, format, location removed. |
| F14 | Archives (browse, extract, zip) | done | [spec/F14-archives.md](spec/F14-archives.md) | Archives: browse, extract and zip (zip, 7z, tar, gz, bz2, xz; no rar). |
| F19 | Comic reader (CBZ) | done | [spec/F19-comic-reader.md](spec/F19-comic-reader.md) | Comic reader (CBZ): pages, double page, strip, page turn and curl, the page grid and removing pages. |
| F20 | Comic library | done | [spec/F20-comic-library.md](spec/F20-comic-library.md) | Comic library: the wall of covers, progress, namespaced tags, tags from ComicInfo.xml. |
| F21 | Tidy up (files by type) | done | [spec/F21-tidy-up.md](spec/F21-tidy-up.md) | Tidy up: move files by extension from a folder to another. |
| F24 | Recent files | done | [spec/F24-recents.md](spec/F24-recents.md) | The Recent tile and page: files opened lately by day, filter by type, clear. |
| F23 | From other apps (open with, share) | done | [spec/F23-from-other-apps.md](spec/F23-from-other-apps.md) | Open with and share to the app. |
| F25 | Shortcuts on the home screen | done | [spec/F25-pinned-shortcuts.md](spec/F25-pinned-shortcuts.md) | Pin an HTML page, a comic or a folder to the launcher; a tap opens it. |
| F22 | FTP transfer | done | [spec/F22-ftp.md](spec/F22-ftp.md) | FTP transfer: the phone serves its files to a computer on the local network. |
| F7 | Private vault (phase 3) | done | [spec/F07-vault.md](spec/F07-vault.md) | Private vault: lock, move in and out, password export, libraries, destination. |
| F8 | Editing (phase 4) | in progress | [spec/F08-editing.md](spec/F08-editing.md) | Image editor (crop, light, filters, hide, location) and video editor (trim, crop, speed, GIF, exports list). |
| F12 | Home page and folder tabs | done | [spec/F12-home-tabs.md](spec/F12-home-tabs.md) | Home page of tiles and folder tabs. |
| F11 | Audio player | done | [spec/F11-audio.md](spec/F11-audio.md) | Audio player (background, notification), music library, tag editing. |

## Idea backlog (not committed)
- **Tags from the file name** (kept for later, not needed for now, 2026-12-14): `[Group (Artist)] Title (Parody) [language]` would propose `group:`, `artist:`, `parody:` and `language:` in the tag panel.
Sorted by the developer on 2026-12-14; nothing is being built yet.
- **Code and docs health** (done 2026-12-17): `AppRoot` and this file were split (the detail of each feature is now in `docs/spec/`).
- **Check on a real phone** (agreed) what was only seen on emulators (`docs/CHECKS.md`): FTP from Windows, fingerprint and 5-minute lock of the vault, a card, a large vault.
- Turned down: an automatic backup of the app's data (the manual export stays).

## Open questions
See `docs/QUESTIONS.md`.
