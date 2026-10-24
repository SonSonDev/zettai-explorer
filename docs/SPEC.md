# Product specification
Source of truth for scope and behaviour. Status: `planned` · `in progress` · `done` · `dropped`.

## Overview
Gallery is a file manager + media gallery for Android 14+ (phone and tablet). Home is a folder explorer; media
folders also offer a thumbnail grid. Files open in built-in viewers.

## Out of scope (v1)
Cloud/network storage, image editing, OCR, PDF text search/forms, Play release, Shizuku, foldable postures.

## Screens and navigation
- **Explorer** (home): storage roots (internal, SD/USB), type shortcuts (Images, Videos, PDF, APK, Downloads),
  breadcrumb, list/grid toggle, sort. Tablet: two panes (tree/folder + content).
- **Viewer**: image (zoom, swipe between siblings), GIF (animated), video (Media3), PDF (page by page).
- **Settings**: theme (light/dark/auto), style, language, trash retention.
- **Permission gate**: explains and requests all-files access; clear blocked state if refused.

## F1 — Folder explorer
Status: `in progress` (list view, thumbnails for images/GIF/video, sort, hidden toggle, back to parent: done;
grid view, type shortcuts, breadcrumb taps: planned. Checked by hand on an API 36 emulator in light and dark:
permission gate, root listing, open folder, back, hidden file filtered, image thumbnails. Not checked: video and
GIF thumbnails, tablet layout)
- Browse any folder of shared storage; list or grid; sort by name/date/size/type (choosing the active key again flips
  the direction; folders always first); hidden files (dot-prefixed) toggle, off by default.
- Permission gate: explains all-files access and opens the system settings screen; re-checked on resume.
- States: loading, empty folder, error (unreadable), content.
## F2 — Selection and file operations
Status: `planned`
- Long-press selects; bottom action bar: move, copy, delete, rename, share. Target ≤ 4 actions to move a file.
- Conflicts: ask or auto-rename, never overwrite silently. Long operations run in WorkManager with progress.
- Cross-volume move = copy, verify, then delete source.
## F3 — Internal trash
Status: `planned`
- Delete moves to `.trash/` with undo (snackbar); restore; empty trash; retention configurable.
## F4 — Viewers (image, GIF, video, PDF)
Status: `in progress` (image/GIF viewer: opens from the list, swipe between the folder's images in list order, back
returns to the same folder, tap shows or hides the top bar with name and "n / m". Double-tap and pinch zoom are
implemented but NOT verified (the emulator test could not produce a real double-tap or pinch). GIF animation not
checked. Video playback (Media3) and PDF: planned; tapping a video or PDF does nothing yet)
- Image/GIF/video: swipe between siblings in the folder. PDF via `PdfRenderer`: paged rendering, no search/forms.
- APK and other types: shown with type icon; APK opens the system installer via Intent; others via Intent.
## F5 — Swappable UI styles
Status: `planned`
- Style 1 "sober and efficient" ships first; "media-centred" and "colourful" later without rewriting screens.
## F6 — Organisation (phase 2): favourites, tags, sort rules, global search
Status: `planned`
## F7 — Private vault (phase 3)
Status: `planned`
## F8 — Editing (phase 4)
Status: `planned`

## Idea backlog (not committed)
Duplicate finder, storage clean-up (large files, old APKs, screenshots), zip archives, recents, rule-based auto-sort.

## Open questions
See `docs/QUESTIONS.md`.
