# Архитектура Garden Registry

## Слои
| Слой | Пакет | Что делает | Чего не делает |
|------|-------|-----------|----------------|
| UI | `kg.ecla.garden.controller` + `resources/kg/ecla/garden/*.fxml` | показывает формы, реагирует на кнопки, выводит сообщения | не пишет SQL, не проверяет правила |
| Бизнес-логика | `kg.ecla.garden.service` | проверяет ввод, вход и блокировку (`AuthService`), шифрует и расшифровывает email и место, считает отчёты, читает и пишет CSV | не знает про окна |
| Данные | `kg.ecla.garden.db` | открывает соединение, выполняет запросы (`PreparedStatement`) | не проверяет, что ввёл пользователь |
| Безопасность | `kg.ecla.garden.security` | PBKDF2-хеш пароля (`PasswordHasher`), AES-GCM для столбцов (`FieldCipher`), кто вошёл и его ключ (`Session`) | не ходит в базу |
| Друзья (сеть) | `kg.ecla.garden.community` (+ `game`, `ui`) | комната по сети с кодом (`LanRoom`), звонок (`VoiceCall`), правила 5 игр и их доски; перенесено из Tree Community | не ходит в базу, ничего не сохраняет |
| Модель | `kg.ecla.garden.model` | простые классы `Member`, `Tree`, `Watering`, `Report` | без логики и наследования |

## Как проходит одно действие (пример: «Add member»)
1. `members.fxml`: кнопка `Add member` → `onAction="#onAdd"`.
2. `MembersController.onAdd()` берёт текст из полей и вызывает `service.addMember(name, email)`.
3. `GardenService.addMember` проверяет имя и email. Если ошибка — `ValidationException("Email must look like name@example.com.")`.
4. Сервис проверяет, что такого email ещё нет, и шифрует его (`FieldCipher`, AES-GCM). Затем `GardenDAO.addMember` выполняет `INSERT INTO members (name, email) VALUES (?, ?) RETURNING id`.
5. Если email уже есть, сервис бросает `ValidationException("This email is already used by Edo.")` ещё до базы.
6. Контроллер ловит исключение и показывает текст красным под формой (`Messages.show`), а ошибку базы — ещё и окном.

## Файлы FXML и контроллеры
| FXML | Контроллер | Форма |
|------|-----------|-------|
| `setup.fxml` | `SetupController` | первый запуск: создать аккаунт |
| `login.fxml` | `LoginController` | вход, сообщение о блокировке |
| `main.fxml` | `MainController` | окно, вкладки, напоминание о поливе, Log out |
| `dashboard.fxml` | `DashboardController` | цифры, графики, «Needs water» |
| `members.fxml` | `MembersController` | участники: добавить, изменить, фильтр, удалить, импорт CSV |
| `trees.fxml` | `TreesController` | деревья: посадить, изменить, удалить |
| `waterings.fxml` | `WateringsController` | поливы |
| `search.fxml` | `SearchController` | поиск, история поливов, экспорт CSV |
| `reports.fxml` | `ReportsController` | отчёт за период, экспорт |
| `friends.fxml` | `FriendsController` | комната (Open a room / Join), чат, звонок, игры |

## Вкладка Friends
`FriendsController` реализует `LanRoom.Listener`: сеть вызывает его из своего потока, а контроллер переносит каждое событие в окно через `Platform.runLater`. Игры — подклассы `NetGameView`: ход отправляется событием `GAME` (номер игры, вид события, значение), у второго игрока тот же код применяет ход к своей доске. Звук — отдельный `VoiceCall` (UDP), он стартует только после Accept.

## Почему так
- Один DAO-класс — так требует задание и так проще найти любой запрос.
- Проверки в сервисе, а не в контроллере — их можно тестировать без окна (`GardenServiceTest`).
- Новое соединение на каждый запрос (`try-with-resources`) — для одного пользователя это просто и надёжно: соединение никогда не «зависает».
- Сетевую часть не переписывали, а перенесли из первой версии проекта: она уже была проверена в двух окнах и покрыта тестами, а в оставшееся время новая реализация дала бы только новые ошибки.
