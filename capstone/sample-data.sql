-- Optional demo data for Garden Registry: 5 members, 9 trees, 18 waterings. Run once on an empty database after the first start of the app,
-- for example with the sqlite3 tool:  sqlite3 %USERPROFILE%\.garden-registry\garden.db < sample-data.sql
-- Dates are counted back from today, so the Dashboard always shows a realistic picture.
INSERT INTO members (name, email, joined_on) VALUES
    ('Edo',     'edo@example.com',     date('now', 'localtime', '-95 days')),
    ('Aigerim', 'aigerim@example.com', date('now', 'localtime', '-80 days')),
    ('Timur',   'timur@example.com',   date('now', 'localtime', '-64 days')),
    ('Nurlan',  'nurlan@example.com',  date('now', 'localtime', '-40 days')),
    ('Saule',   'saule@example.com',   date('now', 'localtime', '-21 days'));

INSERT INTO trees (species, location, planted_on, member_id) VALUES
    ('Apple',   'College yard, north side', date('now', 'localtime', '-90 days'), 1),
    ('Elm',     'College yard, gate',       date('now', 'localtime', '-88 days'), 2),
    ('Apricot', 'Oak Park, path 3',         date('now', 'localtime', '-70 days'), 3),
    ('Pine',    'Oak Park, near the lake',  date('now', 'localtime', '-62 days'), 1),
    ('Apple',   'Oak Park, playground',     date('now', 'localtime', '-50 days'), 4),
    ('Birch',   'Library entrance',         date('now', 'localtime', '-45 days'), 2),
    ('Apricot', 'Dormitory garden',         date('now', 'localtime', '-30 days'), 5),
    ('Apple',   'Dormitory garden',         date('now', 'localtime', '-30 days'), 5),
    ('Elm',     'Sports ground',            date('now', 'localtime', '-12 days'), 3);

INSERT INTO waterings (tree_id, member_id, watered_on, liters) VALUES
    (1, 1, date('now', 'localtime', '-89 days'), 5.0),
    (1, 2, date('now', 'localtime', '-60 days'), 4.5),
    (1, 1, date('now', 'localtime', '-3 days'),  6.0),
    (2, 2, date('now', 'localtime', '-87 days'), 6.0),
    (2, 2, date('now', 'localtime', '-20 days'), 5.5),
    (3, 3, date('now', 'localtime', '-69 days'), 3.0),
    (3, 1, date('now', 'localtime', '-40 days'), 3.5),
    (3, 3, date('now', 'localtime', '-2 days'),  4.0),
    (4, 1, date('now', 'localtime', '-61 days'), 8.0),
    (4, 4, date('now', 'localtime', '-5 days'),  7.5),
    (5, 4, date('now', 'localtime', '-49 days'), 4.0),
    (5, 4, date('now', 'localtime', '-1 days'),  4.0),
    (6, 2, date('now', 'localtime', '-44 days'), 5.0),
    (7, 5, date('now', 'localtime', '-29 days'), 2.5),
    (7, 5, date('now', 'localtime', '-4 days'),  3.0),
    (8, 5, date('now', 'localtime', '-29 days'), 2.5),
    (9, 3, date('now', 'localtime', '-11 days'), 6.0),
    (9, 1, date('now', 'localtime', '-6 days'),  5.0);
