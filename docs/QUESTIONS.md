# Open questions
Doubtful behaviours awaiting the developer's answer. Ask, never decide silently. Remove once answered
(and record the answer in SPEC / DECISIONS).
- [ ] Delete confirmation: confirm only for folders/multi-selection, or never (undo snackbar only)? — Recommended: undo
  snackbar for files, confirmation for folders.
- [ ] Trash location and retention: `.trash/` per volume, 30 days? — Recommended: per volume, 30 days, configurable.
- [ ] Hidden files (dotfiles) shown by default? — Recommended: hidden, toggle in the toolbar.
- [ ] Cross-volume move conflicts: ask each time or auto-rename? — Recommended: ask once per operation.
- [ ] Should APK files be installable from the app, or only listed? — Recommended: open system installer via Intent.
