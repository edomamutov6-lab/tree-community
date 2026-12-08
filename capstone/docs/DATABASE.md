# База данных Garden Registry

PostgreSQL, 3 таблицы. Скрипт: `src/main/resources/kg/ec/garden/schema.sql` (приложение запускает его само).

## members — участники
| Столбец | Тип | Правило |
|---------|-----|---------|
| id | SERIAL | первичный ключ |
| name | VARCHAR(50) | обязательно |
| email | VARCHAR(100) | обязательно, UNIQUE |
| joined_on | DATE | по умолчанию сегодня |

## trees — деревья
| Столбец | Тип | Правило |
|---------|-----|---------|
| id | SERIAL | первичный ключ |
| species | VARCHAR(50) | обязательно |
| location | VARCHAR(100) | обязательно |
| planted_on | DATE | обязательно |
| member_id | INTEGER | FK → members(id): кто посадил |

## waterings — поливы
| Столбец | Тип | Правило |
|---------|-----|---------|
| id | SERIAL | первичный ключ |
| tree_id | INTEGER | FK → trees(id), ON DELETE CASCADE |
| member_id | INTEGER | FK → members(id): кто полил |
| watered_on | DATE | обязательно |
| liters | NUMERIC(5,1) | CHECK (liters > 0) |

## Запросы (все в `GardenDAO`, все с параметрами `?`)
| Метод | SQL |
|-------|-----|
| `addMember` | `INSERT INTO members (name, email) VALUES (?, ?) RETURNING id` |
| `getAllMembers` | `SELECT ... FROM members ORDER BY lower(name), id` |
| `updateMember` | `UPDATE members SET name = ?, email = ? WHERE id = ?` |
| `deleteMember` | `DELETE FROM members WHERE id = ?` |
| `addTree` / `updateTree` / `deleteTree` | то же для `trees` |
| `searchTrees` | `... WHERE (lower(species) LIKE ? OR lower(location) LIKE ?) AND (? = 0 OR member_id = ?)` |
| `addWatering` / `getWaterings` | `INSERT` / `SELECT ... JOIN trees JOIN members` |
| `totalLiters` | `SELECT COALESCE(SUM(liters), 0) FROM waterings WHERE tree_id = ?` |
| `treesBySpecies`, `litersByMember` | `GROUP BY` для графиков Dashboard |
| `thirstyTrees` | деревья без полива 7 дней (`LEFT JOIN` + `HAVING`) |
| `periodTotals`, `litersByWeek` | отчёт за период (`BETWEEN ? AND ?`, `date_trunc('week', ...)`) |

## Полезные команды psql
```
psql -U postgres -d garden_registry
\dt                      -- список таблиц
\d trees                 -- столбцы таблицы
SELECT * FROM members;   -- все участники
```
