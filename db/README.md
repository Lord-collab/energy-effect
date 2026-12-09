# Модуль СУБД (MariaDB)

Каталог содержит всю работу с базой данных: схему, представления, функции,
хранимые процедуры, триггеры, индексы, наполнение и автотест целостности.

## Структура

```
db/
├── liquibase/             — changelog'и Liquibase: схема и наполнение
│   ├── changelog-master.xml   — схема, changeset'ы V1…V13
│   ├── changelog-seed.xml     — наполнение
│   ├── changelog/             — сами changeset'ы (formatted SQL)
│   └── liquibase.properties   — подключение к MariaDB
├── tests/
│   ├── smoke_test.sql     — 44 проверки целостности и работы процедур
│   └── v6_test.sql        — 20 проверок ролей, уведомлений и сводки
├── docs/
│   └── NORMALIZATION.md   — обоснование приведения схемы к 3НФ
└── deploy.ps1             — развёртывание базы через Liquibase
```

## Использование

```powershell
# Пересобрать базу с нуля: схема + наполнение
pwsh -File .\deploy.ps1 -Recreate

# Только схема, без наполнения
pwsh -File .\deploy.ps1 -Recreate -SkipSeed

# Докатить неприменённое, не удаляя базу
pwsh -File .\deploy.ps1
```

Имя базы и параметры подключения заданы в `liquibase/liquibase.properties`
(по умолчанию `energy_effect_practice` на `127.0.0.1:3306`). Liquibase ведёт
в базе таблицу `DATABASECHANGELOG` и применяет только то, чего в ней ещё нет,
поэтому повторный запуск ничего не ломает.

## Миграции через Liquibase

Схема и наполнение описаны в `liquibase/`: `changelog-master.xml` включает
changeset'ы `V1…V13` (таблицы, представления, функции, процедуры, триггеры,
индексы, пользователи СУБД), `changelog-seed.xml` — данные.

```powershell
cd liquibase
liquibase update          # схема
liquibase status          # что не применено
liquibase --changelog-file=changelog-seed.xml update   # данные
```

Подробности, команды для существующей базы и результаты сверки —
в `liquibase/README.md`.

## Пользователи СУБД и права

Миграция `V13__db_users.sql` создаёт три учётные записи и разделяет права:

| Пользователь | Права | Назначение |
|---|---|---|
| `energy_app` | `SELECT, INSERT, UPDATE, DELETE` + `EXECUTE` | рабочий сервер, без изменения структуры |
| `energy_ro` | `SELECT` + `EXECUTE` на функции расчёта | отчёты и чтение |
| `energy_admin` | `ALL PRIVILEGES` на базу | миграции, сиды, обслуживание |

Пароли — учебные (`EnergyApp_2026!`, `EnergyRo_2026!`, `EnergyAdmin_2026!`):
база слушает только `127.0.0.1`, перед публикацией их нужно сменить.
Сервер по умолчанию подключается как `energy_app`; переопределяется
переменными `DB_USER` и `DB_PASSWORD`.

Выдавать права может только администратор СУБД, поэтому Liquibase
подключается от `root` (по умолчанию без пароля) — см.
`liquibase/liquibase.properties`.

## Проверка

Функциональный тест `smoke_test.sql` рассчитан на **базу без наполнения**:
он сам создаёт свои фикстуры (уровни сложности, достижения, комнату),
поэтому при загруженных справочниках ожидаемые значения баллов отличались бы.
Порядок проверки:

```powershell
# 1. Пересоздать только схему
pwsh -File .\deploy.ps1 -Recreate -SkipSeed

# 2. Прогнать тест
mysql -u energy -penergy --default-character-set=utf8mb4 energy_effect_practice `
      -e "source ./tests/smoke_test.sql"

# 3. Вернуть рабочую базу с данными
pwsh -File .\deploy.ps1 -Recreate
```

Каждая проверка печатает `PASS` или `FAIL`; ожидаемый результат — **44 `PASS`**
и ни одного `FAIL`.

Дополнительно есть тест объектов миграции V6 (роли, уведомления, сводка для
преподавателя) — **20 `PASS`**:

```powershell
mysql -u energy -penergy --default-character-set=utf8mb4 energy_effect_practice `
      -e "source ./tests/v6_test.sql"
```

`v6_test.sql` работает и на заполненной базе, и на чистой схеме — свой
фикстур он создаёт и удаляет сам.

## Демонстрационные учётные записи

| Логин | Роль | Пароль | Назначение |
|-------|------|--------|------------|
| `demo` | PLAYER | `demo-demo` | игрок с полной историей сессий |
| `anna` | PLAYER | `demo-anna` | сильный игрок (91 % ответов) |
| `ivan` | PLAYER | `demo-ivan` | начинающий игрок (49 % ответов) |
| `olga` | PLAYER | `demo-olga` | игрок с прохождением симулятора |
| `teacher` | TEACHER | `demo-teacher` | доступ к сводке по обучающимся |
| `admin` | ADMIN | `demo-admin` | полный доступ к админ-разделам |

Пароли хранятся в виде BCrypt-хешей (стоимость 10) — открытых паролей в базе нет.

## Состав объектов

| Тип объекта | Количество |
|-------------|-----------|
| Таблицы | 28 |
| Представления | 9 |
| Функции | 5 |
| Хранимые процедуры | 4 |
| Триггеры | 12 |
| Индексы (включая внешние ключи) | 78 |

### Что добавлено миграцией V6

| Объект | Назначение |
|--------|-----------|
| Таблица `role` | Справочник ролей `PLAYER` / `TEACHER` / `ADMIN` |
| `player.role_id` → `role(id)` | FK, значение по умолчанию — `PLAYER` |
| Таблица `notification` | Уведомления: `kind`, `title`, `body`, `is_read`, `read_at` |
| `v_unread_notifications` | Непрочитанные уведомления (экран «Центр уведомлений») |
| `v_teacher_overview` | Сводка по обучающимся: прогресс, точность, слабейшая категория, рекомендуемая тема |
| `trg_player_level_notify` | AFTER UPDATE `player` — уведомление о новом уровне |
| `trg_achievement_notify` | AFTER INSERT `player_achievement` — уведомление о достижении |
| `idx_notification_player_read` | Индекс `(player_id, is_read)` — выборка непрочитанных |

### Что добавлено миграцией V7

| Объект | Назначение |
|--------|-----------|
| Функция `fn_search_vector` | Собирает поисковый текст: вопрос + разбор + тема + категория |
| Колонка `question.search_vector` | Поисковый вектор вопроса |
| `ft_question_search_vector` | Полнотекстовый индекс по вектору |
| `trg_question_search_vector_ins` | BEFORE INSERT `question` — заполняет вектор |
| `trg_question_search_vector_upd` | BEFORE UPDATE `question` — пересчитывает вектор |

MariaDB не поддерживает тип `tsvector`, поэтому полнотекстовый поиск
реализован через составную текстовую колонку и FULLTEXT-индекс — это
эквивалент поиска по ключевым словам с учётом темы и категории вопроса.

## Замечания по диалекту

Скрипты написаны под **MariaDB 11.4**. Отличия от PostgreSQL, которые
пришлось учесть:

* `AUTO_INCREMENT` вместо `SERIAL` / `GENERATED … AS IDENTITY`;
* `DATETIME` вместо `TIMESTAMP WITH TIME ZONE`;
* `JSON` (проверяется как текст) вместо `JSONB`;
* `ENUM(...)` вместо пользовательского типа `CREATE TYPE`;
* `CHECK`-ограничения **проверяются** (enforced), а не игнорируются;
* `JSON_TABLE()` доступен, оконные функции и CTE поддерживаются;
* в триггере нельзя изменять ту же таблицу, к которой он привязан, —
  поэтому уровень игрока считается в `BEFORE UPDATE`.
