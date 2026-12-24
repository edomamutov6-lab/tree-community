# Ручная проверка (чек-лист)

Перед сдачей пройди по списку. Каждая строка — одно действие и что должно получиться.

## Запуск
- [ ] `mvn javafx:run` открывает окно «Garden Registry», внизу «Connected to ...».
- [ ] Файл базы испорчен (например, в `garden.db` записан текст) → окно «Cannot open the database» с понятной причиной.

## Members
- [ ] Пустое имя → «Name is required.»
- [ ] Email `edo.mail.kg` → «Email must look like name@example.com.»
- [ ] Тот же email второй раз → окно «This email is already used by another member.»
- [ ] Клик по строке → поля заполнены, «Save changes» активна.
- [ ] Фильтр «ur» → видны только подходящие, счётчик «2 of 5».
- [ ] Import from CSV… → `members-import-example.csv` → 2 добавлены, 2 пропущены с причиной.
- [ ] Delete selected member → окно «Please confirm»; Cancel → участник остался.
- [ ] Удалить участника с деревьями → «Delete those first.»

## Trees
- [ ] Без «Planted by» → «Choose who planted the tree.»
- [ ] Дата в будущем → «can't be in the future.»
- [ ] Изменить дату посадки позже первого полива → понятная ошибка.
- [ ] Delete selected tree → окно говорит, что поливы удалятся тоже; OK → дерево и его поливы исчезли.

## Waterings
- [ ] Литры `two` → «Liters must be a number…»; `0` → «more than 0»; `2,5` → сохранено.
- [ ] Дата раньше посадки → «can't be watered before that.»

## Search
- [ ] `apple` → только яблони; выбрать дерево → история поливов и сумма литров.
- [ ] `x' OR '1'='1` → ничего не найдено, без ошибки.
- [ ] Export CSV… → файл открывается в Excel.

## Dashboard и Reports
- [ ] Цифры и два графика заполнены (после `sample-data.sql`).
- [ ] Water selected tree → открылась форма полива с этим деревом; после сохранения число на плашке уменьшилось.
- [ ] Reports: «с» позже «по» → «"From" must be on or before "To".»
- [ ] Export report… → файл с итогами.

## Вход
- [ ] Первый запуск (нет `garden.db`): форма Create account; пароль `short` → «at least 8 characters»; разные пароли → «different».
- [ ] Аккаунт создан → сразу открываются вкладки, вверху «Logged in as …» и **Log out**.
- [ ] Log out → подтверждение → экран входа с текстом «You have logged out.»
- [ ] Неверный пароль (и неверное имя) → «Invalid username or password. 4 attempts left», потом 3, 2, 1.
- [ ] Пятый неверный → «Login is locked for 30 seconds, until …»; правильный пароль во время блокировки не пускает; перезапуск приложения тоже.
- [ ] Через 30 секунд правильный пароль пускает.

## Поливы
- [ ] Клик по поливу → форма «Edit watering #…», поменяй литры → Save changes → в таблице новое значение.
- [ ] Delete selected watering → подтверждение → полив исчез, цифры Dashboard изменились.

## Резервная копия
- [ ] Database → Back up... → сохрани файл → окно «Backup saved».
- [ ] Удали участника, затем Database → Restore from backup... → выбери файл → подтверждение → экран входа «Backup restored…» → войди → участник на месте.
- [ ] Restore с текстовым файлом → «not a SQLite database», данные не изменились.

## Friends (два окна: обычный ярлык и Second Account)
- [x] Окно 1: Open a room → видны IP, порт 5555 и код. Окно 2: 127.0.0.1 + код → Join → обе стороны пишут «connected».
- [x] Неверный код → «wrong code», соединения нет.
- [x] Чат в обе стороны; пустое сообщение не отправляется.
- [x] Крестики-нолики до победы, Connect Four, камень-ножницы-бумага, Dots and Boxes, Memory: ход в одном окне сразу виден в другом.
- [x] Call → у второго «is calling you» → Accept → Hang up. Звука в контейнере без микрофона нет: программа пишет об этом и не падает. Звук между двумя ПК — проверить на занятии.
- [x] Leave и Log out закрывают комнату, у второго «left».
(Проверено 24 декабря в двух окнах, скриншот `screenshots/23-friends-two-windows.png`.)

## Шифрование
- [ ] Добавь участника с email → в DB Browser for SQLite в `members.email` значение `v1:...`, в приложении — обычный email.
- [ ] Посади дерево → `trees.location` тоже `v1:...`; поиск по месту на вкладке Search находит его.
- [ ] Загрузи `sample-data.sql` → после входа все email и места стали `v1:...`.
- [ ] Тот же email второму участнику → «This email is already used by …».

## Установщик: чистый ПК без Java (Brief §4.4)
- [ ] Скачай .exe (артефакт `garden-registry-installer` в GitHub Actions или Release v1.0.0), запусти: без прав администратора, можно выбрать папку.
- [ ] В меню «Пуск» и на рабочем столе есть Garden Registry, у окна значок с деревом.
- [ ] Первый запуск: форма Create account; база появилась в `%USERPROFILE%\.garden-registry\garden.db`.
- [ ] Добавь участника, закрой программу, открой снова: сначала окно входа, после входа участник на месте.
- [ ] Удаление через Параметры → Приложения: программа удалена, папка `.garden-registry` с данными осталась.
- [ ] Установи снова: после входа старые данные на месте (база в домашней папке, а не в папке программы).
- [ ] Проверь на другом пользователе Windows (или на ПК без Java): `java -version` в cmd пишет «не является командой», а программа всё равно запускается.

### Результат: чистая Windows Server 2022 (GitHub Actions), 23 декабря
Для скринкаста установщик `Garden.Registry-1.0.0.exe` из релиза v1.0.0 был запущен на чистой виртуальной машине Windows Server 2022 в GitHub Actions, экран записан.
- [x] Мастер установки прошёл без прав администратора, папка по умолчанию `%LOCALAPPDATA%\Garden Registry`.
- [x] Появились ярлык на рабочем столе и пункт `Garden Registry` в меню «Пуск».
- [x] Первый запуск с ярлыка открыл форму Create account, база создана в `%USERPROFILE%\.garden-registry\garden.db`.
- [ ] На той машине Java уже установлена, поэтому пункт «ПК без Java» ею не проверен (программа берёт свою Java из папки установки).
