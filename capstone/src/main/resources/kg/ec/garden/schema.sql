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
