# Garden Registry — Capstone Project («Programming Java»)

Настольное приложение на **Java 25 + JavaFX (FXML) + SQLite (JDBC)**: участники садового сообщества, деревья, которые они посадили, и каждый полив.
Одно окно, 6 вкладок на FXML, связанные таблицы с JOIN, один DAO-класс со всеми запросами (`PreparedStatement`), проверка ввода, понятные сообщения об ошибках, отчёт. База — один файл в домашней папке пользователя, сервер не нужен.

> В работе (по новому заданию Capstone): вход по паролю (PBKDF2 с солью, блокировка после 5 попыток), шифрование AES-GCM, резервная копия и восстановление, установщик .exe. Состояние — в [docs/REQUIREMENTS.md](docs/REQUIREMENTS.md).

![Dashboard](docs/screenshots/01-dashboard.png)

## Быстрый старт
1. Установи **JDK 25** (например, Temurin 25: https://adoptium.net) и **Maven 3.9+**.
2. В папке `capstone`: `mvn javafx:run` — откроется окно, база `garden.db` создастся сама в `%USERPROFILE%\.garden-registry`.
3. Тесты: `mvn clean verify` — `Tests run: 44, Failures: 0`.

## Документация
- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) — слои, классы, как проходит одно действие
- [docs/DATABASE.md](docs/DATABASE.md) — таблицы, столбцы, все SQL-запросы
- [docs/MANUAL_TEST.md](docs/MANUAL_TEST.md) — чек-лист ручной проверки перед сдачей
- [docs/REQUIREMENTS.md](docs/REQUIREMENTS.md) — каждое требование задания и файл, где оно выполнено
- [CHANGELOG.md](CHANGELOG.md) — что добавлялось в каждой версии

## Формы (вкладки окна)
| Вкладка | Что делает |
|---------|-----------|
| **Dashboard** | 4 итоговые цифры, круговая диаграмма «деревья по видам», столбчатая «сколько литров дал каждый», список деревьев, которые не поливали 7 дней, и кнопка **Water selected tree** (или двойной клик) — сразу открывает форму полива с этим деревом |
| **Members** | добавить участника (имя, email); клик по строке — редактирование; быстрый фильтр по имени и email; удалить выбранного; **Import from CSV…** — добавить сразу много участников из файла |
| **Trees** | посадить дерево (вид, место, дата, кто посадил); клик по строке — редактирование; удалить выбранное (сначала спросит подтверждение) |
| **Waterings** | записать полив (дерево, кто, дата, литры), список всех поливов |
| **Search** | поиск деревьев по виду или месту и по тому, кто посадил; история поливов выбранного дерева и сумма литров; **Export CSV…** — сохранить найденное в файл для Excel |
| **Reports** | отчёт за период: даты «с» и «по» или кнопки Last 30 days / This month / This year; 5 цифр (поливы, литры, литров в день, сколько участников поливали, сколько деревьев получили воду), линейный график литров по неделям, таблицы «кто полил больше» и «какое дерево получило больше»; **Export report…** в CSV |

**Напоминание о поливе:** если какие-то деревья не поливали 7 дней, вверху окна горит оранжевая плашка «N trees need water» с кнопкой Show. После полива число сразу уменьшается.

| Reports: отчёт за период | Water selected tree: полив прямо из Dashboard |
|---|---|
| ![Reports](docs/screenshots/07-reports.png) | ![Water now](docs/screenshots/06-water-now.png) |
| **Members: редактирование, фильтр, импорт** | **Search: поиск и история поливов** |
| ![Members](docs/screenshots/02-members-edit.png) | ![Search](docs/screenshots/05-search.png) |
| **Trees** | **Waterings** |
| ![Trees](docs/screenshots/03-trees.png) | ![Waterings](docs/screenshots/04-waterings.png) |

## Схема базы
```
members                    trees                         waterings
-----------------          ----------------------        ----------------------
id         PK  <------+--  member_id  FK                 id          PK
name                  |    id         PK  <-----------   tree_id     FK (ON DELETE CASCADE)
email      UNIQUE     |    species                       member_id   FK  --> members.id
joined_on             |    location                      watered_on
                      |    planted_on                    liters      CHECK > 0
                      +--------------------------------------------- (member_id)
```
Один участник сажает много деревьев; у дерева много поливов; каждый полив делает один участник.

## Слои
```
FXML (main, dashboard, members, trees, waterings, search, reports)   внешний вид окна
garden.css                                        немного цвета поверх стандартного вида JavaFX
controller/*Controller.java                      события кнопок, вывод сообщений
service/GardenService.java                       проверка ввода до записи в базу
db/GardenDAO.java                                все JDBC-запросы (PreparedStatement с ?) и подключение
SQLite-файл garden.db: members, trees, waterings
```
Модель: `model/Member.java`, `model/Tree.java`, `model/Watering.java` — простые классы с геттерами; `model/Report.java` — итоги отчёта за период.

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
Папка и таблицы создаются сами при первом запуске (`src/main/resources/kg/ec/garden/schema.sql`), ничего устанавливать не нужно.
Открыть файл можно в **DB Browser for SQLite**. Подробно о таблицах и запросах — [docs/DATABASE.md](docs/DATABASE.md).

Примерные данные для показа (5 участников, 9 деревьев, 18 поливов): запусти приложение один раз, закрой его и выполни
```
sqlite3 %USERPROFILE%\.garden-registry\garden.db < sample-data.sql
```
Другой файл базы, например для демонстрации: `java -Dgarden.db=C:\demo\garden.db -jar target\garden-registry-app.jar`.

## Запуск
Нужны **JDK 25** и **Maven 3.9+** (проверь `java -version` и `mvn -version`).
1. VS Code → File → Open Folder → папка `capstone` (где `pom.xml` этого приложения). VS Code предложит поставить рекомендованные расширения — соглашайся.
2. Запуск: `mvn javafx:run` или **Terminal → Run Task… → Run Garden Registry** (там же «Run tests» и «Build runnable jar»).
3. Или один файл: `mvn clean package`, потом `java -jar target/garden-registry-app.jar`.

## Тесты
`mvn clean verify` — 44 теста, все работают без настройки (база для тестов — временный файл, который создаётся и удаляется сам):
- `ModelTest` — классы модели;
- `GardenServiceTest` — все проверки ввода, разбор и запись CSV, проверка периода отчёта;
- `GardenDAOTest` — настоящие запросы к SQLite: добавление, редактирование, списки, поиск (в том числе `'` и `%` в тексте поиска), удаление, цифры Dashboard, отчёт за период и недели с понедельника, экспорт, импорт CSV, повторный email, испорченный файл базы, папка в домашнем каталоге;
- `ErrorMessagesTest` — каждый код ошибки SQLite превращается в понятную фразу.

## Что проверено вручную
Dashboard с примерными данными, добавление и редактирование участников (неверный и повторный email дают сообщения), фильтр, посадка и редактирование деревьев (без выбранного участника — сообщение), полив (литры «two» — сообщение, «3,5» — сохранено), поиск «apple» и история поливов, попытка удалить участника, у которого есть деревья, — понятная ошибка. Скриншоты выше сделаны с настоящего окна.

## Как показать преподавателю (5 минут)
1. Загрузи `sample-data.sql` (см. «Где хранятся данные») и открой **Dashboard** — цифры и два графика.
2. **Members**: введи email без `@` → красное сообщение; кликни строку, измени имя → Save changes.
3. **Trees**: посади дерево, не выбрав участника → сообщение; выбери участника → дерево в списке.
4. **Waterings**: литры `two` → сообщение; `2,5` → сохранено.
5. **Search**: `apple` → кликни дерево → история поливов → Export CSV.
6. **Dashboard**: оранжевая плашка «trees need water» → выбери дерево → **Water selected tree** → сохрани полив, число на плашке уменьшилось.
7. **Reports**: This month → график по неделям; поставь «с» позже «по» → понятное сообщение.
8. **Members**: Import from CSV… → `members-import-example.csv` → 2 добавлены, 2 строки пропущены с объяснением.
9. **Members**: попробуй удалить участника с деревьями → понятная ошибка вместо исключения.
