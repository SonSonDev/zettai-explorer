# CLAUDE.md — Zettai Explorer (Android, Kotlin)

## Context
- Developer: experienced web front-end (Vue, TypeScript), new to Android and Kotlin. When introducing an Android-specific
  concept (Activity, lifecycle, recomposition, intent, scoped storage…), explain it in one or two lines with a web
  analogy when useful.
- Talk to the developer in **French**. Code, identifiers, comments, docs and commit messages in **English**.
- Target: Android phones + tablets, personal APK (not on Google Play). `minSdk` 34. Test device is also a daily phone: see *Safety*.
- Tier: **T1** personal tool (see `docs/archive/DECISIONS-2026.md`, entry "Tier T1, minSdk 34, phone + tablet").

## Stack (checked 2026-10-24, versions re-checked 2026-12-17 on Google Maven and Maven Central, see DECISIONS.md — re-check online before upgrading or adding anything)
- Kotlin 2.5.0, AGP 9.5.3 (updated 2026-12-17, versions checked that day; Gradle 9.9.1 since 2026-11-15; the Gradle daemon is pinned to JetBrains JDK 25 by `gradle/gradle-daemon-jvm.properties`), Gradle Kotlin DSL, versions in `gradle/libs.versions.toml`.
- Jetpack Compose (BOM 2026.12.00 = Compose UI 1.13, `compileSdk` 37.2 since 2026-12-17; material3 version resolved by the BOM), Material 3 as theme base,
  `material-icons-core`, single `Activity`, Lifecycle 2.11.1, `ViewModel` + `StateFlow`, Navigation 3 (1.2.2, saved
  `rememberNavBackStack` of `@Serializable` keys), Coil 3.7.0 (compose, gif, video), Media3 1.11.1 (`exoplayer`, `ui-compose`; `@UnstableApi` opt-in
  limited to the video screen and the playback package).
- WorkManager 2.12.0 (background copy/move, added 2026-10-24, version checked that day).
- Media3 Session 1.11.1 (`media3-session`, audio player service and media notification; added 2026-10-26, version checked that day; Apache-2.0).
- jaudiotagger-kt 1.0.1 (`io.github.darkstar085:jaudiotagger-kt`, writes audio tags; Maven Central, LGPL-2.1; a young Kotlin port of jaudiotagger 3.0.2, so used only behind `AudioTagEditor` and on a working copy; added 2026-10-31, version checked that day).
- Media3 Transformer 1.11.1 (`media3-transformer`, video editor export; added 2026-10-25, version checked that day; Apache-2.0).
- Room 3.0.3 (`androidx.room3`, KSP 2.3.16, sqlite-bundled 2.7.1; added 2026-10-25 with favourites; versions checked that day).
- kotlinx.serialization 1.13.0 (JSON, with its compiler plugin at the Kotlin version; added 2026-10-25 for the data export and import; versions checked that day).
- DataStore Preferences 1.3.0 (settings; added 2026-10-25, version checked that day). Bundled font: Zen Kaku Gothic New, Latin subset, OFL
  (`res/font`, licence in `docs/licenses`). `PdfRenderer` is a platform API.
- `androidx.webkit` 1.18.0 (`WebViewAssetLoader` for the HTML viewer; Google, Apache-2.0; added 2026-10-26, version checked that day: latest stable, released 2026-10-21).
- commonmark-java 0.33.0 (`org.commonmark:commonmark` + `commonmark-ext-gfm-tables` and `-gfm-strikethrough`; renders `.md` files in the Markdown viewer; BSD-2-Clause; added 2026-11-08, version checked that day).
- Apache Commons Compress 1.28.0 (`org.apache.commons:commons-compress`, reads 7z, tar and gz/bz2/xz archives; Apache-2.0) and XZ for Java 1.13 (`org.tukaani:xz`, 0BSD, needed for 7z and xz); added 2026-11-15, versions checked that day on Maven Central.
- Apache FtpServer 1.2.1 (`org.apache.ftpserver:ftpserver-core`, the FTP transfer; Apache-2.0) with `org.apache.mina:mina-core` forced to 2.2.10 (the 2.2.4 it asks for has critical flaws); brings `slf4j-api` 1.7.36 (MIT). Added 2026-12-14, versions checked that day on Maven Central.
- No analytics, no DI framework (manual `AppContainer`). The `INTERNET` permission serves the pages of the HTML viewer (blocked unless the user allows it in Settings) and, since the terminal (2026-11-14), the commands the user types there; the app's own code makes no network call (the FTP transfer, since 2026-12-14, only answers on the local network while the user has started it).
- **Library policy**: anything not listed needs approval. Before adding: latest stable version, maintenance, publisher,
  licence; prefer AndroidX / Kotlin / Google; no new Maven repository; say what was added and why; log it in
  `DECISIONS.md`.
- **Version freshness**: at the start of a session touching dependencies and at each milestone, compare against current
  stable releases and report what is behind. Never claim "verified" without checking online that session.

## Project documentation
- @docs/BRIEF.md — goal, ambition, scale, constraints (the why)
- @docs/SPEC.md — scope, screens and the table of features with their status; **the detail of each feature is in `docs/spec/<feature>.md`** (not imported: read the file of the feature you touch)
- `docs/ARCHITECTURE.md` — code map and data flows (read when touching structure)
- `docs/DESIGN.md` — visual direction, tokens, UX rules (read for any UI work; use the `design-ui` skill in apply mode)
- `docs/DECISIONS.md` — decision log, newest first
- `docs/CHECKS.md` — how each feature was checked and what was not (moved out of the SPEC; not imported, read it when a feature is touched)
- `docs/QUESTIONS.md` — doubtful behaviours awaiting the developer's answer
- **Docs are always in sync with the code, without being asked, in the same change:**
  behaviour → the feature's file in `docs/spec/` (and its row in SPEC when the status changes) · structure → ARCHITECTURE · any technical/product choice (even in discussion) → DECISIONS.
  End each task by stating which docs were updated (or none). If doc and code disagree, say so.
- Context budget: only BRIEF and SPEC are `@`-imported; each doc < ~400 lines; archive old decisions to `docs/archive/`.

## Architecture rules
- **UI**: dumb Composables (state in, events out). One `ViewModel` per screen exposing an immutable `UiState`
  (sealed interface, exhaustive `when`), collected with `collectAsStateWithLifecycle`. Each screen = stateful `XxxScreen`
  + stateless `XxxContent` (for `@Preview`).
- **Data**: repositories / sources are the single source of truth; the file system is the truth for files (no mirror
  database in phase 1). `FileOperations` is the only code that mutates files.
- Package by feature (`ui/<feature>`, `data/<area>`, `domain`). Split files around ~400 lines.
- No business logic in Composables, `Activity`, `Service`, `Receiver`. Navigation passes ids (encoded paths), not objects.
- No `!!`, no `GlobalScope`, no static mutable state. Never block the main thread (file I/O included); inject dispatchers.
- Work that outlives the screen (copy, move, big deletes) runs in WorkManager with a progress notification.
- **File mutations**: copy → verify → delete source for cross-volume moves; delete = ask first, then move to the internal trash (restorable from the Trash screen; no undo banner);
  never overwrite silently (conflict policy asked or auto-renamed). Errors are modelled (sealed results), never swallowed.
- **Swappable styles**: screens read a `UiStyle` (tokens + `LayoutProfile`) from the theme; no hard-coded colours,
  sizes, shapes or densities in screens.

## UX & design rules
- Priority order: usage efficiency, accessibility, style. See `docs/DESIGN.md`.
- Edge-to-edge with insets, predictive back, light/dark/auto, system font scale, window-size-class layouts (phone
  + tablet; tablet = two panes).
- Every screen handles loading, empty, error and content states. Touch targets ≥ 48 dp; contrast ≥ WCAG AA;
  content descriptions on icons/thumbnails; destructive actions small, away from frequent ones, always asked first (a delete goes to the trash and can be restored from there).
- Strings in `strings.xml` (fr default + en), placeholders and plurals, no concatenation. Locale-aware dates/sizes.
- Tokens live in `ui/theme`. Every screen has at least one `@Preview` (light + dark).
- Permissions: minimum, in context, explained first. `MANAGE_EXTERNAL_STORAGE` is requested at first launch with an
  explanation; without it the app shows a clear blocked state.

## Quality gates (a task is not done until these pass; say which were run)
- `./gradlew testDebugUnitTest` and `./gradlew lintDebug` green; lint `NewApi` is an error.
- New logic ships with unit tests (JUnit, kotlinx-coroutines-test, fakes over mocks, temp directories for file tests).
  Bug fixes start with a failing test. Room schema changes (phase 2+) come with a migration and a migration test.
- Release: R8 minify + shrink on, keep rules documented, release variant smoke-tested on an emulator.
- Performance: lazy lists with stable keys, paginated loading, thumbnails off the main thread; measure before
  optimizing and record in `DECISIONS.md`.

## Data safety & security
- **User files are precious**: never lose or half-move a file; verify before deleting a source; trash before delete.
- No secrets, `local.properties`, keystores in Git. Nothing sensitive in logs or notifications.
- Vault (phase 3): Android Keystore encryption + encrypted export; warn that phone loss loses the content otherwise.

## Safety (device & environment)
- **Never run instrumented tests or install/uninstall tasks on the developer's phone.** Use an emulator with explicit
  `adb -s <serial>`; ask before touching the phone. File-operation tests run on temp dirs or an emulator, never on real
  user folders.
- Before installing over an existing install: ask for a data export first; raise `versionCode` on every install.
- Destructive or hard-to-reverse actions (delete data, force-push, reset, uninstall) are confirmed first.

## Working agreement
- Ask when it is the developer's call (product behaviour, scope, new dependency, tier change); decide and say so when
  there is a conventional answer. Give a recommendation, not a survey.
- Small reviewable steps; one logical change per commit, imperative English message; commit only when asked.
- Check whether the platform or an approved library already does it before building.
- Milestone check (each release or ~20 commits): stale deps, dead code, files > 400 lines, docs size, untested logic,
  TODOs — report briefly, don't refactor unasked (`/project-checkpoint`).
- Prefer deleting code to commenting it out. Comments explain *why*.

## Commands (Windows: `gradlew.bat`)
- Build debug: `./gradlew assembleDebug` · release (R8): `./gradlew assembleRelease`
- Unit tests: `./gradlew testDebugUnitTest` · Lint: `./gradlew lintDebug`
- Release on GitHub: `/release <version>` (runs `release.ps1`; version = Git tag, `versionCode` = commit count; signed with the key of `keystore.properties`, never committed; asks before the push). The debug build is a separate app (`com.sonson.zettaiexplorer.debug`, "Zettai Explorer Dev").
- Instrumented tests (emulator only!): `./gradlew assembleDebug assembleDebugAndroidTest`, then
  `adb -s <emulator-serial> install -r -t …` and `adb -s <emulator-serial> shell am instrument -w <test-package>/androidx.test.runner.AndroidJUnitRunner`
