# Zettai Explorer

A file manager that is also a gallery, for Android 14+ (phones and tablets). Personal tool, distributed as an APK (not on Google Play).

## Features

- **Explorer**: browse internal storage and SD/USB volumes, list or grid, sort, search (by name or `#tag`), type shortcuts (Images, Videos, Audio, PDF, HTML, APK, Downloads), tablet two-pane layout.
- **File operations**: cut, copy, rename, share, delete to an internal trash (restorable). Copies and moves run in the background (WorkManager) and never overwrite silently.
- **Viewers**: images (zoom), GIF, video (Media3), PDF, HTML pages (WebView, network off by default).
- **Audio player**: background playback with a media notification and a mini-player.
- **Gallery**: all photos and videos by date, folder or collection, with several layouts.
- **Organisation**: favourites, tags, sort rules, excluded folders, duplicate finder, JSON export and import of the app data.
- **Editing**: pictures (crop, rotate, resize, light and colour, filters, hide a zone, remove location) and videos (trim, sound, size, speed, crop, GIF). Results are saved as copies.
- Two themes (Ma, Sober), light/dark/auto, French and English.

## Stack

Kotlin, Jetpack Compose (Material 3), Navigation 3, Media3, Room, DataStore, WorkManager, Coil. No DI framework, no analytics. Versions are in `gradle/libs.versions.toml`.

## Build

Requires JDK 21 and the Android SDK (`local.properties` points to it).

```
./gradlew assembleDebug       # debug APK
./gradlew assembleRelease     # release APK (R8)
./gradlew testDebugUnitTest   # unit tests
./gradlew lintDebug           # lint
```

Instrumented tests and installs must target an emulator (`adb -s <serial>`), never a daily phone.

## Permissions

The app asks for all-files access (`MANAGE_EXTERNAL_STORAGE`) at first launch; without it, it shows a blocked state. `INTERNET` is used only by HTML pages, and only when the user allows it in Settings. The app's own code makes no network call.

## Documentation

- `docs/BRIEF.md`: goal, scope, risks
- `docs/SPEC.md`: features and behaviour
- `docs/ARCHITECTURE.md`: code map
- `docs/DESIGN.md`: visual direction
- `docs/DECISIONS.md`: decision log
- `docs/CHECKS.md`: how each feature was verified

## Release

The app version comes from Git: `versionCode` = number of commits, `versionName` = latest `v*` tag.

```
.\release.ps1 -Version 1.0             # check and build only
.\release.ps1 -Version 1.0 -Publish    # tag, push, GitHub release
```

Needs `gh` logged in and a signing key (`keystore.properties`, never committed; back the key up). The debug build is a separate app (`.debug`) that lives next to the release. In Claude Code: `/release 1.0`.
