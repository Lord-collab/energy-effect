--liquibase formatted sql

--changeset energy-effect:V9-1 splitStatements:false
-- ============================================================================
-- V9__daily_streak_jokers.sql — ежедневный вызов, серия дней и магазин джокеров
-- Проект «ЭнергоЭффект», СУБД MariaDB 11.4
--
-- Зачем эта миграция.
--
-- Раньше награда не имела продолжения: монеты копились, но потратить их
-- было некуда, а возвращаться в игру на следующий день не было причины.
-- Здесь появляются три связанные механики:
--
--   1. Серия дней (`fn_streak_days`) — сколько дней подряд игрок отвечал
--      на вопросы. Считается по уже существующим ответам, новых таблиц
--      не требует.
--   2. Ежедневный вызов (`v_daily_questions`) — пять вопросов, которые
--      зависят от даты: сегодня один набор, завтра другой. Набор
--      детерминированный, поэтому сервер и клиент видят одно и то же.
--   3. Джокеры (`player.jokers`) — «50/50» теперь покупается за монеты
--      и хранится в профиле, а не выдаётся по 3 штуки на сессию.
--      Это замыкает экономику: играешь → получаешь монеты → тратишь.
-- ============================================================================

SET NAMES utf8mb4

--changeset energy-effect:V9-2 splitStatements:false
SET time_zone = '+03:00'

--changeset energy-effect:V9-3 splitStatements:false


-- ----------------------------------------------------------------------------
-- 1. Баланс джокеров в профиле
--    TINYINT: больше пяти джокеров не бывает, экономить байты не нужно,
--    но и INT здесь избыточен.
-- ----------------------------------------------------------------------------
ALTER TABLE player
    ADD COLUMN IF NOT EXISTS jokers TINYINT UNSIGNED NOT NULL DEFAULT 0
        COMMENT 'Купленные джокеры «50/50» в запасе'
        AFTER coins

--changeset energy-effect:V9-4 splitStatements:false

-- ----------------------------------------------------------------------------
-- 1.1. Новый режим сессии для ежедневного вызова
--      Отдельный режим нужен, чтобы в аналитике было видно, что вопросы
--      пришли из вызова дня, а не из обычной викторины.
-- ----------------------------------------------------------------------------
ALTER TABLE game_session
    MODIFY COLUMN mode ENUM('QUIZ','REVIEW','SIMULATION','DAILY')
        NOT NULL DEFAULT 'QUIZ'

--changeset energy-effect:V9-5 splitStatements:false

-- ----------------------------------------------------------------------------
-- 2. fn_streak_days — сколько дней подряд игрок отвечал на вопросы--
--    Если сегодня игрок ещё не отвечал, серия не обнуляется: она считается
--    от вчерашнего дня. Иначе счётчик показывал бы 0 всё утро и это
--    выглядело бы как потеря достижения.
-- ----------------------------------------------------------------------------
DROP FUNCTION IF EXISTS fn_streak_days

--changeset energy-effect:V9-6 splitStatements:false
CREATE FUNCTION fn_streak_days(p_player_id BIGINT UNSIGNED)
RETURNS SMALLINT UNSIGNED
READS SQL DATA
COMMENT 'Длина текущей серии дней с ответами (сегодня или до вчера включительно)'
BEGIN
    DECLARE v_day    DATE;
    DECLARE v_streak SMALLINT UNSIGNED DEFAULT 0;

    SET v_day = IF(
        EXISTS(
            SELECT 1
              FROM player_answer pa
              JOIN game_session gs ON gs.id = pa.session_id
             WHERE gs.player_id = p_player_id
               AND DATE(pa.answered_at) = CURDATE()
        ),
        CURDATE(),
        DATE_SUB(CURDATE(), INTERVAL 1 DAY)
    );

    WHILE EXISTS(
        SELECT 1
          FROM player_answer pa
          JOIN game_session gs ON gs.id = pa.session_id
         WHERE gs.player_id = p_player_id
           AND DATE(pa.answered_at) = v_day
    ) DO
        SET v_streak = v_streak + 1;
        SET v_day = DATE_SUB(v_day, INTERVAL 1 DAY);
    END WHILE;

    RETURN v_streak;
END

--changeset energy-effect:V9-7 splitStatements:false

-- ----------------------------------------------------------------------------
-- 3. v_daily_questions — пять вопросов ежедневного вызова
--
--    Номер вопроса зависит от даты, поэтому набор меняется каждый день,
--    но внутри дня одинаков для всех. Порядок тоже фиксирован.
-- ----------------------------------------------------------------------------
CREATE OR REPLACE VIEW v_daily_questions AS
SELECT question_id, pos
  FROM (
        SELECT q.id AS question_id,
               ROW_NUMBER() OVER (
                   ORDER BY MOD(q.id * 7919 + TO_DAYS(CURDATE()) * 104729, 100003)
               ) AS pos
          FROM question q
         WHERE q.is_published = 1
       ) ranked
 WHERE pos <= 5

--changeset energy-effect:V9-8 splitStatements:false

-- ----------------------------------------------------------------------------
-- 4. Магазин джокеров
--
--    Цена одного «50/50» — 200 монет, максимум пять в запасе.
--    Процедура сама проверяет баланс: сервер не решает, хватает ли денег.
-- ----------------------------------------------------------------------------
DROP PROCEDURE IF EXISTS sp_buy_joker

--changeset energy-effect:V9-9 splitStatements:false
CREATE PROCEDURE sp_buy_joker(
    IN  p_player_id BIGINT UNSIGNED,
    OUT p_ok        TINYINT,
    OUT p_coins     INT UNSIGNED,
    OUT p_jokers    TINYINT UNSIGNED
)
COMMENT 'Купить джокер 50/50 за 200 монет'
BEGIN
    DECLARE v_price INT UNSIGNED DEFAULT 200;
    DECLARE v_max   TINYINT UNSIGNED DEFAULT 5;

    SET p_ok = 0;
    SELECT coins, jokers INTO p_coins, p_jokers
      FROM player WHERE id = p_player_id;

    IF p_jokers < v_max AND p_coins >= v_price THEN
        UPDATE player
           SET coins = coins - v_price,
               jokers = jokers + 1
         WHERE id = p_player_id;

        SET p_coins  = p_coins - v_price;
        SET p_jokers = p_jokers + 1;
        SET p_ok     = 1;
    END IF;
END

--changeset energy-effect:V9-10 splitStatements:false

DROP PROCEDURE IF EXISTS sp_use_joker

--changeset energy-effect:V9-11 splitStatements:false
CREATE PROCEDURE sp_use_joker(
    IN  p_player_id BIGINT UNSIGNED,
    OUT p_ok        TINYINT,
    OUT p_jokers    TINYINT UNSIGNED
)
COMMENT 'Списать один джокер при использовании в викторине'
BEGIN
    SET p_ok = 0;
    SELECT jokers INTO p_jokers FROM player WHERE id = p_player_id;

    IF p_jokers > 0 THEN
        UPDATE player SET jokers = jokers - 1 WHERE id = p_player_id;
        SET p_jokers = p_jokers - 1;
        SET p_ok = 1;
    END IF;
END
