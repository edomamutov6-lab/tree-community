-- Tree Community database schema (PostgreSQL 13 or newer).
--
-- The app runs this script by itself every time it starts, so you don't have to.
-- Every statement uses IF NOT EXISTS: running it again never deletes data.
-- To run it by hand:  psql -U postgres -d tree_community -f schema.sql

-- One row per profile on this computer. The password is never stored, only a salted PBKDF2 hash.
CREATE TABLE IF NOT EXISTS profiles (
    id            SERIAL       PRIMARY KEY,
    name          VARCHAR(30)  NOT NULL,                  -- as typed, e.g. "Edo"
    name_key      VARCHAR(30)  NOT NULL UNIQUE,           -- lower case, so "Edo" and "edo" are the same profile
    password_salt VARCHAR(64)  NOT NULL,                  -- Base64
    password_hash VARCHAR(64)  NOT NULL,                  -- Base64 of PBKDF2WithHmacSHA256
    flower_color  CHAR(7)      NOT NULL CHECK (flower_color ~ '^#[0-9a-f]{6}$'),
    room_code     CHAR(4)      NOT NULL CHECK (room_code ~ '^[0-9]{4}$'),
    created_at    TIMESTAMP    NOT NULL DEFAULT now()
);

-- "Recent friends" of a profile (the app keeps the 8 most recent).
CREATE TABLE IF NOT EXISTS contacts (
    id           SERIAL       PRIMARY KEY,
    profile_id   INTEGER      NOT NULL REFERENCES profiles (id) ON DELETE CASCADE,
    friend_name  VARCHAR(30)  NOT NULL,
    friend_key   VARCHAR(30)  NOT NULL,                   -- lower-case friend_name
    address      VARCHAR(64)  NOT NULL,                   -- friend's IP address
    port         INTEGER      NOT NULL CHECK (port BETWEEN 1 AND 65535),
    room_code    VARCHAR(4)   NOT NULL DEFAULT '',        -- empty when we don't know it yet
    flower_color CHAR(7)      NOT NULL,
    last_seen    TIMESTAMP    NOT NULL,
    UNIQUE (profile_id, friend_key)
);

-- The garden (tree and two flowers) that a profile hosts. One row per profile.
CREATE TABLE IF NOT EXISTS gardens (
    profile_id     INTEGER          PRIMARY KEY REFERENCES profiles (id) ON DELETE CASCADE,
    health         DOUBLE PRECISION NOT NULL CHECK (health BETWEEN 0 AND 100),
    host_flower    DOUBLE PRECISION NOT NULL CHECK (host_flower BETWEEN 0 AND 100),
    guest_flower   DOUBLE PRECISION NOT NULL CHECK (guest_flower BETWEEN 0 AND 100),
    streak         INTEGER          NOT NULL CHECK (streak >= 0),
    last_water_day BIGINT           NOT NULL,             -- day number of the last tree watering
    last_update    TIMESTAMP        NOT NULL              -- when health was last recalculated
);

-- Chat history: every message this profile sent to or got from a friend.
CREATE TABLE IF NOT EXISTS chat_messages (
    id         BIGSERIAL    PRIMARY KEY,
    profile_id INTEGER      NOT NULL REFERENCES profiles (id) ON DELETE CASCADE,
    friend_key VARCHAR(30)  NOT NULL,                     -- lower-case name of the friend we talked to
    author     VARCHAR(30)  NOT NULL,
    mine       BOOLEAN      NOT NULL,                     -- true = sent by this profile
    body       VARCHAR(500) NOT NULL CHECK (length(body) > 0),
    sent_at    TIMESTAMP    NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS chat_messages_by_friend ON chat_messages (profile_id, friend_key, sent_at);

-- Finished games: one row per game this profile played. W = win, L = loss, D = draw.
CREATE TABLE IF NOT EXISTS game_results (
    id         BIGSERIAL    PRIMARY KEY,
    profile_id INTEGER      NOT NULL REFERENCES profiles (id) ON DELETE CASCADE,
    game       VARCHAR(30)  NOT NULL,
    opponent   VARCHAR(30)  NOT NULL,
    result     CHAR(1)      NOT NULL CHECK (result IN ('W', 'L', 'D')),
    played_at  TIMESTAMP    NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS game_results_by_profile ON game_results (profile_id, game);
