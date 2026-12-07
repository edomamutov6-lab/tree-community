-- Optional demo data for Garden Registry. Run once after the first start of the app:
--   psql -U postgres -d garden_registry -f sample-data.sql
INSERT INTO members (name, email, joined_on) VALUES
    ('Edo',    'edo@example.com',    '2026-09-01'),
    ('Aigerim','aigerim@example.com','2026-09-15'),
    ('Timur',  'timur@example.com',  '2026-10-02');

INSERT INTO trees (species, location, planted_on, member_id) VALUES
    ('Apple',   'College yard, north side', '2026-09-20', 1),
    ('Elm',     'College yard, gate',       '2026-09-20', 2),
    ('Apricot', 'Oak Park, path 3',         '2026-10-05', 3),
    ('Pine',    'Oak Park, near the lake',  '2026-10-12', 1);

INSERT INTO waterings (tree_id, member_id, watered_on, liters) VALUES
    (1, 1, '2026-09-21', 5.0),
    (1, 2, '2026-09-28', 4.5),
    (2, 2, '2026-09-22', 6.0),
    (3, 3, '2026-10-06', 3.0),
    (3, 1, '2026-10-13', 3.5),
    (4, 1, '2026-10-13', 8.0);
