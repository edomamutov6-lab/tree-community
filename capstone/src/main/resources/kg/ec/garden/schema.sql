-- Garden Registry database (PostgreSQL). Three simple tables.
-- The app runs this file at start-up; IF NOT EXISTS means it never deletes data.
-- By hand:  psql -U postgres -d garden_registry -f schema.sql

-- People who look after the trees.
CREATE TABLE IF NOT EXISTS members (
    id        SERIAL       PRIMARY KEY,
    name      VARCHAR(50)  NOT NULL,
    email     VARCHAR(100) NOT NULL UNIQUE,
    joined_on DATE         NOT NULL DEFAULT CURRENT_DATE
);

-- Trees, each planted by one member.
CREATE TABLE IF NOT EXISTS trees (
    id         SERIAL       PRIMARY KEY,
    species    VARCHAR(50)  NOT NULL,
    location   VARCHAR(100) NOT NULL,
    planted_on DATE         NOT NULL,
    member_id  INTEGER      NOT NULL REFERENCES members (id)
);

-- Every time a member waters a tree. Deleting a tree deletes its waterings.
CREATE TABLE IF NOT EXISTS waterings (
    id         SERIAL       PRIMARY KEY,
    tree_id    INTEGER      NOT NULL REFERENCES trees (id) ON DELETE CASCADE,
    member_id  INTEGER      NOT NULL REFERENCES members (id),
    watered_on DATE         NOT NULL,
    liters     NUMERIC(5,1) NOT NULL CHECK (liters > 0)
);
