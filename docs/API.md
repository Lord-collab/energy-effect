# Карта REST API «ЭнергоЭффект»

Сервер — Ktor 3.6 (Netty), порт **8080** по умолчанию. Весь прикладной API
находится под префиксом `/api`, служебный маршрут проверки живости — `/health`.

## Авторизация

| Способ | Как |
|---|---|
| Регистрация | `POST /api/auth/register` → JWT |
| Вход | `POST /api/auth/login` → JWT |
| Гостевой вход | `POST /api/auth/guest` → JWT |

Токен — подписанный HMAC-SHA256 JWT. В `sub` лежит идентификатор игрока,
в claim `role` — код роли из таблицы `role`: `PLAYER`, `TEACHER`, `ADMIN`.
Запрос передаётся в заголовке `Authorization: Bearer <token>`.

Пароли хранятся как BCrypt-хеш (стоимость 10) с случайной солью.

Правильный вариант ответа клиенту **не отдаётся**: в `AnswerOptionDto.isCorrect`
всегда `false`, проверка ответа выполняет сервер по таблице `answer_option`.

## Маршруты

### Публичные

| Метод | Путь | Назначение |
|---|---|---|
| GET | `/health` | Проверка живости сервера и БД |
| POST | `/api/auth/register` | Регистрация игрока |
| POST | `/api/auth/login` | Вход по логину и паролю |
| POST | `/api/auth/guest` | Вход без регистрации |
| DELETE | `/api/auth/me` | Удаление собственного аккаунта (204 No Content) |

### Игрок (роль PLAYER, TEACHER, ADMIN)

| Метод | Путь | Назначение |
|---|---|---|
| GET | `/api/players/me` | Профиль текущего игрока |
| GET | `/api/categories` | Категории тем со счётчиком вопросов |
| GET | `/api/categories/{id}/topics` | Темы категории |
| GET | `/api/questions/{id}` | Вопрос с вариантами (без правильного) |
| GET | `/api/achievements` | Список достижений |
| GET | `/api/players/me/achievements` | Достижения игрока |
| POST | `/api/sessions` | Начать викторину (режим `QUIZ` / `REVIEW` / `DAILY`, можно передать готовые `questionIds`) |
| GET | `/api/sessions/{id}` | Состояние сессии с вопросами |
| POST | `/api/sessions/{id}/answers` | Отправить ответ (проверка на сервере) |
| POST | `/api/sessions/{id}/finish` | Завершить сессию, начислить XP и монеты |
| GET | `/api/daily` | Ежедневный вызов: вопросы дня, прогресс, серия |
| POST | `/api/shop/jokers` | Купить джокер «50/50» за 200 монет (409: нет монет или уже 5) |
| POST | `/api/shop/jokers/use` | Списать джокер без подсказки (409: джокеров нет) |
| POST | `/api/shop/jokers/fifty/{questionId}` | «50/50»: сервер скрывает два неверных варианта (409: джокер не подходит) |
| GET | `/api/review/due` | Вопросы к повторению (SM-2) |
| GET | `/api/rooms` | Комнаты-уровни симулятора |
| GET | `/api/rooms/{id}/energy` | Энергопрофиль комнаты |
| GET | `/api/rooms/{id}/appliances` | Приборы комнаты |
| GET | `/api/rooms/{id}/saving-actions` | Доступные меры экономии |
| POST | `/api/rooms/{id}/simulations` | Открыть прохождение комнаты |
| GET | `/api/simulations/{id}` | Состояние симуляции |
| POST | `/api/simulations/{id}/steps` | Применить меру к прибору (409: превышен бюджет или лимит комфорта, мера уже применена) |
| DELETE | `/api/simulations/{id}/steps/{stepNo}` | Отменить применённую меру |
| POST | `/api/simulations/{id}/finish` | Завершить прохождение: оценка, XP, монеты |
| GET | `/api/players/me/stats` | Сводная статистика |
| GET | `/api/players/me/mastery` | Освоение категорий тем |
| GET | `/api/players/me/analytics` | Всё для экрана «Аналитика» |
| GET | `/api/players/me/progress-days` | Активность по дням (график) |
| GET | `/api/stats/progress-days` | То же, другой путь (совместимость с планом) |
| GET | `/api/leaderboard` | Таблица рекордов |
| GET | `/api/search` | Расширенный поиск по банку заданий |
| GET | `/api/search/facets` | Значения для фильтров поиска |
| GET | `/api/notifications` | Центр уведомлений |
| GET | `/api/notifications/unread-count` | Счётчик для бейджа |
| POST | `/api/notifications/{id}/read` | Пометить прочитанным |
| POST | `/api/notifications/read-all` | Пометить все прочитанными |

### Преподаватель и администратор (роль TEACHER / ADMIN)

Доступ к разделу закрыт аутентификатором `auth-staff`: при роли `PLAYER`
сервер отвечает **403 Forbidden**.

Чтение и экспорт доступны обеим ролям. Создание, изменение, удаление и
импорт — только `ADMIN`; преподавателю на такие запросы сервер отвечает
**403 Forbidden** (сообщение «Изменять контент может только администратор»).

| Метод | Путь | Назначение | Роль |
|---|---|---|---|
| GET | `/api/admin/students` | Сводка по обучающимся (`v_teacher_overview`) | TEACHER/ADMIN |
| GET | `/api/admin/topics` | Список тем | TEACHER/ADMIN |
| POST | `/api/admin/topics` | Создание темы | ADMIN |
| PUT/DELETE | `/api/admin/topics/{id}` | Изменение и удаление темы | ADMIN |
| GET | `/api/admin/questions` | Список вопросов | TEACHER/ADMIN |
| POST | `/api/admin/questions` | Создание вопроса | ADMIN |
| PUT/DELETE | `/api/admin/questions/{id}` | Изменение и удаление вопроса | ADMIN |
| GET | `/api/admin/appliances` | Список приборов | TEACHER/ADMIN |
| POST | `/api/admin/appliances` | Создание прибора | ADMIN |
| PUT/DELETE | `/api/admin/appliances/{id}` | Изменение и удаление прибора | ADMIN |
| GET | `/api/admin/actions` | Список мер экономии | TEACHER/ADMIN |
| POST | `/api/admin/actions` | Создание меры | ADMIN |
| PUT/DELETE | `/api/admin/actions/{id}` | Изменение и удаление меры | ADMIN |
| GET | `/api/admin/achievements` | Список достижений | TEACHER/ADMIN |
| POST | `/api/admin/achievements` | Создание достижения | ADMIN |
| PUT/DELETE | `/api/admin/achievements/{id}` | Изменение и удаление достижения | ADMIN |
| GET | `/api/admin/export/{resource}` | Выгрузка данных | TEACHER/ADMIN |
| POST | `/api/admin/import/questions` | Загрузка вопросов из JSON | ADMIN |
| POST | `/api/admin/import/csv/appliances` | Импорт приборов из CSV | ADMIN |
| GET | `/api/admin/report/teacher` | Отчёт преподавателя (агрегированная статистика) | TEACHER/ADMIN |

В `GET /api/admin/questions` преподаватель видит правильный вариант ответа
(в отличие от игрового `GET /api/questions/{id}`).

## Поиск

```
GET /api/search?q=&topic=&category=&type=&difficulty=&appliance=&action=&tag=&limit=&offset=
```

| Параметр | Значение |
|---|---|
| `q` | Ключевые слова — полнотекстовый индекс по `question.search_vector` |
| `topic` | id темы |
| `category` | id категории тем |
| `type` | `ONE_CHOICE` / `MULTI_CHOICE` / `TRUE_FALSE` / `NUMERIC` |
| `difficulty` | id уровня сложности |
| `appliance` | id бытового прибора |
| `action` | id меры энергосбережения |
| `tag` | код тега |
| `limit`, `offset` | постраничная выдача (по умолчанию 50) |

Связи «вопрос ↔ прибор» в схеме нет, поэтому фильтр по прибору и по мере
сводится через сопоставление категорий прибора и темы
(см. `SearchRepository.CATEGORY_TO_TOPIC_CATEGORY`).

## Ежедневный вызов и джокеры

```json
GET /api/daily
{
  "date": "2026-10-28",
  "target": 5,
  "answeredToday": 2,
  "completed": false,
  "questionIds": [143, 42, 80, 118, 7]
}
```

Набор и порядок вопросов задаёт представление `v_daily_questions`: они
зависят от даты, но внутри дня одинаковы. Клиент передаёт `questionIds`
в `POST /api/sessions` с `mode: "DAILY"`, поэтому дневная сессия всегда
ровно из этих вопросов. Серия дней приходит в `streakDays` из
`GET /api/players/me/stats` и считается функцией `fn_streak_days`.

```json
POST /api/shop/jokers
{ "coins": 300, "jokers": 1, "price": 200, "purchased": true }

POST /api/shop/jokers/fifty/143
{ "hiddenOptionIds": [2, 3], "jokers": 0, "used": true }
```

Джокер «50/50» списывается только вместе с подсказкой: для числового
вопроса или вопроса без неверных вариантов сервер отвечает `409` и баланс
не меняет. Цена и лимит (5 штук) проверяются процедурой `sp_buy_joker`.

## Экспорт и импорт

Выгрузка отдаётся файлом с заголовком `Content-Disposition`:

```
GET /api/admin/export/questions.csv     # банк заданий
GET /api/admin/export/questions.json
GET /api/admin/export/players.csv       # игроки и их статистика
GET /api/admin/export/stats.json        # сводка по обучающимся
```

Формат можно задать и параметром запроса: `?format=csv`.

Импорт вопросов принимает JSON. Тема и сложность указываются **кодами**,
чтобы файл переносился между базами:

```json
{
  "questions": [
    {
      "topicCode": "LAMP_TYPES",
      "difficultyLevelNo": 1,
      "questionType": "TRUE_FALSE",
      "questionText": "Энергосбережение снижает расход ресурсов.",
      "explanation": "Верно.",
      "options": [
        { "position": 1, "optionText": "Верно", "isCorrect": true },
        { "position": 2, "optionText": "Неверно", "isCorrect": false }
      ]
    }
  ]
}
```

Ответ содержит счётчики и список ошибок по каждому вопросу — неудачные
вопросы пропускаются, остальные импортируются.

## Помощник

Свободный вопрос к помощнику. Доступен только после входа. Навигацию сервер
разбирает по карте экранов, остальное ищет в базе и пересказывает бесплатная
LLM (если задан `LLM_API_KEY`).

```json
POST /api/assistant
{ "question": "почему холодильник много тратит" }

{
  "answer": "Холодильник тратит больше, если стоит рядом с плитой…",
  "action": null,
  "sources": [
    {
      "questionId": 27,
      "text": "Где хуже всего размещать холодильник?",
      "topicTitle": "Холодильник",
      "explanation": "Рядом с плитой, радиатором…"
    }
  ]
}
```

`answer = null` — модель не настроена или не ответила; клиент показывает
источники. `action` — экран для кнопки перехода: `simulator`, `quiz`,
`review`, `profile`, `search`, `reference`, `notifications`.

## Коды ответов

| Код | Когда |
|---|---|
| 200 | Успех |
| 201 | Создана сессия, тема, вопрос, прибор, мера, достижение |
| 400 | Некорректные данные или нарушение ограничений целостности (UNIQUE, FK, CHECK) |
| 401 | Токен недействителен или истёк |
| 403 | Недостаточно прав (не TEACHER/ADMIN; изменение контента — только ADMIN) |
| 404 | Объект не найден |
| 409 | Конфликт состояния (сессия завершена, нет монет или джокеров, мера уже применена) |
| 429 | Слишком много неудачных попыток входа (5 за 5 минут) |
| 500 | Внутренняя ошибка сервера (пишется в лог, ПДн не логируются) |

## Демонстрационные учётные записи

| Логин | Роль | Пароль |
|---|---|---|
| `demo` | PLAYER | `demo-demo` |
| `anna` | PLAYER | `demo-anna` |
| `ivan` | PLAYER | `demo-ivan` |
| `olga` | PLAYER | `demo-olga` |
| `teacher` | TEACHER | `demo-teacher` |
| `admin` | ADMIN | `demo-admin` |

## Примеры вызовов

```powershell
# Вход преподавателя
$token = (curl.exe -s -X POST http://127.0.0.1:8080/api/auth/login `
    -H "Content-Type: application/json" `
    -d '{"username":"teacher","password":"demo-teacher"}' | ConvertFrom-Json).token

# Поиск по ключевым словам
curl.exe -s "http://127.0.0.1:8080/api/search?q=лампа&type=ONE_CHOICE" `
    -H "Authorization: Bearer $token"

# Сводка по обучающимся
curl.exe -s http://127.0.0.1:8080/api/admin/students -H "Authorization: Bearer $token"

# Выгрузка банка заданий в CSV
curl.exe -s http://127.0.0.1:8080/api/admin/export/questions.csv -H "Authorization: Bearer $token"

# Ежедневный вызов и покупка джокера
curl.exe -s http://127.0.0.1:8080/api/daily -H "Authorization: Bearer $token"
curl.exe -s -X POST http://127.0.0.1:8080/api/shop/jokers -H "Authorization: Bearer $token"
```
