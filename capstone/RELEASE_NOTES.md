# Garden Registry 1.2.0

Desktop app for a garden community: members, the trees they plant and every watering.
Java 25 + JavaFX + SQLite (JDBC).

## Install
1. Download `Garden Registry-1.2.0.exe` below and run it. No administrator rights and no Java needed. The installer is not code-signed: if SmartScreen warns, choose More info → Run anyway; Smart App Control on Windows 11 may block it completely.
2. Start **Garden Registry** from the Start menu or the desktop shortcut. The second shortcut, **Garden Registry Second Account**, opens the app with a separate account (`second.db`) so the Friends tab can be tried on one computer.
3. On the first start, create your account. The database is kept in `%USERPROFILE%\.garden-registry\garden.db`.

Uninstall: Settings → Apps → Installed apps → Garden Registry → Uninstall (the data folder stays).

## What it can do
- Account with salted PBKDF2 password hash, lockout for 30 seconds after 5 wrong passwords, logout.
- Member emails and tree locations encrypted with AES-256-GCM; the key comes from your password and stays in memory.
- Members, trees and waterings: add, list, edit, delete; search; dashboard; watering report with CSV export.
- Database → Back up / Restore from backup.
- New in 1.2.0 — a fresh look: dark top bar with a lime accent, pill tabs, rounded cards, the Manrope font and new colors for charts and games. Everything works as before.
- New in 1.1.0 — **Friends** tab from the first version of the project (Tree Community): two apps on the same network join a room with a 4-digit code, chat, make a voice call and play 5 games for two (Tic-tac-toe, Rock-paper-scissors, Connect Four, Dots and Boxes, Memory). Nothing from this tab is saved. Voice needs two computers with a microphone; chat and games also work between two windows on one PC (address 127.0.0.1).

Full guide: [user guide (PDF)](https://github.com/edomamutov6-lab/tree-community/blob/main/capstone/docs/UserGuide.pdf) and [README](https://github.com/edomamutov6-lab/tree-community/blob/main/capstone/README.md).
