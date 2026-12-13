# Требования задания → где это в проекте

Таблица для проверки: каждое требование Capstone Project и файл, где оно выполнено.

## Что должно быть
| Требование | Где |
|-----------|-----|
| JavaFX с FXML | `src/main/resources/kg/ec/garden/*.fxml` — окно (`main.fxml`) и 6 вкладок |
| PostgreSQL через JDBC | `db/GardenDAO.java`, драйвер `org.postgresql` в `pom.xml`, настройки в `db.properties` |
| Параметризованные запросы | все запросы в `GardenDAO` — `PreparedStatement` с `?`; тест `GardenDAOTest` проверяет `x' OR '1'='1` и `%` в поиске |
| 3–5 форм ввода и вывода (добавить, список, поиск/фильтр) | Members, Trees, Waterings — добавление и списки; Search — поиск и фильтр. Dashboard и Reports — только показ итогов |
| 2–4 простых класса модели | `model/Member.java`, `model/Tree.java`, `model/Watering.java` (+ `model/Report.java` — итоги отчёта) |
| Один небольшой DAO-класс со всем JDBC и подключением | `db/GardenDAO.java` — единственное место с `Connection`, `PreparedStatement`, `ResultSet` |
| Классы-контроллеры | `controller/*Controller.java`, по одному на FXML-файл |
| Проверка ввода до записи в базу | `service/GardenService.java` (`required`, `email`, `pastDate`, `liters`); тесты `GardenServiceTest` |
| Понятные сообщения об ошибках | `controller/Messages.java`: ошибка ввода — красный текст под формой, ошибка базы — окно с объяснением (`GardenDAO.error`, коды SQLState 23505, 23503, 28P01, 3D000, 08xxx) |

## Чего не должно быть
| Запрет | Как соблюдено |
|--------|---------------|
| Иерархии наследования | только обязательные `extends Application` и два класса исключений `extends RuntimeException` |
| Хранимые процедуры, транзакции | нет; каждый запрос — одна команда в режиме autocommit |
| Сложные join, больше 1–3 таблиц | 3 таблицы (`schema.sql`); join только «полив → дерево → участник», чтобы показать имена |
| Сложное оформление и анимация | `garden.css` — несколько цветов поверх стандартного вида JavaFX, без анимаций |
| Вход по паролю, роли | нет: приложение открывается сразу |

## На что стоит обратить внимание
- Вкладок 6, а в задании «3–5 форм». Формы ввода — Members, Trees, Waterings (3), форма поиска — Search (4); Dashboard и Reports только показывают итоги. Если преподаватель считает строго, можно показывать Dashboard и Reports как дополнительную часть.
- Удаление участника или дерева сначала спрашивает подтверждение; при удалении дерева удаляются и его поливы (`ON DELETE CASCADE`).

## Что сдавать
- Папка `capstone` без `target/` и без `db.properties` (там пароль), то есть zip из git.
- `README.md` — установка PostgreSQL, запуск, тесты, сценарий показа на 5 минут.
- `docs/MANUAL_TEST.md` — пройти перед сдачей.
