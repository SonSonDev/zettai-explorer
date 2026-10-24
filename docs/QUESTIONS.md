# Open questions
Doubtful behaviours awaiting the developer's answer. Ask, never decide silently. Remove once answered
(and record the answer in SPEC / DECISIONS).
- [ ] Trash retention is fixed at 30 days (decided by default with the trash screen, see DECISIONS.md). Make it a
  setting once a settings screen exists, or is a different duration wanted now? — Recommended: keep 30 days.
- [ ] Hidden files (dotfiles) shown by default? Currently hidden, toggle in the overflow menu. — Recommended: keep.
- [ ] Should APK files be installable from the app, or only listed? Currently tapping an APK does nothing. —
  Recommended: open the system installer via Intent.
- [ ] Delete confirmation: currently none for plain files (Undo snackbar), a dialog when a folder is selected.
  Keep, or always confirm? — Recommended: keep (decided by default, see DECISIONS.md 2026-10-24).
- [ ] "Replace" in a paste: the old file goes to the trash, but the whole paste cannot be undone as one step.
  Is an "Undo paste" needed? — Recommended: not for now.
- [ ] Rename and share from the selection bar: which first? — Recommended: rename, then share.
- [ ] The trash has no "restore to another folder" and the original folder name only (not the full path) is shown.
  Is that enough? — Recommended: yes for now.
