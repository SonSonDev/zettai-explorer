# F5 — Swappable UI styles

Part of the product specification (`docs/SPEC.md` lists every feature and links here).

Status: `done` for three themes (Ma, Ink, Sober)

- Three themes (**Ink** is described at the end of this list), chosen in the Settings page ("Appearance" section), applied at once and kept across launches (DataStore): **Ma** (default), the
  minimalist one, and **Sober**, the earlier plainer one. Light or dark follows the phone. A theme sets the colours (light and dark),
  the type scale, the corner radii and a few layout choices; the typeface is a separate choice: **Zen Kaku Gothic New** (default;
  a Latin subset of the open-licence font, about 57 KB, accented letters for French included) or the phone's own font.
- Ma: paper and ink (`#F7F4EE` / `#1C1B19`), one indigo accent (selection, tags, the one primary action), a dark "sumi" variant
  (`#161513` / `#ECE7DD`), corners of 2 dp, a hairline under each row, file types as small spaced capitals instead of filled tiles
  (a thin line drawing for folders; images and videos keep their thumbnail), a thin accent bar on the left of a selected row,
  rows 64 dp (Sober: 56 dp), names aligned on a column 72 dp from the left edge. Contrast: text on the background 15.7:1 (14.8
  in dark), secondary grey 5.1:1 (6.8 in dark), accent 8.4:1 (8.0 in dark), error 6.3:1 (7.9 in dark); the hairline (1.3:1) is
  decoration and never the only sign of a state.
- A row is at least as tall as its theme says and grows with the text: at a 200 % font the details line is no longer cut.
Tags show in the accent colour in the details line, and a favourite shows a small accent star at the end of its row. In the grid, the tags are a line in the accent colour under the name (cut with "..." when long) and a favourite has the star in the top right corner of its thumbnail, on a small disc of the background colour so it reads over any photo. Rows of the explorer and of the trash share one look (`styledRow`).
- Icons and differentiation (done, same day): a family of 20 thin-line icons drawn in the app (no icon library). In the Ma theme every kind
  of file is an icon in its own soft colour (ochre folders, moss images, plum videos, terracotta audio, indigo documents, teal packages, stone for the
  rest; a GIF shares the image icon), folder names are in a heavier weight, and an image or video keeps its thumbnail with the icon
  under it while it loads or if it cannot be made. The drawer, the shortcut chips, the tablet pane (with a small folder icon on
  each tree row), the overflow menu entries (Rules, Settings, Trash), the Settings page (a heading icon per section, an icon per
  action and per excluded folder) and the empty states (a large outline icon: folder, search, star, the type) carry icons. The
  selection bar shows each action as an icon over its label (Cut, Copy, Rename, Share, Favourite, Tags, Delete), the favourite icon
  filled in the accent colour when everything selected is starred, Delete in the error colour. The Sober theme keeps its tiles
  (its type icons, where used, are one neutral grey). Contrast, guarded by a test: text 4.5:1 or more, icons 3:1 or more (4.2 to 9.2
  in practice), in light and dark, also on a selected row.

- The trash's selection bar uses the same icon-over-label actions: Restore (a turning-back arrow) on the left, Delete permanently (the bin, in the error colour) on the right. The grid's tags and star checked there too, in light and dark, and at a 200 % font (the tags line is cut).
- **Ink** (added 2026-10-26): the launcher icon's colours and nothing else. Midnight ink `#1B2433` on warm paper `#F2F0EB`; dark is paper on a deep midnight ground `#121824`. Ink is the text, the icons and the one accent, so every kind of file has the same icon colour (selection is told by the tint and the bar on the left, not by a hue); square corners, medium weights, same rows as Ma (64 dp, hairlines, spaced capitals). Contrast guarded by `InkContrastTest` (text 4.5:1, icons 3:1).
- Known gaps: the "#" is gone from the selection bar (a tag icon replaces it).
