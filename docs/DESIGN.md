# Design

## Choix du skill design-ui
- Date: 2026-10-24 · mode: init (called from project-kickoff) · direction: sur-mesure, base Material 3 for behaviour
  only (native conventions win for mechanics) · method: `impeccable` (application/tool).
- Users: the developer alone, expert, daily use, one-handed phone use and tablet.
- Main tasks: (1) browse folders then move/sort files in bulk — very frequent; (2) preview media/PDF and swipe through
  siblings — frequent; (3) find/open a specific file — frequent. Platforms: Android phone + tablet.
- Tone: sober, efficient, dense but readable. Anti-objectives: ads/gamified look, AI-generic gradients, bouncing
  animations, emoji icons, decoration that slows scanning.
- Constraints: fr + en (long labels), light/dark/auto, no brand imposed, big folders (performance).
- Flexibility requirement: UI must support several styles later (style 2 media-centred, style 3 colourful) through
  `UiStyle` (tokens + `LayoutProfile`), without changing screen structure.
- Starting tokens (to refine and contrast-check at the first UI slice): neutral surfaces, ONE accent colour with
  on-accent text ≥ 4.5:1, type scale from system font with tabular figures for sizes, spacing 4/8/12/16/24 dp,
  corner radii 4/8/12 dp, motion 150–250 ms ease-out, reduced motion respected.
- Aesthetic risk assumed: very compact list density with large thumbnails only in media folders; guard-rail: row
  height ≥ 48 dp and font scale 200 % tested.
- Direction change log: (none)

## Directions rejected
- Media-centred minimal and colourful playful: kept as later styles, not v1.
- Technical pro tool (path-heavy, dual pane everywhere): too dense for phone.

## Evidence & references
No dedicated UX research pass was run (T1). Based on Material 3 / Android adaptive-layout guidance and design-ui rules
(Fitts, Hick, 48 dp targets). To enrich if a style is made more ambitious.

## Patterns
- Explorer: breadcrumb + list/grid toggle; multi-select by long press; bottom action bar (move, copy, delete, rename,
  share); destructive actions undoable via snackbar; tablet two panes.
- States for every screen: loading, empty, error, content.
