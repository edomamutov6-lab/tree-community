-- Garden Registry database (SQLite). Three simple tables.
-- The app runs this file at start-up; IF NOT EXISTS means it never deletes data.
-- SQLite has no DATE type: dates are TEXT in the form yyyy-mm-dd (they sort and compare correctly).
-- SQLite does not check VARCHAR lengths, so the limits are CHECKs.

-- People who look after the trees.
CREATE TABLE IF NOT EXISTS members (
    id        INTEGER PRIMARY KEY AUTOINCREMENT,
    name      TEXT    NOT NULL CHECK (length(name) BETWEEN 1 AND 50),
    email     TEXT    NOT NULL UNIQUE CHECK (length(email) <= 100),
    joined_on TEXT    NOT NULL DEFAULT (date('now', 'localtime'))
);

-- Trees, each planted by one member.
CREATE TABLE IF NOT EXISTS trees (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    species    TEXT    NOT NULL CHECK (length(species) BETWEEN 1 AND 50),
    location   TEXT    NOT NULL CHECK (length(location) BETWEEN 1 AND 100),
    planted_on TEXT    NOT NULL,
    member_id  INTEGER NOT NULL REFERENCES members (id)
);

-- Every time a member waters a tree. Deleting a tree deletes its waterings.
CREATE TABLE IF NOT EXISTS waterings (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    tree_id    INTEGER NOT NULL REFERENCES trees (id) ON DELETE CASCADE,
    member_id  INTEGER NOT NULL REFERENCES members (id),
    watered_on TEXT    NOT NULL,
    liters     REAL    NOT NULL CHECK (liters > 0 AND liters <= 100)
);

-- The one account that may open the app (created on the first start).
-- Only a salted PBKDF2 hash of the password is stored, never the password.
-- failed_logins and locked_until make the lockout after 5 wrong passwords survive a restart.
CREATE TABLE IF NOT EXISTS users (
    id            INTEGER PRIMARY KEY AUTOINCREMENT,
    username      TEXT    NOT NULL UNIQUE CHECK (length(username) BETWEEN 3 AND 30),
    password_hash TEXT    NOT NULL,
    salt          TEXT    NOT NULL,
    iterations    INTEGER NOT NULL CHECK (iterations > 0),
    failed_logins INTEGER NOT NULL DEFAULT 0,
    locked_until  TEXT
);
