# Garden Registry — Capstone Project («Programming Java»)

Небольшое приложение на **JavaFX + FXML + PostgreSQL (JDBC)**: участники садового сообщества, деревья, которые они посадили, и каждый полив.
Сделано строго по заданию: одно окно, 4 формы на FXML, 3 класса модели, один DAO-класс со всеми запросами, проверка ввода, понятные сообщения об ошибках. Без входа по паролю, без наследования, без транзакций.

## Формы (вкладки окна)
| Вкладка | Что делает |
|---------|-----------|
| **Members** | добавить участника (имя, email), список всех, удалить выбранного |
| **Trees** | посадить дерево (вид, место, дата, кто посадил), список всех, удалить выбранное |
| **Waterings** | записать полив (дерево, кто, дата, литры), список всех поливов |
| **Search** | поиск деревьев по виду или месту и по тому, кто посадил; у выбранного дерева — история поливов и сколько литров всего |

## Слои
```
FXML (main, members, trees, waterings, search)   внешний вид окна
controller/*Controller.java                      события кнопок, вывод сообщений
service/GardenService.java                       проверка ввода до записи в базу
db/GardenDAO.java                                все JDBC-запросы (PreparedStatement с ?) и подключение
PostgreSQL: members, trees, waterings
```
Модель: `model/Member.java`, `model/Tree.java`, `model/Watering.java` — простые классы с геттерами.

## Проверка ввода и ошибки
- Имя, вид, место — обязательны, есть максимальная длина.
- Email — формат `name@example.com`, один email = один участник.
- Даты — не в будущем; полив не раньше даты посадки.
- Литры — число от 0,1 до 100, можно с запятой (`2,5`).
- Ошибка ввода пишется красным под формой, в базу ничего не уходит.
- Ошибка базы показывается окном с понятным текстом, например «This email is already used by another member.» или «It is still used by other records… Delete those first.» (нельзя удалить участника, у которого есть деревья).

## Установка PostgreSQL на Windows (один раз)
1. Скачай установщик: https://www.postgresql.org/download/windows/ → «Download the installer».
2. Устанавливай с настройками по умолчанию (PostgreSQL Server, pgAdmin 4, Command Line Tools). Порт **5432**.
3. На шаге Password придумай пароль для пользователя `postgres` и запиши его.
4. Создай базу: открой **pgAdmin 4** → Servers → PostgreSQL → правой кнопкой **Databases → Create → Database…** → имя `garden_registry` → Save.
   Или в `cmd`:
   ```
   "C:\Program Files\PostgreSQL\16\bin\psql.exe" -U postgres -c "CREATE DATABASE garden_registry;"
   ```
5. В папке `capstone` скопируй `db.properties.example` в `db.properties` и впиши свой пароль в `db.password=`.

Таблицы приложение создаёт само при запуске (`src/main/resources/kg/ec/garden/schema.sql`). Для демонстрации можно загрузить примерные данные:
```
"C:\Program Files\PostgreSQL\16\bin\psql.exe" -U postgres -d garden_registry -f sample-data.sql
```

## Запуск
Нужны JDK 21 (или новее) и Maven.
1. VS Code → File → Open Folder → папка `capstone` (где `pom.xml` этого приложения).
2. Запуск: `mvn javafx:run`
3. Или один файл: `mvn clean package`, потом `java -jar target/garden-registry-app.jar` (запускать из папки `capstone`, чтобы нашёлся `db.properties`).

## Тесты
`mvn clean verify` — 12 тестов:
- `GardenServiceTest` — все проверки ввода (база не нужна);
- `GardenDAOTest` — настоящие запросы к PostgreSQL: добавление, списки, поиск (в том числе `'` и `%` в тексте поиска), удаление, повторный email, неверный пароль, выключенный сервер.

Для `GardenDAOTest` создай базу `garden_registry_test` (как в шаге 4). Тесты очищают её, поэтому не указывай рабочую базу. Если пароль не `postgres`:
```
mvn clean verify -Dtest.db.password=ТВОЙ_ПАРОЛЬ
```
Без PostgreSQL эти тесты пропускаются (Skipped).

## Что проверено вручную
Добавление участников (неверный email и повторный email дают сообщения), посадка деревьев (без выбранного участника — сообщение), полив (литры «two» — сообщение, «2,5» — сохранено), поиск «yard» и история поливов, попытка удалить участника, у которого есть деревья, — понятная ошибка.
