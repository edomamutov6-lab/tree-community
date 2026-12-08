-- Optional demo data for Garden Registry: 5 members, 9 trees, 18 waterings. Run once on an empty database after the first start of the app:
--   psql -U postgres -d garden_registry -f sample-data.sql
-- Dates are counted back from today, so the Dashboard always shows a realistic picture.
INSERT INTO members (name, email, joined_on) VALUES
    ('Edo',     'edo@example.com',     CURRENT_DATE - 95),
    ('Aigerim', 'aigerim@example.com', CURRENT_DATE - 80),
    ('Timur',   'timur@example.com',   CURRENT_DATE - 64),
    ('Nurlan',  'nurlan@example.com',  CURRENT_DATE - 40),
    ('Saule',   'saule@example.com',   CURRENT_DATE - 21);

INSERT INTO trees (species, location, planted_on, member_id) VALUES
    ('Apple',   'College yard, north side', CURRENT_DATE - 90, 1),
    ('Elm',     'College yard, gate',       CURRENT_DATE - 88, 2),
    ('Apricot', 'Oak Park, path 3',         CURRENT_DATE - 70, 3),
    ('Pine',    'Oak Park, near the lake',  CURRENT_DATE - 62, 1),
    ('Apple',   'Oak Park, playground',     CURRENT_DATE - 50, 4),
    ('Birch',   'Library entrance',         CURRENT_DATE - 45, 2),
    ('Apricot', 'Dormitory garden',         CURRENT_DATE - 30, 5),
    ('Apple',   'Dormitory garden',         CURRENT_DATE - 30, 5),
    ('Elm',     'Sports ground',            CURRENT_DATE - 12, 3);

INSERT INTO waterings (tree_id, member_id, watered_on, liters) VALUES
    (1, 1, CURRENT_DATE - 89, 5.0),
    (1, 2, CURRENT_DATE - 60, 4.5),
    (1, 1, CURRENT_DATE - 3,  6.0),
    (2, 2, CURRENT_DATE - 87, 6.0),
    (2, 2, CURRENT_DATE - 20, 5.5),
    (3, 3, CURRENT_DATE - 69, 3.0),
    (3, 1, CURRENT_DATE - 40, 3.5),
    (3, 3, CURRENT_DATE - 2,  4.0),
    (4, 1, CURRENT_DATE - 61, 8.0),
    (4, 4, CURRENT_DATE - 5,  7.5),
    (5, 4, CURRENT_DATE - 49, 4.0),
    (5, 4, CURRENT_DATE - 1,  4.0),
    (6, 2, CURRENT_DATE - 44, 5.0),
    (7, 5, CURRENT_DATE - 29, 2.5),
    (7, 5, CURRENT_DATE - 4,  3.0),
    (8, 5, CURRENT_DATE - 29, 2.5),
    (9, 3, CURRENT_DATE - 11, 6.0),
    (9, 1, CURRENT_DATE - 6,  5.0);
