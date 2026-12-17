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
