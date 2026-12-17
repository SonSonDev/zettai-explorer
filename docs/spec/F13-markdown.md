# F13 — Markdown viewer

Part of the product specification (`docs/SPEC.md` lists every feature and links here).

Status: `done` (2026-11-08, slice 1 of the Markdown and archives request; checks: `docs/CHECKS.md`). Archives are `planned`, see F14.
A tap on a `.md` or `.markdown` file (in the explorer, a result list, a search, the Favourites) opens it in the HTML viewer's screen, as a page rendered by the app.
- **Rendering**: CommonMark with GitHub tables and strikethrough (library `commonmark`, see DECISIONS 2026-11-08): headings, emphasis, lists, quotes, code blocks, tables, links, pictures. The page follows the phone's light or dark mode, fits a phone width (tables and code scroll sideways) and keeps the accents. Raw HTML written in the text is **shown as text**, never run, and links with an unsafe scheme (`javascript:`, `data:`...) are dropped; JavaScript is off in this view.
- **Files it refers to**: a picture or a link written relative to the file is served from **its folder and the folders below it, never from outside** (same rule as F10); a link to another `.md` of the folder opens that one rendered; an `http(s)` link opens in the browser; Back goes back through the pages followed, then closes. A web picture loads only when the network is allowed: it is the same choice as for HTML pages (the globe in the bar, and Settings "HTML pages"), off by default.
- **Plain text**: a button in the bar (`</>`, then a page icon to come back) shows the file's text as it is, in a monospace face; a file that is not UTF-8 is read as Latin-1. A file over 4 MB is shown as plain text only (it is not parsed).
- Read-only: no editing, no search inside the page, no table of contents, no tile on the home page and no shortcut chip yet (a Markdown file is found by browsing or by name).
