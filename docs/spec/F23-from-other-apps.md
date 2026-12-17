# F23 — From other apps (open with, share)

Part of the product specification (`docs/SPEC.md` lists every feature and links here).

Status: `done` (2026-12-17): "Open with" and "Share to the app".

## Open with (`done`)
The app offers itself to the system for **pictures, PDF, comics (`.cbz`), archives (zip, 7z, tar, gz, bz2, xz) and Markdown** opened from another app (a mail attachment, a browser download, another file manager). Videos, audio, HTML and plain text are not offered: they stay with the apps that already own them.
- The system hands over a link. When it points at a real file of the shared storage (a `file:` link, a document of the external storage provider, a MediaStore or Downloads entry that knows its path) the file is **opened where it lies**, so nothing is copied and what is done to it (a page removed, an archive extracted next to it) concerns the real file.
- Any other link (a mail attachment, a provider that gives only a stream) is **copied into the app's cache** (`cache/incoming/view-…/name`, the name made safe: no folder, no control character, no leading dot, at most 120 bytes, an extension added from the type when it has none) and opened from there. Such a copy is read-only in spirit: removing pages from a comic is not offered on it. The cache is emptied of anything a day old at each launch.
- A path is accepted only if it lies in a mounted shared storage (`/storage/…`, `/sdcard/…`, no `..`): a link cannot point the viewers at the app's own private files.
- The file opens in the viewer of its type, on its own (a picture does not swipe through its folder; a comic has no "next comic"). Back returns to where the app was, or leaves it if it was started by the link. When the app is already open the file is shown over what was on screen.
- A link that cannot be read says "This file could not be read."; a file with no viewer says "This file cannot be opened here."

## Share to the app (`done`)
"Share → Zettai Explorer" from another app, one file or several (any type).
- The files are first **read into the app's cache** (a share link is good only while the app is open), with a "Reading the files… 2 / 5" page. A file that cannot be read is skipped and the page says how many; if none can be read the page says so.
- The "Receive" page lists what arrived (name, size) and offers **Choose a folder…** (the folder picker, with "+" to make one) and **Into the vault…** (same destination choice as moving into the vault from the explorer; asks for the unlock first).
- A folder: the explorer opens on it and the files are **moved in from the cache by the explorer's own background move** (clash questions, progress banner, cancel), so nothing is overwritten silently.
- Back before choosing leaves the page and deletes the cache copies. Text-only shares (no file) say "Nothing to receive".
