# Требования задания → где это в проекте

Задание Capstone Project «Programming Java» (обновлено 16 декабря 2026, полный текст — `Capstone_Project_Brief.pdf` на Moodle): Java 25, JavaFX, SQLite и JDBC.
Таблица показывает каждое требование, файл, где оно выполнено, и что ещё в работе.

## Приложение
| Требование | Состояние | Где |
|-----------|-----------|-----|
| Java 25, JavaFX | готово | `pom.xml`: `maven.compiler.release` 25, JavaFX 25; окно и 7 вкладок на FXML (`src/main/resources/kg/ecla/garden/*.fxml`) |
| SQLite через JDBC | готово | `db/GardenDAO.java`, драйвер `org.xerial:sqlite-jdbc`; файл `~/.garden-registry/garden.db` |
| `PreparedStatement` для каждого значения в SQL | готово | все запросы в `GardenDAO` — `?`-параметры (единственная константа без `?` — `PRAGMA user_version = 3`) |
| Две связанные таблицы с JOIN | готово | `trees.member_id → members.id`, `waterings.tree_id → trees.id`; JOIN в `searchTrees`, `getWaterings`, `thirstyTrees`, отчётах |
| Полный CRUD | готово | участники, деревья и поливы: добавить, список, изменить (клик по строке), удалить (с подтверждением); тесты `GardenDAOTest.editAndDeleteAWatering` и др. |
| Поиск | готово | вкладка Search: по виду или месту и по участнику; быстрый фильтр на вкладке Members |
| Проверка ввода | готово | `service/GardenService.java`; тесты `GardenServiceTest` |
| Отчёт | готово | вкладка Reports: период, график по неделям, итоги, экспорт CSV |
| Вход: первый аккаунт, экран входа, общее сообщение «Invalid username or password», PBKDF2 с солью, блокировка на 30 секунд после 5 ошибок, выход очищает данные и ключ | готово | `security/PasswordHasher`, `service/AuthService`, `setup.fxml`, `login.fxml`, кнопка Log out; подробно в [SECURITY.md](SECURITY.md); тесты `AuthServiceTest`, `PasswordHasherTest` |
| AES-GCM для двух чувствительных столбцов, ключ из пароля (только в памяти) | готово | `members.email`, `trees.location`; `security/FieldCipher`, ключ в `Session`, затирается при выходе; [SECURITY.md](SECURITY.md); тесты `FieldCipherTest`, `GardenDAOTest.emailAndLocationAreEncryptedInTheFile` |
| Резервная копия и восстановление в выбранный файл | готово | меню Database: `MainController.onBackup/onRestore`, `GardenDAO.backupTo/restoreFrom` (`VACUUM INTO`, проверка файла, `garden.db.before-restore`); тесты `BackupTest` |
| Сборка (§4.2): groupId `kg.ecla`, Maven wrapper в репозитории, `module-info.java` | готово | `pom.xml`, `mvnw`, `mvnw.cmd`, `.mvn/wrapper/`, `src/main/java/module-info.java` (`requires java.sql`, `org.xerial.sqlitejdbc`, `opens` для JavaFX) |
| Дополнительно: вкладка Friends из первой версии проекта (чат, звонок, 5 игр по локальной сети) | готово (1.1.0) | пакет `community`, `friends.fxml` + `FriendsController`; в базу не пишет, SQL нет; тесты `LanRoomTest`, `community/game/*Test`; [SECURITY.md](SECURITY.md) |
| Установщик .exe (jpackage), работает без Java, база в домашней папке | готово | `build-installer.ps1` (jpackage + WiX, своя Java внутри, установка без прав администратора, меню «Пуск» и ярлык); собирается на GitHub Actions `windows-2022`; база в `%USERPROFILE%\.garden-registry` |

## Что сдаётся
| Что | Состояние |
|-----|-----------|
| GitHub Release v1.0.0 с .exe | готово (версия 1.1.0 с вкладкой Friends выходит следующим релизом): [Release v1.0.0](https://github.com/edomamutov6-lab/tree-community/releases/tag/v1.0.0), `Garden.Registry-1.0.0.exe` (68 МБ) собран GitHub Actions на Windows и прикреплён 22 декабря |
| Репозиторий: README.md, исходники, .gitignore, AI_LOG.md; без `target/`, `.db` и паролей | готово: README (описание, скриншоты, сборка через wrapper, сборка установщика, таблицы), [AI_LOG.md](../AI_LOG.md) (запись на каждую сессию, 11 случаев ошибок ИИ), `.gitignore` (`target/`, `*.db`); ссылки на руководство и скринкаст добавятся после записи |
| UserGuide (PDF, 5–10 страниц, скриншоты) | готово: [docs/UserGuide.pdf](UserGuide.pdf), 10 страниц, исходник `docs/user-guide/` |
| Скринкаст 5–8 минут с голосом | записан: 6:53, 1080p, мой голос и субтитры; установка `.exe` (чистая Windows), первый аккаунт, неверный пароль, все функции, зашифрованные столбцы в DB Browser, backup и restore, код; загрузка на YouTube (по ссылке) — моя |
| Презентация 8–10 слайдов (один о работе с ИИ) и защита кода | готово: [docs/presentation/Presentation.pdf](presentation/Presentation.pdf), 10 слайдов, слайд 9 — ИИ |

## Ошибки базы → понятные сообщения
`controller/Messages.java`: ошибка ввода — красный текст под формой, ошибка базы — окно с объяснением.
`GardenDAO.error` переводит коды SQLite (`SQLITE_CONSTRAINT_UNIQUE`, `_FOREIGNKEY`, `_CHECK`, `SQLITE_CANTOPEN`, `SQLITE_BUSY`, `SQLITE_NOTADB`) в фразы; тесты `ErrorMessagesTest`.

## Итоговый чек-лист сдачи (Appendix B Brief)
| Пункт | Как проверено |
|-------|---------------|
| .exe ставится и работает на Windows без Java, база создаётся в домашней папке | сборка на GitHub Actions `windows-2022`; на ПК без Java — по [MANUAL_TEST.md](MANUAL_TEST.md), раздел «Установщик: чистый ПК без Java» |
| Первый запуск просит аккаунт; вход обязателен; неверные пароли; блокировка | `AuthServiceTest` (14 тестов), ручная проверка |
| Чувствительные столбцы нечитаемы в просмотрщике базы | `GardenDAOTest.emailAndLocationAreEncryptedInTheFile`, скриншот `screenshots/22-encrypted-columns.png` |
| Backup и restore работают из программы | меню Database; `BackupTest` (5 тестов) |
| Весь SQL — `PreparedStatement` с `?` | `GardenDAO`; `GardenDAOTest.sqlTypedIntoAFormIsSavedAsPlainText` |
| Активная история, README, AI_LOG.md, Release v1.0.0 с .exe | 190+ коммитов с 7 декабря; [README](../README.md), [AI_LOG.md](../AI_LOG.md); релиз v1.0.0 опубликован 22 декабря |
| Нет `target/`, `.db` и паролей в репозитории | `.gitignore`: `target/`, `*.db`; пароль нигде не пишется (`AuthServiceTest.thePasswordItselfIsNeverInTheFile`) |
| Руководство (PDF), ссылка на скринкаст и слайды на Moodle | [UserGuide.pdf](UserGuide.pdf), [Presentation.pdf](presentation/Presentation.pdf); ссылка на скринкаст — после записи |
| Могу объяснить вход, шифрование, работу с базой и backup | [SECURITY.md](SECURITY.md), [DATABASE.md](DATABASE.md), [ARCHITECTURE.md](ARCHITECTURE.md) |
