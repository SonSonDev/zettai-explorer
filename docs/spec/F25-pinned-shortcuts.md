# F25 — Shortcuts on the home screen

Part of the product specification (`docs/SPEC.md` lists every feature and links here).

Status: `done` (2026-12-23; checks: `docs/CHECKS.md`; choices: DECISIONS 2026-12-23)
An HTML page, a comic or a folder can be pinned to the phone's home screen as an icon of its own; a tap opens the app straight on it.
- **What can be pinned**: a page (`.html`, `.htm`, Markdown), a comic (CBZ) and a folder; nothing else (`pinTargetOf`, pure). Nothing of the vault is ever offered: its names must not show on the home screen, and a shortcut would skip the lock.
- **Where**: the explorer's selection bar, "More" → "Pin to home screen" (enabled for exactly one item that can be pinned; not in the Gallery); the globe's neighbour in the HTML viewer's bar (a house icon); the house icon in the Comics library's bar while exactly one comic is selected.
- **What happens**: the app asks the launcher (`ShortcutManagerCompat.requestPinShortcut`); the system shows its own confirmation with the name and the icon, and the launcher places it. If the launcher cannot pin shortcuts, a message says so.
- **The icon**: a dark disc with a white glyph (angle brackets for a page, an open book for a comic, a folder), drawn as an adaptive icon so every launcher shape fits. **The name**: the file name without its extension, or the folder's name.
- **A tap**: opens the app on the same link a notification uses (`AppLink.View` for a page and a comic, `AppLink.OpenFolder` for a folder), whether the app was closed or already open: the page in the HTML viewer, the comic in the reader (where it left off, as usual), the folder in the explorer.
- **The item is gone** (deleted, renamed, moved, card removed): a message "Not found: name", and the explorer opens on the nearest folder that still exists, when there is one (`nearestExistingFolder`). The same goes for any link to something gone (a notification, a recent).
- Pinning the same item again updates the same shortcut (one id per item). Android does not let an app remove a pinned icon: the user does it from the home screen.
- **Continue shortcut** (2026-12-23): the page or comic just opened (the moment the Recent page notes it, so never the vault) becomes the one dynamic shortcut "Continue: name" in the launcher's long press menu, replacing the one before; a picture, a PDF or anything else leaves it as it was. If that item is gone, a tap says so like any pinned shortcut. The launcher decides whether it shows (about four places, the static shortcuts of F12 first).
- Not doing: shortcuts for pictures, videos, PDF, music or other files; a list of the app's shortcuts; shortcuts that follow a renamed or moved item.
