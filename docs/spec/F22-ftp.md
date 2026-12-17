# F22 — FTP transfer

Part of the product specification (`docs/SPEC.md` lists every feature and links here).

Status: `done` (2026-12-14; checks: `docs/CHECKS.md`; choices: DECISIONS 2026-12-14)
"FTP transfer" in the Tools fold of the overflow menu: the phone serves its files to a computer on the same network. The app reaches nothing by itself.
- **Off until "Start"**, with a "Read only" switch. The page takes a user (`zettai` by default; 1 to 32 plain characters, not "anonymous") and a password (6 to 64 plain characters, or empty for one made anew at each start), then shows the address (`ftp://<phone>:2121`) and both; a chosen password is stored encrypted with an Android Keystore key, hidden until "Show", and is not part of the data export. One user, no anonymous login, three wrong passwords end the connection, passive mode only.
- **What is seen**: the internal storage; with a card or USB drive, one folder per volume. The trash and the vault are out of reach.
- **Changes from the computer**: a received file is written under a hidden name and takes its own only when the transfer is reported complete; a file it replaces goes to the trash. A broken transfer leaves the file as it was. A deleted file goes to the trash; a folder is removed only when empty (a client that deletes a folder sends its files to the trash one by one). Renaming or moving never overwrites and stays on its volume.
- **Screen**: a "Keep the screen on" switch (kept across launches) holds the screen lit on every page of the app while the server runs; it does nothing once the app is left. The server goes on when the page is left, with other pages of the app used meanwhile.
- **Stops** with the button (page or notification), after 10 minutes without a command or a transfer, or when the network it was started on is left. It keeps running with the screen off and the app left, with a notification (its permission is asked at the first start). Android lets the user swipe it away: it comes back at once while the server runs.
- **Network**: Wi-Fi or wired only; refused on mobile data and behind a VPN. **FTP is not encrypted**: the page says to use it only on a trusted network.
- **Limits**: a client that cancels an upload by closing the connection cleanly cannot be told from one that finished, so a partial file can then take the name (the replaced one is in the trash). The phone's own hotspot is not supported.
- Not doing: FTPS or SFTP, choosing the port, several users, sharing a single folder.
