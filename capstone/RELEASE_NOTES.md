# Garden Registry 1.0.0

Desktop app for a garden community: members, the trees they plant and every watering.
Java 25 + JavaFX + SQLite (JDBC).

## Install
1. Download `Garden Registry-1.0.0.exe` below and run it. No administrator rights and no Java needed. The installer is not code-signed: if SmartScreen warns, choose More info → Run anyway; Smart App Control on Windows 11 may block it completely.
2. Start **Garden Registry** from the Start menu or the desktop shortcut.
3. On the first start, create your account. The database is kept in `%USERPROFILE%\.garden-registry\garden.db`.

Uninstall: Settings → Apps → Installed apps → Garden Registry → Uninstall (the data folder stays).

## What it can do
- Account with salted PBKDF2 password hash, lockout for 30 seconds after 5 wrong passwords, logout.
- Member emails and tree locations encrypted with AES-256-GCM; the key comes from your password and stays in memory.
- Members, trees and waterings: add, list, edit, delete; search; dashboard; watering report with CSV export.
- Database → Back up / Restore from backup.

Full guide: [user guide (PDF)](https://github.com/edomamutov6-lab/tree-community/blob/main/capstone/docs/UserGuide.pdf) and [README](https://github.com/edomamutov6-lab/tree-community/blob/main/capstone/README.md).
