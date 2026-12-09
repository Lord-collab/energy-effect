-- ============================================================================
-- analytical_queries.sql — аналитические запросы курсового проекта
-- Проект «ЭнергоЭффект», СУБД MariaDB 11.4
--
-- Эти запросы используются в пояснительной записке (раздел 3.1) как
-- примеры аналитической обработки данных средствами СУБД:
--   • оконные функции RANK(), LAG(), SUM() OVER ();
--   • рекурсивный CTE;
--   • обобщённые табличные выражения.
--
-- Запуск:
--   mysql -u energy -penergy --default-character-set=utf8mb4 energy_effect \
--         -e "source ./docs/analytical_queries.sql"
-- ============================================================================

SET NAMES utf8mb4;
SET time_zone = '+03:00';

-- ----------------------------------------------------------------------------
-- ЗАПРОС 1. ТОП-10 ИГРОКОВ — оконная функция RANK() OVER
--   Место в рейтинге считается прямо в СУБД, а не в приложении.
-- ----------------------------------------------------------------------------
SELECT 'ЗАПРОС 1. Топ-10 игроков (RANK() OVER)' AS "Запрос";

SELECT
    RANK() OVER (ORDER BY p.xp DESC, p.coins DESC) AS rank_no,
    p.username,
    r.code                                          AS role_code,
    p.level_no,
    p.xp,
    p.coins,
    COALESCE(SUM(pa.is_correct), 0)                 AS correct_answers,
    COUNT(pa.id)                                    AS total_answers
FROM player p
JOIN role r ON r.id = p.role_id
LEFT JOIN player_answer pa
       ON pa.session_id IN (SELECT id FROM game_session WHERE player_id = p.id)
GROUP BY p.id, p.username, r.code, p.level_no, p.xp, p.coins
ORDER BY rank_no
LIMIT 10;

-- ----------------------------------------------------------------------------
-- ЗАПРОС 2. УЗКИЕ МЕСТА ПО КАТЕГОРИЯМ — оконная функция LAG() OVER
--   Сравниваем освоение каждой категории с предыдущей в рейтинге игрока:
--   так видно, где просадка, а где — рост.
-- ----------------------------------------------------------------------------
SELECT 'ЗАПРОС 2. Узкие места по категориям (LAG() OVER)' AS "Запрос";

WITH mastery AS (
    SELECT
        cm.player_id,
        cm.category_title,
        cm.mastery_pct,
        LAG(cm.mastery_pct) OVER (
            PARTITION BY cm.player_id ORDER BY cm.mastery_pct
        ) AS prev_mastery_pct,
        ROW_NUMBER() OVER (
            PARTITION BY cm.player_id ORDER BY cm.mastery_pct ASC, cm.category_title
        ) AS weakness_rank
    FROM v_category_mastery cm
)
SELECT
    p.username,
    m.category_title,
    m.mastery_pct,
    m.prev_mastery_pct,
    ROUND(m.mastery_pct - COALESCE(m.prev_mastery_pct, m.mastery_pct), 2) AS delta_pct,
    CASE
        WHEN m.weakness_rank = 1 THEN 'слабейшая категория'
        WHEN m.mastery_pct - COALESCE(m.prev_mastery_pct, m.mastery_pct) < 0 THEN 'просадка'
        ELSE 'рост'
    END AS assessment
FROM mastery m
JOIN player p ON p.id = m.player_id
WHERE p.username IN ('ivan', 'olga')
ORDER BY p.username, m.weakness_rank
LIMIT 20;

-- ----------------------------------------------------------------------------
-- ЗАПРОС 3. ДО И ПОСЛЕ В СИМУЛЯТОРЕ — SUM() OVER ()
--   Нарастающий итог экономии по шагам: сколько кВт·ч и рублей накоплено
--   к каждому шагу и каков эффект относительно исходного потребления.
-- ----------------------------------------------------------------------------
SELECT 'ЗАПРОС 3. До и после в симуляторе (SUM() OVER)' AS "Запрос";

WITH steps AS (
    SELECT
        gs.player_id,
        ss.session_id,
        ss.step_no,
        ss.kwh_before,
        ss.kwh_after,
        ss.saving_kwh,
        ss.saving_rub,
        SUM(ss.saving_kwh) OVER (
            PARTITION BY ss.session_id ORDER BY ss.step_no
        ) AS total_saving_kwh,
        SUM(ss.saving_rub) OVER (
            PARTITION BY ss.session_id ORDER BY ss.step_no
        ) AS total_saving_rub
    FROM simulation_step ss
    JOIN game_session gs ON gs.id = ss.session_id
    WHERE gs.mode = 'SIMULATION'
)
SELECT
    p.username,
    s.session_id,
    s.step_no,
    s.kwh_before,
    s.kwh_after,
    ROUND(s.kwh_before - s.kwh_after, 3)        AS step_saving_kwh,
    ROUND(s.total_saving_kwh, 3)                AS total_saving_kwh,
    ROUND(s.total_saving_rub, 2)                AS total_saving_rub,
    ROUND(100 * (s.kwh_before - s.kwh_after) / s.kwh_before, 2) AS saving_pct
FROM steps s
JOIN player p ON p.id = s.player_id
ORDER BY s.session_id, s.step_no;

-- ----------------------------------------------------------------------------
-- ЗАПРОС 4. ДИНАМИКА ПО ДНЯМ — рекурсивный CTE
--   Рекурсивный CTE строит непрерывный ряд дат (включая дни без активности),
--   чтобы на графике не было разрывов. Те же данные отдаёт
--   GET /api/stats/progress-days.
-- ----------------------------------------------------------------------------
SELECT 'ЗАПРОС 4. Динамика по дням (рекурсивный CTE)' AS "Запрос";

WITH RECURSIVE days AS (
    SELECT DATE_SUB(CURDATE(), INTERVAL 6 DAY) AS day
    UNION ALL
    SELECT DATE_ADD(day, INTERVAL 1 DAY) FROM days WHERE day < CURDATE()
),
answers AS (
    SELECT DATE(pa.answered_at) AS day,
           COUNT(*)             AS answers,
           SUM(pa.is_correct)   AS correct
    FROM player_answer pa
    JOIN game_session gs ON gs.id = pa.session_id
    WHERE gs.player_id = 1
    GROUP BY DATE(pa.answered_at)
),
sessions AS (
    SELECT DATE(finished_at) AS day, SUM(xp_earned) AS xp_earned
    FROM game_session
    WHERE player_id = 1 AND status = 'FINISHED'
    GROUP BY DATE(finished_at)
)
SELECT
    d.day                                             AS day,
    COALESCE(a.answers, 0)                            AS answers,
    COALESCE(a.correct, 0)                            AS correct,
    ROUND(100 * COALESCE(a.correct, 0) / NULLIF(a.answers, 0), 2) AS accuracy_pct,
    COALESCE(s.xp_earned, 0)                          AS xp_earned
FROM days d
LEFT JOIN answers  a ON a.day = d.day
LEFT JOIN sessions s ON s.day = d.day
ORDER BY d.day;

-- ----------------------------------------------------------------------------
-- ЗАПРОС 5. РЕКОМЕНДАЦИЯ ТЕМЫ ДЛЯ ПОВТОРЕНИЯ — рекурсивный CTE
--   Для каждого игрока находим слабейшую категорию, а в ней — тему,
--   по которой ошибок больше всего, и выдаём её как рекомендацию.
-- ----------------------------------------------------------------------------
SELECT 'ЗАПРОС 5. Рекомендация темы (рекурсивный CTE)' AS "Запрос";

WITH RECURSIVE topic_chain AS (
    -- базовый уровень: тема, по которой игрок отвечал хуже всего
    SELECT
        gs.player_id,
        t.id      AS topic_id,
        t.title   AS topic_title,
        tc.id     AS topic_category_id,
        COUNT(*)            AS answers,
        SUM(pa.is_correct)  AS correct,
        ROUND(100.0 * SUM(pa.is_correct) / COUNT(*), 2) AS mastery_pct
    FROM player_answer pa
    JOIN game_session gs  ON gs.id = pa.session_id
    JOIN question q       ON q.id  = pa.question_id
    JOIN topic t          ON t.id  = q.topic_id
    JOIN topic_category tc ON tc.id = t.topic_category_id
    GROUP BY gs.player_id, t.id, t.title, tc.id
),
weakest AS (
    SELECT player_id, topic_category_id, topic_title, mastery_pct
    FROM (
        SELECT tc.*, ROW_NUMBER() OVER (
            PARTITION BY player_id ORDER BY mastery_pct ASC, topic_title
        ) AS rn
        FROM topic_chain tc
    ) ranked
    WHERE rn = 1
)
SELECT
    p.username,
    w.topic_category_id,
    (SELECT tc.title FROM topic_category tc WHERE tc.id = w.topic_category_id) AS category_title,
    w.topic_title        AS recommended_topic,
    w.mastery_pct        AS topic_mastery_pct,
    r.topic_title        AS recommended_topic_alternative,
    r.mastery_pct        AS alternative_mastery_pct
FROM weakest w
JOIN player p ON p.id = w.player_id
LEFT JOIN weakest r ON r.player_id = w.player_id
                     AND r.topic_category_id = w.topic_category_id
                     AND r.mastery_pct > w.mastery_pct
ORDER BY p.username, w.mastery_pct;

-- ----------------------------------------------------------------------------
-- ЗАПРОС 6. СВОДКА ДЛЯ ПРЕПОДАВАТЕЛЯ — представление v_teacher_overview
--   Итоговый отчёт: прогресс каждого обучающегося и слабые места.
-- ----------------------------------------------------------------------------
SELECT 'ЗАПРОС 6. Сводка для преподавателя (v_teacher_overview)' AS "Запрос";

SELECT
    username,
    display_name,
    level_no,
    xp,
    total_answers,
    correct_answers,
    accuracy_pct,
    finished_sessions,
    questions_in_review,
    achievements_unlocked,
    kwh_saved,
    active_days,
    weakest_category,
    weakest_category_pct,
    recommended_topic
FROM v_teacher_overview
ORDER BY accuracy_pct ASC, username;

-- ----------------------------------------------------------------------------
-- ЗАПРОС 7. ЭКОНОМИЯ ПО КЛАССАМ ЭНЕРГОЭФФЕКТИВНОСТИ
--   Сколько приборов каждого класса в справочнике и какой годовой расход
--   приходится на их долю.
-- ----------------------------------------------------------------------------
SELECT 'ЗАПРОС 7. Приборы по классам энергоэффективности' AS "Запрос";

SELECT
    ec.code                                          AS energy_class,
    ec.title,
    ec.ordinal,
    COUNT(a.id)                                      AS appliances,
    ROUND(COALESCE(SUM(a.power_watts * a.daily_hours), 0), 2) AS total_watts_hours,
    ROUND(COALESCE(SUM(a.power_watts * a.daily_hours * 365), 0) / 1000, 2) AS kwh_per_year
FROM energy_class ec
LEFT JOIN appliance a ON a.energy_class_id = ec.id
GROUP BY ec.id, ec.code, ec.title, ec.ordinal
ORDER BY ec.ordinal;
