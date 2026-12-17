# F3 — Internal trash

Part of the product specification (`docs/SPEC.md` lists every feature and links here).

Status: `done` (checked on an API 36 emulator, release build; not checked: "Empty" through the UI (unit-tested),
folders in the trash through the UI (unit-tested), a very large trash)
- Items live in `<volume root>/.trash/<id>/<name>` with an `origin.txt`, on the volume the file came from (so trashing is
  a rename, never a copy across volumes); the trash screen lists every mounted volume and a card's items are back with
  the card; hidden because the name starts with a dot.
  Restoring never overwrites: if the original name is taken, the item comes back as "name (1).ext".
- Trash screen (overflow menu of the explorer, "Trash"): newest first, thumbnail, name, original folder, size, date
  deleted, and a note about retention. A tap selects (nothing to open there); the bottom bar offers Restore (left)
  and Delete permanently (right, red); "Empty" in the top bar. Both permanent deletions ask first and say they
  cannot be undone. Restoring reloads the explorer when the trash screen closes.
- Retention: items trashed more than 30 days ago are deleted at each app launch (30 is a constant, not a setting yet),
  and so are leftovers of an interrupted trash (a folder holding only its `origin.txt`).
