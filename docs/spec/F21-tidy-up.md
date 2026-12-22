# F21 — Tidy up (files by type)

Part of the product specification (`docs/SPEC.md` lists every feature and links here).

Status: `done` (2026-12-14; checks: `docs/CHECKS.md`)
"Tidy up" in the Tools fold of the overflow menu. A list of **lines**: some extensions, a folder **from** (Download by default) and a folder **to**. Each line shows how many files it would move now; a button moves them all after a confirmation that counts them by destination.
- A line takes the files lying **directly** in its source (no sub-folders), matched by extension, case ignored. Hidden files stay. Ready-made chips fill the field (Comics, PDF, Music, Videos, Images, Archives, APK) and any extension can be typed.
- An extension is taken once per source folder; "tar.gz" wins over "gz". The destination is another folder; it is chosen with the folder picker, which can create it, and is made again at run time if it went missing.
- The move is the explorer's background paste (progress, Cancel, resume); **a name already taken keeps both files**, nothing is asked or overwritten. Favourites, tags and reading places follow, as for any move. The explorer is shown again with the progress.
- **Vault locked** (2026-12-22): a line whose destination is in the vault **waits** and never holds back the others. Its row says "Waiting: vault locked"; the bottom button counts only what can move now; the confirmation lists the destinations that can run, says how many files wait for the vault, and offers "Move N" (what runs now) and "Unlock and move N+M" (unlock first, then everything). With only vault lines left, the button reads "Unlock and move M". Open vault: everything runs as before.
- A tap on a line edits it; deleting a line touches no file. Lines follow a folder renamed or moved by the app, and are part of the export and the import (F6c).
- Not doing: running on a schedule or when a file arrives, rules by name or tag (that is "Rules", F6b), sub-folders, taking files out of the vault (a line can move them into it, see F7).
