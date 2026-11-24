---
name: release
description: Publish a new signed APK of Zettai Explorer as a GitHub release. Runs release.ps1 (tag, build, signature check, push, gh release). Use when the user types /release <version>, or asks to publish, ship or release a new version on GitHub.
argument-hint: <version, e.g. 1.1>
---

# Release Zettai Explorer on GitHub

The work is done by `release.ps1` at the project root; this skill runs it in two phases and keeps the user in control of
the push. The app version comes from the Git tag (`docs/DECISIONS.md`, "App version taken from Git"): never edit
`versionCode` / `versionName` by hand.

## Steps

1. **Version**: take it from the argument (`1.1`, `1.2.3`, no leading `v`). If missing or invalid, look at the latest tag
   (`git describe --tags --abbrev=0 --match "v*"`) and the commits since, then ask the developer which version through
   `AskUserQuestion` (recommend a patch / minor bump with a one-line reason).
2. **Check phase** (nothing is pushed, the temporary tag is removed):
   `powershell -NoProfile -File .\release.ps1 -Version <version>`
   - On `ERROR:` read the message and fix the cause if it is ours (uncommitted tracked files → offer to commit; behind
     origin → offer to pull). Do not work around a check: a missing `keystore.properties`, a debug-signed APK or a version
     mismatch must be reported, never bypassed.
3. **Show** the result in French: version, APK size, signature verdict, the release notes (commits since the last tag).
4. **Ask for confirmation** (`AskUserQuestion`: publish now / not yet). The push and the release are outward-facing and
   cannot be taken back cleanly (a pushed tag, a published APK). Never publish without a yes in this conversation.
5. **Publish phase**: `powershell -NoProfile -File .\release.ps1 -Version <version> -Publish`, then give the release URL
   printed by `gh`.
6. If the publish fails after the push, the tag is already on the remote: say so and finish the release with
   `gh release create v<version> app\build\outputs\apk\release\zettai-explorer-<version>.apk --title v<version>` rather than
   re-running the script.

## Rules

- Never print, copy or commit `keystore.properties` or `release.jks`. Never put the signing passwords or the key's path
  in docs, notes or commit messages.
- No Claude attribution in the release notes or commit messages.
- The checks at the top of `release.ps1` are the safety net (clean tree, master, tag not used, up to date with origin):
  do not remove them to make a run pass.
- If the commits since the last tag changed behavior, check that `docs/SPEC.md` was updated; mention it if not.
- After a release, report the version, the URL and that the APK installs only after uninstalling a build signed with
  another key (export the data first: Settings → Data → Export my data).
