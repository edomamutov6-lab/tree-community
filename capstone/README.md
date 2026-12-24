# Garden Registry — Capstone Project («Programming Java»)

[![Garden Registry CI](https://github.com/edomamutov6-lab/tree-community/actions/workflows/capstone.yml/badge.svg)](https://github.com/edomamutov6-lab/tree-community/actions/workflows/capstone.yml)

Настольное приложение на **Java 25 + JavaFX (FXML) + SQLite (JDBC)**: участники садового сообщества, деревья, которые они посадили, и каждый полив.
Одно окно, 7 вкладок на FXML, связанные таблицы с JOIN, один DAO-класс со всеми запросами (`PreparedStatement`), проверка ввода, понятные сообщения об ошибках, отчёт. База — один файл в домашней папке пользователя, сервер не нужен.

**Вход по паролю:** при первом запуске создаётся аккаунт, потом каждый раз сначала экран входа. Пароль хранится только как хеш PBKDF2 с солью, после 5 неверных попыток вход закрыт на 30 секунд, кнопка **Log out** вверху окна. Подробно — [docs/SECURITY.md](docs/SECURITY.md).

**Шифрование:** email участников и места деревьев хранятся в файле зашифрованными (AES-256-GCM), ключ получается из пароля при входе и хранится только в памяти.

**Друзья (из первой версии проекта, Tree Community):** вкладка **Friends** соединяет две программы в одной сети: комната с 4-значным кодом, чат, голосовой звонок и 5 игр на двоих (крестики-нолики, камень-ножницы-бумага, Connect Four, Dots and Boxes, Memory). Ничего из этого не сохраняется в базу. Подробно — раздел «Друзья» ниже.

**Резервная копия:** меню **Database → Back up...** сохраняет всю базу в выбранный файл, **Restore from backup...** возвращает её (файл сначала проверяется, текущая база сохраняется как `garden.db.before-restore`).

> Установщик .exe собирается `build-installer.ps1` (jpackage) и на GitHub Actions — см. «Установка на Windows». Состояние — в [docs/REQUIREMENTS.md](docs/REQUIREMENTS.md).

![Dashboard](docs/screenshots/01-dashboard.png)

## Установка на Windows (без Java)
Релизы: [**Release v1.0.0**](https://github.com/edomamutov6-lab/tree-community/releases/tag/v1.0.0) — версия по заданию (`Garden Registry-1.0.0.exe`); [**Release v1.1.0**](https://github.com/edomamutov6-lab/tree-community/releases/tag/v1.1.0) — обновление v1.0.0: то же самое плюс вкладка Friends; [**Release v1.2.0**](https://github.com/edomamutov6-lab/tree-community/releases/tag/v1.2.0) — новый внешний вид (тёмная шапка, лаймовый акцент, шрифт Manrope), логика та же.

1. Скачай `Garden Registry-1.2.0.exe` (или более ранний) со страницы релиза, раздел Assets. Новая версия ставится поверх старой, база остаётся.
2. Запусти его. Установщик не подписан цифровой подписью: если SmartScreen предупреждает — **Подробнее → Выполнить в любом случае**; Smart App Control в Windows 11 может не пропустить его совсем (тогда — другой компьютер или запуск из исходников, см. «Быстрый старт»: `.\mvnw.cmd javafx:run`, это та же версия 1.2.0). Права администратора не нужны: программа ставится только для текущего пользователя (по умолчанию в `%LOCALAPPDATA%\Garden Registry`), папку можно выбрать.
3. Открой **Garden Registry** из меню «Пуск» или ярлыком на рабочем столе. Java ставить не нужно — она уже внутри установщика. Второй ярлык **Garden Registry Second Account** открывает программу со вторым, отдельным аккаунтом (`second.db`) — так вкладку Friends можно попробовать на одном компьютере.
4. База создаётся в `%USERPROFILE%\.garden-registry\garden.db`.

**Удаление:** Параметры → Приложения → Установленные приложения → Garden Registry → Удалить. Файл базы в `%USERPROFILE%\.garden-registry` при этом **остаётся** (вдруг данные ещё нужны) — удали папку вручную, если они не нужны.

## Как собрать установщик
Нужны **JDK 25** (в нём есть `jpackage`) и **WiX Toolset 3.14** (https://wixtoolset.org, папку `bin` добавить в PATH). Maven не нужен — его скачает wrapper.
1. PowerShell в папке `capstone`: `.\build-installer.ps1` (или `.\build-installer.ps1 -SkipTests`, чтобы быстрее).
2. Скрипт делает `.\mvnw.cmd clean package` → берёт `target\garden-registry-app.jar` (JavaFX и драйвер SQLite внутри) → вызывает `jpackage --type exe` с главным классом `kg.ecla.garden.Launcher`, иконкой, ярлыками в меню «Пуск» и на рабочем столе.
3. Результат: `target\installer\Garden Registry-<версия>.exe` (~68 МБ, Java внутри).

Тот же скрипт запускает GitHub Actions на Windows (`.github/workflows/capstone.yml`) при каждом изменении; при публикации Release (v1.0.0, v1.1.0, v1.2.0) установщик прикрепляется к нему.

## Быстрый старт (для разработки)
1. Установи **JDK 25** (например, Temurin 25: https://adoptium.net). Maven ставить не нужно: в папке есть **Maven wrapper** (`mvnw`, `mvnw.cmd`), он сам скачает Maven 3.9.11 при первом запуске.
2. В папке `capstone`: `.\mvnw.cmd javafx:run` (Windows) или `./mvnw javafx:run` (Linux/macOS) — откроется окно, база `garden.db` создастся сама в `%USERPROFILE%\.garden-registry`. При первом запуске придумай имя и пароль (не меньше 8 символов, буква и цифра).
3. Тесты: `.\mvnw.cmd clean verify` — `Tests run: 84, Failures: 0`.

## Руководство, скринкаст, журнал ИИ
- **Руководство пользователя (PDF):** [docs/UserGuide.pdf](docs/UserGuide.pdf) — установка и удаление, аккаунт и вход, все функции, резервная копия, забытый пароль, частые проблемы.
- **Презентация:** [docs/presentation/Presentation.pdf](docs/presentation/Presentation.pdf) (10 слайдов).
- **Скринкаст (7:36, с голосом):** https://youtu.be/9BtHagbeuek. Что в нём: установка `.exe` из релиза на Windows (снято на Windows-машине GitHub Actions), создание аккаунта и неверный пароль, все вкладки, Friends в двух окнах (чат, игра, звонок), зашифрованные столбцы в DB Browser for SQLite, резервная копия и восстановление, код входа, шифрования и DAO, выход.
- **[AI_LOG.md](AI_LOG.md)** — как использовался ИИ (Claude Code): запись на каждую рабочую сессию и случаи, где ИИ ошибся.

## Документация
- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) — слои, классы, как проходит одно действие
- [docs/DATABASE.md](docs/DATABASE.md) — таблицы, столбцы, все SQL-запросы
- [docs/MANUAL_TEST.md](docs/MANUAL_TEST.md) — чек-лист ручной проверки перед сдачей
- [docs/SECURITY.md](docs/SECURITY.md) — вход, PBKDF2, блокировка, выход, шифрование AES-GCM
- [docs/REQUIREMENTS.md](docs/REQUIREMENTS.md) — каждое требование задания и файл, где оно выполнено
- [CHANGELOG.md](CHANGELOG.md) — что добавлялось в каждой версии

## Вход и резервная копия
| Первый запуск: создание аккаунта | 5 неверных паролей: вход закрыт на 30 секунд |
|---|---|
| ![Create account](docs/screenshots/08-create-account.png) | ![Login locked](docs/screenshots/09-login-locked.png) |
| **Database → Back up...: копия сохранена** | **Database → Restore from backup...: подтверждение** |
| ![Backup saved](docs/screenshots/10-backup-saved.png) | ![Restore confirm](docs/screenshots/11-restore-confirm.png) |

## Формы (вкладки окна)
| Вкладка | Что делает |
|---------|-----------|
| **Dashboard** | 4 итоговые цифры, круговая диаграмма «деревья по видам», столбчатая «сколько литров дал каждый», список деревьев, которые не поливали 7 дней, и кнопка **Water selected tree** (или двойной клик) — сразу открывает форму полива с этим деревом |
| **Members** | добавить участника (имя, email); клик по строке — редактирование; быстрый фильтр по имени и email; удалить выбранного; **Import from CSV…** — добавить сразу много участников из файла |
| **Trees** | посадить дерево (вид, место, дата, кто посадил); клик по строке — редактирование; удалить выбранное (сначала спросит подтверждение) |
| **Waterings** | записать полив (дерево, кто, дата, литры); клик по строке — редактирование; удалить выбранный; список всех поливов |
| **Search** | поиск деревьев по виду или месту и по тому, кто посадил; история поливов выбранного дерева и сумма литров; **Export CSV…** — сохранить найденное в файл для Excel |
| **Friends** | комната по Wi-Fi (Open a room / Join по IP и коду), чат, звонок (Call / Accept / Decline / Hang up / Mute), 5 игр на двоих |
| **Reports** | отчёт за период: даты «с» и «по» или кнопки Last 30 days / This month / This year; 5 цифр (поливы, литры, литров в день, сколько участников поливали, сколько деревьев получили воду), линейный график литров по неделям, таблицы «кто полил больше» и «какое дерево получило больше»; **Export report…** в CSV |

**Напоминание о поливе:** если какие-то деревья не поливали 7 дней, вверху окна горит лаймовая плашка «N trees need water» с кнопкой Show. После полива число сразу уменьшается.

| Reports: отчёт за период | Water selected tree: полив прямо из Dashboard |
|---|---|
| ![Reports](docs/screenshots/07-reports.png) | ![Water now](docs/screenshots/06-water-now.png) |
| **Members: редактирование, фильтр, импорт** | **Search: поиск и история поливов** |
| ![Members](docs/screenshots/02-members-edit.png) | ![Search](docs/screenshots/05-search.png) |
| **Trees** | **Waterings** |
| ![Trees](docs/screenshots/03-trees.png) | ![Waterings](docs/screenshots/04-waterings.png) |

## Друзья: чат, звонок и игры
Эта часть перенесена из первой версии проекта (Tree Community, папка `src/` в корне репозитория) почти без изменений, только в пакет `kg.ecla.garden.community`.
1. Первый нажимает **Open a room**: программа показывает IP компьютера, порт (5555) и 4-значный код.
2. Второй вводит IP и код и нажимает **Join**.
3. Чат (до 500 символов), звонок (TCP-сигналы + голос по UDP 5556 через `javax.sound`), игры: ходы приходят другому сразу.

Проверка на одном компьютере: обычный ярлык и **Garden Registry Second Account** (или `java -jar target/garden-registry-app.jar --second`), во втором окне IP `127.0.0.1`. Чат и игры работают; звук звонка — только между двумя компьютерами с микрофоном. Трафик в локальной сети не шифруется, поэтому в чат не стоит писать пароли (см. [docs/SECURITY.md](docs/SECURITY.md)).

![Friends в двух окнах](docs/screenshots/23-friends-two-windows.png)

## Схема базы
```
members                    trees                         waterings
-----------------          ----------------------        ----------------------
id         PK  <------+--  member_id  FK                 id          PK
name                  |    id         PK  <-----------   tree_id     FK (ON DELETE CASCADE)
email      AES-GCM    |    species                       member_id   FK  --> members.id
joined_on             |    location   AES-GCM            watered_on
                      |    planted_on                    liters      CHECK > 0 AND <= 100
                      +--------------------------------------------- (member_id)

users (одна строка — аккаунт программы)
-----------------------------------------------------------------
id PK, username UNIQUE, password_hash, salt, key_salt, iterations,
failed_logins, locked_until
```
| Таблица | Столбцы | Связи |
|---------|---------|-------|
| `members` | `id`, `name` (1–50), `email` (**зашифрован**), `joined_on` (yyyy-mm-dd) | — |
| `trees` | `id`, `species` (1–50), `location` (**зашифрован**), `planted_on`, `member_id` | `member_id` → `members.id` |
| `waterings` | `id`, `tree_id`, `member_id`, `watered_on`, `liters` (0–100] | `tree_id` → `trees.id` (удаляется вместе с деревом), `member_id` → `members.id` |
| `users` | `username`, `password_hash` + `salt` (PBKDF2), `key_salt` (для ключа AES), `iterations`, `failed_logins`, `locked_until` | — |

JOIN используется во вкладках Trees, Waterings, Search и в отчётах (имя участника и вид дерева рядом с поливом).
Один участник сажает много деревьев; у дерева много поливов; каждый полив делает один участник.

## Слои
```
FXML (setup, login, main, dashboard, members, trees, waterings, search, reports, friends)   внешний вид окон
garden.css                                        немного цвета поверх стандартного вида JavaFX
controller/*Controller.java                      события кнопок, вывод сообщений
service/AuthService.java                         первый аккаунт, вход, блокировка
service/GardenService.java                       проверка ввода, шифрование перед записью и расшифровка после чтения
security/PasswordHasher, FieldCipher, Session    PBKDF2, AES-GCM, ключ текущего входа (только в памяти)
db/GardenDAO.java                                все JDBC-запросы (PreparedStatement с ?), подключение, резервная копия
SQLite-файл garden.db: members, trees, waterings, users
community/LanRoom, VoiceCall, game/*, ui/*      Friends: комната по сети, звонок, правила и доски игр (в базу не пишут)
```
Модель: `model/Member.java`, `model/Tree.java`, `model/Watering.java`, `model/UserAccount.java` — простые классы; `model/Report.java` — итоги отчёта за период.
Пакет `kg.ecla.garden`, модуль описан в `src/main/java/module-info.java` (`java.sql`, драйвер `org.xerial.sqlitejdbc`, `opens` для JavaFX). Установщик и jar запускают приложение через `Launcher` на classpath, потому что драйвер SQLite — не полный модуль.

## Проверка ввода и ошибки
- Имя, вид, место — обязательны, есть максимальная длина.
- Email — формат `name@example.com`, один email = один участник.
- Даты — не в будущем; полив не раньше даты посадки.
- Литры — число от 0,1 до 100, можно с запятой (`2,5`).
- При редактировании дерева дата посадки не может быть позже его первого полива.
- Отчёт: обе даты нужны, «с» не позже «по», период не больше двух лет.
- Импорт CSV: каждая строка проверяется как в форме; плохие строки пропускаются, и окно показывает номер строки и причину (например «Line 4: Email must look like name@example.com.»), хорошие строки добавляются. Пример файла: `members-import-example.csv`.
- Ошибка ввода пишется красным под формой, в базу ничего не уходит.
- Ошибка базы показывается окном с понятным текстом, например «This email is already used by another member.» или «It is still used by other records… Delete those first.» (нельзя удалить участника, у которого есть деревья).

## Где хранятся данные
Один файл SQLite: **`%USERPROFILE%\.garden-registry\garden.db`** (например `C:\Users\Eldiyar\.garden-registry\garden.db`).
Папка и таблицы создаются сами при первом запуске (`src/main/resources/kg/ecla/garden/schema.sql`), ничего устанавливать не нужно.
Открыть файл можно в **DB Browser for SQLite**. Подробно о таблицах и запросах — [docs/DATABASE.md](docs/DATABASE.md).

Примерные данные для показа (5 участников, 9 деревьев, 18 поливов): запусти приложение один раз, создай аккаунт, закрой его и выполни (email и места зашифруются при следующем входе)
```
sqlite3 %USERPROFILE%\.garden-registry\garden.db < sample-data.sql
```
Другой файл базы, например для демонстрации: `java -Dgarden.db=C:\demo\garden.db -jar target\garden-registry-app.jar`.

## Запуск
Нужен **JDK 25** (проверь `java -version`); Maven берётся из wrapper `mvnw.cmd`, поэтому сборка одинаковая на любом ПК.
1. VS Code → File → Open Folder → папка `capstone` (где `pom.xml` этого приложения). VS Code предложит поставить рекомендованные расширения — соглашайся.
2. Запуск: `.\mvnw.cmd javafx:run` или **Terminal → Run Task… → Run Garden Registry** (там же «Run tests» и «Build runnable jar»).
3. Или один файл: `.\mvnw.cmd clean package`, потом `java -jar target/garden-registry-app.jar`.

## Тесты
`.\mvnw.cmd clean verify` — 120 тестов, все работают без настройки (база для тестов — временный файл, который создаётся и удаляется сам):
- `ModelTest` — классы модели;
- `GardenServiceTest` — все проверки ввода, разбор и запись CSV, проверка периода отчёта;
- `GardenDAOTest` — настоящие запросы к SQLite: добавление, редактирование, списки, поиск (в том числе `'` и `%` в тексте поиска), удаление, цифры Dashboard, отчёт за период и недели с понедельника, экспорт, импорт CSV, повторный email, испорченный файл базы, папка в домашнем каталоге;
- `BackupTest` — резервная копия, восстановление, шифрование внутри копии, неподходящие файлы ничего не меняют;
- `ErrorMessagesTest` — каждый код ошибки SQLite превращается в понятную фразу;
- `PasswordHasherTest` — PBKDF2: эталонное значение из RFC 7914, соль, неверный пароль;
- `FieldCipherTest` — AES-GCM: расшифровка, случайный IV, подделка, чужой ключ и чужой столбец, затёртый ключ;
- `community/game/*Test` — правила 5 игр (победа, ничья, ходы не по очереди);
- `LanRoomTest` — настоящая комната на localhost: чат, звонок, ход в игре, неверный код;
- `LauncherTest` — `--second` и `--db=` выбирают отдельный файл базы;
- `AuthServiceTest` — первый аккаунт, правила пароля, вход, блокировка после 5 попыток и её конец (часы в тесте передвигаются вручную).

## Что проверено вручную
Dashboard с примерными данными, добавление и редактирование участников (неверный и повторный email дают сообщения), фильтр, посадка и редактирование деревьев (без выбранного участника — сообщение), полив (литры «two» — сообщение, «3,5» — сохранено), поиск «apple» и история поливов, попытка удалить участника, у которого есть деревья, — понятная ошибка. Скриншоты выше сделаны с настоящего окна.

## Как показать преподавателю (5 минут)
1. Загрузи `sample-data.sql` (см. «Где хранятся данные») и открой **Dashboard** — цифры и два графика.
2. **Members**: введи email без `@` → красное сообщение; кликни строку, измени имя → Save changes.
3. **Trees**: посади дерево, не выбрав участника → сообщение; выбери участника → дерево в списке.
4. **Waterings**: литры `two` → сообщение; `2,5` → сохранено.
5. **Search**: `apple` → кликни дерево → история поливов → Export CSV.
6. **Dashboard**: лаймовая плашка «trees need water» → выбери дерево → **Water selected tree** → сохрани полив, число на плашке уменьшилось.
7. **Reports**: This month → график по неделям; поставь «с» позже «по» → понятное сообщение.
8. **Members**: Import from CSV… → `members-import-example.csv` → 2 добавлены, 2 строки пропущены с объяснением.
9. **Members**: попробуй удалить участника с деревьями → понятная ошибка вместо исключения.
