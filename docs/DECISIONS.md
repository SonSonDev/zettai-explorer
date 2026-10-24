# Decision log
One entry per decision, newest first. A decision is only changed by a new entry that supersedes it.
Not logged: visual tweaks, tuning values, reverted trials.

## 2026-10-24 — Thumbnails and image viewer: Coil, Navigation 3, viewer fed by the explorer
- Decision: add Coil 3.6.3 (`coil-compose`, `coil-gif`, `coil-video`) and Navigation 3 1.2.0 (`runtime`, `ui`).
  The image viewer takes its list from the explorer's already loaded listing (images and GIFs, same sort) and the
  tapped path; it has no ViewModel of its own. The back stack is a plain `mutableStateListOf<Screen>`.
- Why: Coil is the CLAUDE.md default for images and the only one needing GIF/video-frame extensions; reusing the
  listing avoids a second ViewModel and keeps ordering consistent. Sources: coil-kt.github.io docs (3.6.3), AndroidX
  stable channel (Navigation3 1.2.0), checked 2026-10-24.
- Alternatives rejected: `rememberNavBackStack` with serializable keys (needs the serialization plugin and library;
  surviving process death is not worth it yet); `lifecycle-viewmodel-navigation3` (version not verified, not needed
  without per-screen ViewModels); a separate viewer ViewModel listing the folder again.
- Consequence: after process death the app reopens on the browser, not the viewer. Opening a viewer needs the browser
  listing to be loaded; if it empties (e.g. refresh), the viewer closes itself.
- Not verified: pinch and double-tap zoom, GIF animation, video thumbnails.

## 2026-10-24 — First slice: dependencies kept minimal
- Decision: the first slice (permission gate + folder explorer) uses only Compose BOM 2026.09.00, activity-compose,
  lifecycle, core-ktx and `material-icons-core` (first-party, BOM-managed, for the back and options icons). AGP is
  9.4.1 (the 9.4.0 first recorded was the page's example; 9.4.1 builds with Gradle 9.6.0 and JDK 21). Navigation 3,
  Coil, Media3, Room, DataStore are added when a feature needs them.
- Why: no empty layers "for later"; each addition justified by a feature.
- Hidden files = name starts with a dot (not `File.isHidden`) so behaviour is the same on Android and in host unit tests.
- Alternatives rejected: `material-icons-extended` (large, not needed yet); drawing icons by hand.

## 2026-10-24 — Product scope: file manager + gallery, phased
- Decision: widen "local photo gallery" to a file manager that is also a gallery. Phases: 1 explorer + viewers + trash
  + operations · 2 organisation · 3 vault · 4 editing. Home screen built around browsing folders then moving/sorting.
- Why: developer's stated need; phases ordered by increasing data-loss risk, each usable alone.
- Alternatives rejected: MediaStore-only gallery (no APK/PDF/folders); all four features in v1 (too long, no feedback).

## 2026-10-24 — All-files access, personal APK
- Decision: `MANAGE_EXTERNAL_STORAGE`; distribution is a personal APK, Play excluded.
- Why: only way to get a real explorer with fast move/rename on all shared storage; T1 needs no store review.
- Alternatives rejected: SAF + MediaStore only (slow, no global view); Shizuku (external dependency, deferred).
- Consequence: publishing on Play would be a tier-T2 decision requiring a rework of access.

## 2026-10-24 — Tier T1, minSdk 34, phone + tablet
- Decision: T1; `minSdk` 34 (developer's devices are Android 14+); two-pane layout on tablets.
- Why: solo personal tool; dropping older APIs removes compatibility branches. Public API share data found is from
  Dec 2025 and irrelevant for a personal app.
- Alternatives rejected: T2 (no publication), minSdk 33 (no need), foldable postures (disproportionate).

## 2026-10-24 — Stack (sources: developer.android.com AndroidX stable channel, AGP notes, kotlinlang.org, Coil GitHub)
- Decision: Kotlin 2.4.21, AGP 9.4.0, Compose UI 1.12.1, Navigation 3 1.2.0, Lifecycle 2.11.0, DataStore 1.3.0,
  Room 2.8.5 (phase 2), Coil 3.6.3, Media3 1.11.1, WorkManager 2.12.0, `PdfRenderer`. Manual `AppContainer`.
- Why: Google/Kotlin first-party defaults; no network so no Retrofit/OkHttp; no Hilt at T1.
- Not verified: Compose BOM mapping, JDK required by AGP 9.4, what "Room3 3.0.3" changes (evaluate before phase 2).
- Alternatives rejected: Hilt (T3), third-party PDF library (PdfRenderer chosen by developer), Retrofit.

## 2026-10-24 — Built-in viewers incl. PDF; internal trash; swappable styles
- Decision: images, GIF, video, PDF rendered in-app; APK/other via Intent. Delete = internal trash with undo.
  UI driven by `UiStyle` (tokens + `LayoutProfile`), style 1 "sober and efficient" first.
- Why: gallery feel without leaving the app; irreversible deletes are unacceptable for precious files; developer wants
  several interface styles later.
- Alternatives rejected: external viewers for everything; permanent delete by default; hard-coded single theme.
- Consequence: a style changes look and density, not screen structure.

## Pending
- Decide Room 2.8 vs Room3 before phase 2.
