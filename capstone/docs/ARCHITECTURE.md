# Архитектура Garden Registry

## Слои
| Слой | Пакет | Что делает | Чего не делает |
|------|-------|-----------|----------------|
| UI | `kg.ec.garden.controller` + `resources/kg/ec/garden/*.fxml` | показывает формы, реагирует на кнопки, выводит сообщения | не пишет SQL, не проверяет правила |
| Бизнес-логика | `kg.ec.garden.service` | проверяет ввод, считает отчёты, читает и пишет CSV | не знает про окна |
| Данные | `kg.ec.garden.db` | открывает соединение, выполняет запросы (`PreparedStatement`) | не проверяет, что ввёл пользователь |
| Модель | `kg.ec.garden.model` | простые классы `Member`, `Tree`, `Watering`, `Report` | без логики и наследования |

## Как проходит одно действие (пример: «Add member»)
1. `members.fxml`: кнопка `Add member` → `onAction="#onAdd"`.
2. `MembersController.onAdd()` берёт текст из полей и вызывает `service.addMember(name, email)`.
3. `GardenService.addMember` проверяет имя и email. Если ошибка — `ValidationException("Email must look like name@example.com.")`.
4. Если всё верно — `GardenDAO.addMember` выполняет `INSERT INTO members (name, email) VALUES (?, ?) RETURNING id`.
5. Если email уже есть, SQLite отвечает кодом `SQLITE_CONSTRAINT_UNIQUE`, DAO превращает его в `DataException("... This email is already used by another member.")`.
6. Контроллер ловит исключение и показывает текст красным под формой (`Messages.show`), а ошибку базы — ещё и окном.

## Файлы FXML и контроллеры
| FXML | Контроллер | Форма |
|------|-----------|-------|
| `main.fxml` | `MainController` | окно, вкладки, напоминание о поливе |
| `dashboard.fxml` | `DashboardController` | цифры, графики, «Needs water» |
| `members.fxml` | `MembersController` | участники: добавить, изменить, фильтр, удалить, импорт CSV |
| `trees.fxml` | `TreesController` | деревья: посадить, изменить, удалить |
| `waterings.fxml` | `WateringsController` | поливы |
| `search.fxml` | `SearchController` | поиск, история поливов, экспорт CSV |
| `reports.fxml` | `ReportsController` | отчёт за период, экспорт |

## Почему так
- Один DAO-класс — так требует задание и так проще найти любой запрос.
- Проверки в сервисе, а не в контроллере — их можно тестировать без окна (`GardenServiceTest`).
- Новое соединение на каждый запрос (`try-with-resources`) — для одного пользователя это просто и надёжно: соединение никогда не «зависает».
