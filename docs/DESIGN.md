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
- Direction change log:
  - 2026-10-25 · mode: init again (developer asked for a minimalist, elegant interface inspired by Japanese design, with
    switchable themes) · direction: catalogue style `minimal-ma-japon`, method `impeccable`. The sober style stays as the second
    theme. Style 2 "media-centred" and style 3 "colourful" are no longer planned for now.
  - Chosen on mock-ups (2026-10-25): theme **Ma** = light "paper" variant A (gothic sans, indigo accent) + dark "sumi" variant C
    (same shapes, lightened indigo). The mincho/vermilion variant B was not retained.
  - Ma tokens (to contrast-check at build): paper `#F7F4EE`, ink `#1C1B19`, stone `#6B6760`, line `#DDD8CE`, accent indigo `#2E4A62`
    (selection tint `#EFEBE2`); dark: ground `#161513`, ink `#ECE7DD`, stone `#A39E94`, line `#2A2825`, accent `#8FB0CC`. Gothic sans
    (Zen Kaku Gothic New in the mock-up), 3 or 4 type sizes, corners 2 dp, hairline rules instead of fills, one accent only
    (selection, tags, the one primary action), thin-stroke icons, 150-250 ms fades.
  - Layout: names aligned on a column 72 dp from the left edge, file types as small spaced capitals (PDF, JPG) instead of filled
    tiles (superseded the same day: a family of thin-line icons, one soft colour per kind of file, see SPEC F5), rows 64 dp (to test against the 56 dp of the sober style), Delete alone on the right in a muted red.
  - Guard-rails: space comes from margins, never from pushing a frequent action out of view; secondary grey >= 4.5:1; font scale
    200 % tested.

## Directions rejected
- Media-centred minimal and colourful playful: kept as later styles, not v1.
- Technical pro tool (path-heavy, dual pane everywhere): too dense for phone.

## Evidence & references
No dedicated UX research pass was run (T1). Based on Material 3 / Android adaptive-layout guidance and design-ui rules
(Fitts, Hick, 48 dp targets). To enrich if a style is made more ambitious.

## Patterns
- Motion: `Motion` holds the durations. Opening or closing a screen takes 150 ms in (a slide of an eighth of the width plus a fade, ease-out)
  and 90 ms out; before 2026-10-25 it used the library's default (about 300 ms or more). Nothing else is animated by the app.
- Icons: one family of thin-line drawings (`Glyphs`), tinted per kind of file in the Ma theme (text neutral), an icon over its label for the
  actions of the selection bar. An icon next to a label is decorative; an icon alone has a content description.
- Rows are a minimum height that grows with the text (never a fixed height): a 200 % font must not cut a line.
- Explorer: breadcrumb + list/grid toggle; multi-select by long press; bottom action bar (move, copy, delete, rename,
  share); destructive actions ask first and go to the trash (no undo banner: the developer found it in the way); tablet two panes.
- Image editor: the picture on black (like the viewers) inside a margin, a crop frame with thirds and four heavy corner handles; the tools
  (Crop, Size) as icon-over-label tabs, one primary action ("Save a copy"), the riskier one ("Replace the original") small and a text button;
  undo, redo and hold-to-compare in the top bar; a full-row switch ("Remove the location") above the save buttons only when it applies; five tool tabs (Crop, Size, Light, Filters, Hide); the Hide tool draws on the picture itself (a dark-edged white outline while dragging) with two style chips and one line of help; sliders show their value at the right and one Reset; filters are plain chips, the picture is the preview. Never put a drag handle against the screen edge (Back gesture).
- Video editor (a Crop chip beside Video and GIF: the image editor's frame and aspect chips over the video's picture; speed: a row of six chips under the range, its label "Speed" in front, scrolling sideways on a narrow screen): the picture on black with a large play disc, a preview bar (play or pause, progress, elapsed over length) above the range, then a range with two handles inside a 32 dp side margin, the kept length in the accent colour between the two times, a full-row switch for the sound, size chips like the image editor's, and the same two save actions (a copy is the big one, replacing the original small and apart).
- GIF mode of the video editor: Video | GIF chips above the trim range; rate and size chips, the result in pixels and pictures (the error colour when the part is too long) and a single "Create the GIF" button (no "replace" action: a GIF never takes a video's place).
- Audio player: the picture takes the room that is left and the title, seek bar and controls are anchored at the bottom (thumb zone), as in the common music players; one primary action, play or pause, as a filled disc of the accent colour; landscape = picture left, controls right; a short window or a big font scrolls.
- Home: titled sections of bordered tiles: a coloured badge, the count in large figures, the name, one line of detail (weight, or a gauge and the room left), inside a thin frame with no fill and no background picture (minimal and elegant stay the rule); ordinary tiles three across on a phone, the storage tiles one and a half times as wide; every entry of a list that can be reordered has a handle, a switch and "move up / move down" actions for screen readers, and the same list feeds the home, the drawer and the tablet pane.
- Sorting: a button in the top bar opens a panel that stays open (keys as chips, direction as a segmented pair, a check on each chosen one); a control that is used again and again must not close after each tap.
- Menus: an overflow menu is short when closed (frequent action first, then folds that open in place under their title, then the rarely used app entries after a rule); a fold is an accordion, never a second page, one open at a time, closed again at each opening; no third level. Entries of a fold are indented, title rows keep a blank icon slot so text lines up, and the active choice of a radio group shows its direction. Seen in the explorer menu (2026-10-31).
- Buttons (decided 2026-11-12 on a mock-up and built, see DECISIONS): four roles, all 48 dp with the theme's 2 dp corners, never a pill. **Primary** = filled accent (one per screen); **secondary** = a 1 dp outline; **quiet** = accent text with a thin underline; **destructive** = an outline in the error colour (filled only for the last confirmation of a permanent deletion). The tonal button is dropped. A field with an action gets a 48 dp square button at its height. A top bar holds quiet actions only (a framed button overflows it). Built in `ui/theme/Buttons.kt`; the buttons of the dialogs follow with the modal kit.
- Modals (decided and built 2026-11-12, see DECISIONS; the folder picker and "add to a collection" are bottom sheets, tags a panel on the right since 2026-12-14, "manage a collection" a full-screen page, the name-clash, delete, rename and similar questions centred dialogs): a **bottom sheet** for anything that holds a list (folder picker, add to a collection; tags, long and typed into, take a **right side panel** of the full height: navigation is on the left, acting on the selection on the right), a refined **centred dialog** for a short question; both share a footer with one primary action on the right and the secondary on the left, and a list row that is the explorer's own row. A modal serves one decision: anything with a field, a list and several actions is a page.
- Media viewer (redesigned 2026-11-12 after the developer disliked controls in the middle of the picture and every button on screen): the picture is alone; after a tap one bottom bar (play, seek bar, "more"), then everything else in a bottom sheet; the controls hide by themselves after 3 s of playback and a 2 dp line shows the progress; gestures (double tap, hold, vertical drag, pinch) replace buttons. Rule: a control that is used rarely is a row in a sheet, never a button over the picture.
- States for every screen: loading, empty, error, content. **No how-to text** (2026-12-19): the app does not teach gestures or other programs; an empty state states the fact ("No favourites yet.") without saying what to do. Text stays only where it tells what will happen to the user's data (trash, copies next to originals, no encryption, `rm`), what an option changes in the Settings, or what a field accepts.
