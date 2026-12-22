# База данных Garden Registry

SQLite, 3 таблицы с данными и таблица аккаунта `users`, один файл: `%USERPROFILE%\.garden-registry\garden.db` (на Windows `C:\Users\ИМЯ\.garden-registry\garden.db`).
Скрипт: `src/main/resources/kg/ecla/garden/schema.sql` (приложение запускает его само при каждом старте, `IF NOT EXISTS` ничего не удаляет).
Другой файл можно выбрать при запуске: `java -Dgarden.db=путь\к\файлу.db -jar garden-registry-app.jar`.

В SQLite нет типа DATE, поэтому даты хранятся как текст `yyyy-mm-dd` — так они правильно сортируются и сравниваются.
SQLite не проверяет длину `VARCHAR`, поэтому ограничения длины записаны как `CHECK`.
Внешние ключи SQLite проверяет только с `PRAGMA foreign_keys = ON` — DAO включает это для каждого соединения.

## members — участники
| Столбец | Тип | Правило |
|---------|-----|---------|
| id | INTEGER | первичный ключ, AUTOINCREMENT |
| name | TEXT | обязательно, 1–50 символов (CHECK) |
| email | TEXT | обязательно; **зашифровано AES-GCM** (`v1:...`); формат, длина до 100 и «один email = один участник» проверяются в Java |
| joined_on | TEXT | по умолчанию сегодня: `date('now', 'localtime')` |

## trees — деревья
| Столбец | Тип | Правило |
|---------|-----|---------|
| id | INTEGER | первичный ключ, AUTOINCREMENT |
| species | TEXT | обязательно, 1–50 символов |
| location | TEXT | обязательно; **зашифровано AES-GCM** (`v1:...`); 1–100 символов проверяются в Java |
| planted_on | TEXT | обязательно, `yyyy-mm-dd` |
| member_id | INTEGER | FK → members(id): кто посадил |

## waterings — поливы
| Столбец | Тип | Правило |
|---------|-----|---------|
| id | INTEGER | первичный ключ, AUTOINCREMENT |
| tree_id | INTEGER | FK → trees(id), ON DELETE CASCADE |
| member_id | INTEGER | FK → members(id): кто полил |
| watered_on | TEXT | обязательно, `yyyy-mm-dd` |
| liters | REAL | CHECK (liters > 0 AND liters <= 100) |

## users — аккаунт для входа
| Столбец | Тип | Правило |
|---------|-----|---------|
| id | INTEGER | первичный ключ |
| username | TEXT | UNIQUE, 3–30 символов |
| password_hash | TEXT | PBKDF2-HMAC-SHA256 пароля, Base64 (сам пароль не хранится) |
| salt | TEXT | случайная соль 16 байт для хеша пароля, Base64 |
| key_salt | TEXT | вторая соль 16 байт: из пароля и неё получается AES-ключ |
| iterations | INTEGER | число итераций PBKDF2 (600 000) |
| failed_logins | INTEGER | неверных попыток подряд |
| locked_until | TEXT | до какого времени вход закрыт, или NULL |

Таблица `users` не связана с остальными: в приложении один аккаунт. Подробно — [SECURITY.md](SECURITY.md).

## Запросы (все в `GardenDAO`, все с параметрами `?`)
| Метод | SQL |
|-------|-----|
| `addMember` | `INSERT INTO members (name, email) VALUES (?, ?) RETURNING id` |
| `getAllMembers` | `SELECT ... FROM members ORDER BY lower(name), id` |
| `updateMember` | `UPDATE members SET name = ?, email = ? WHERE id = ?` |
| `deleteMember` | `DELETE FROM members WHERE id = ?` |
| `addTree` / `updateTree` / `deleteTree` | то же для `trees` |
| `getTrees` | `... WHERE ? = 0 OR t.member_id = ?` (поиск текста — в Java, место зашифровано) |
| `addWatering` / `getWaterings` | `INSERT` / `SELECT ... JOIN trees JOIN members` |
| `totalLiters` | `SELECT COALESCE(SUM(liters), 0) FROM waterings WHERE tree_id = ?` |
| `treesBySpecies`, `litersByMember` | `GROUP BY` для графиков Dashboard |
| `thirstyTrees` | деревья без полива 7 дней (`LEFT JOIN` + `HAVING`) |
| `periodTotals`, `litersByWeek` | отчёт за период (`BETWEEN ? AND ?`, неделя = понедельник: `date(watered_on, 'weekday 0', '-6 days')`) |

### Зачем `?`
Каждое значение от пользователя передаётся отдельно: `ps.setString(1, name)`. Драйвер не вставляет его в текст SQL, поэтому `'`, `--` или `; DROP TABLE` в поле формы — просто символы имени. Если бы SQL склеивался из строк, такой ввод изменил бы сам запрос (SQL-инъекция). Это проверяют тесты `GardenDAOTest.sqlTypedIntoAFormIsSavedAsPlainText` и `searchByTextAndMember` (поиск `x' OR '1'='1` ничего не находит).

## Посмотреть базу вручную
Файл `garden.db` открывается в **DB Browser for SQLite** (https://sqlitebrowser.org) или в консоли `sqlite3`:
```
sqlite3 %USERPROFILE%\.garden-registry\garden.db
.tables                  -- список таблиц
.schema trees            -- столбцы таблицы
SELECT * FROM members;
.quit
```
Примерные данные: `sqlite3 %USERPROFILE%\.garden-registry\garden.db < sample-data.sql` — email и места в них открытым текстом, приложение зашифрует их при следующем входе.

Версия схемы хранится в `PRAGMA user_version` (сейчас 3). Файл из ранней тестовой версии (до шифрования) приложение не открывает и объясняет почему.

## Ошибки базы → сообщения
`GardenDAO.error` переводит код ошибки SQLite (`SQLiteErrorCode`) в понятную фразу:
| Код | Сообщение |
|-----|-----------|
| `SQLITE_CONSTRAINT_UNIQUE` | This email is already used by another member. |
| `SQLITE_CONSTRAINT_FOREIGNKEY` | при удалении: It is still used by other records… Delete those first. |
| `SQLITE_CONSTRAINT_CHECK` | A value is too long or out of range. |
| `SQLITE_CANTOPEN` | The database file can't be opened… |
| `SQLITE_BUSY` | The database is busy. Is Garden Registry open twice? |
| `SQLITE_NOTADB`, `SQLITE_CORRUPT` | The database file is damaged… Restore a backup. |
