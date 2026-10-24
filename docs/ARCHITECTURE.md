# Architecture — code map
Updated whenever a structural element is added, moved or removed. Principles live in CLAUDE.md.
Status: first slice implemented (explorer); other parts planned.

## Layout (single module `app`, package `com.sonson.gallery`)
- `MainActivity` — single Activity: edge-to-edge, theme, `PermissionGate`, creates `BrowserViewModel` via a factory,
  hosts `AppRoot`.
- `AppContainer` / `GalleryApp` — manual dependency container (no DI framework) held by the `Application`; `GalleryApp`
  also provides the shared Coil `ImageLoader` (animated GIF/WebP decoder, video-frame decoder).
- `ui/AppRoot` — Navigation 3: `Screen` keys (`Browser`, `ImageViewer(path)`) on a plain `mutableStateListOf` back
  stack (not saved across process death), `NavDisplay` + `entryProvider`.
- `ui/viewer/image/` — `ImageViewerScreen` (pager over the folder's images/GIFs, stateless: list comes from the
  explorer's state) and `ZoomableImage` (pinch/double-tap zoom, pan only while zoomed).
- `domain/` — pure Kotlin: `FileEntry`, `FileType`, `fileTypeOf` (by extension), `SortKey`/`SortOrder`/`sortedWith`
  (folders first, name tie-break).
- `data/files/FileSource` — read-only listing (`java.io.File`) on an injected dispatcher; returns `ListResult`
  (`Success`, `NotADirectory`, `Unreadable`). Hidden = dot-prefixed.
- `ui/browser/` — `BrowserViewModel` (`BrowserState` + `Listing` sealed: Loading/Empty/NotADirectory/Unreadable/Content),
  `BrowserScreen` (stateful) + `BrowserContent` (stateless, previewed).
- `ui/permission/PermissionGate` — all-files access check (`Environment.isExternalStorageManager`), re-checked on resume.
- `ui/theme/` — `GalleryTheme`, `UiStyle` (row height, padding, badge size/corner) + `LocalUiStyle`, `SoberStyle`.
- Planned, not yet created: `FileOperations`, `TrashStore`, `work/` (WorkManager), `ui/viewer/{video,pdf}`,
  `ui/settings`, `data/settings`.

## Data flow
disk → `FileSource` → `BrowserViewModel` (`StateFlow<BrowserState>`) → `BrowserScreen` → events (open, up, sort,
toggle hidden, retry) → `BrowserViewModel` → reload.

## Navigation
Back stack: `Browser` then optionally `ImageViewer(path)`. In the browser, back goes to the parent folder
(`BackHandler`) until the storage root, then leaves the app. In the viewer, back pops to the browser, which keeps its
folder, sort and listing because `BrowserViewModel` lives above the stack. Checked on an emulator: back from the
viewer returns to the same folder.

## Conventions
Screen = stateful `XxxScreen` + stateless `XxxContent`; sealed UI state; dispatchers injected; files < ~400 lines;
screens read sizes from `LocalUiStyle`, colours from `MaterialTheme`.
