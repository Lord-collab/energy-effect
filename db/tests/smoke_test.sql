-- ============================================================================
-- smoke_test.sql — функциональный тест объектов БД
-- Проект «ЭнергоЭффект»
--
-- Проверяет, что функции, процедуры, триггеры и представления реально работают,
-- а не просто создаются без ошибок.
--
-- Запуск:
--   mysql -u energy -penergy energy_effect -e "source db/tests/smoke_test.sql"
--
-- Тест самодостаточен: создаёт минимальный фикстур, проверяет логику
-- и удаляет за собой данные. Повторный запуск безопасен.
-- ============================================================================

DROP PROCEDURE IF EXISTS sp_smoke_test;
DROP PROCEDURE IF EXISTS sp_check;

-- Таблица для сбора результатов проверок
DROP TABLE IF EXISTS smoke_results;
CREATE TABLE smoke_results (
    step_no    INT AUTO_INCREMENT PRIMARY KEY,
    check_name VARCHAR(140) NOT NULL,
    expected   VARCHAR(100) NOT NULL,
    actual     VARCHAR(100) NOT NULL,
    status     VARCHAR(4)   NOT NULL
) ENGINE = InnoDB;

DELIMITER $$

CREATE PROCEDURE sp_check(
    IN p_name     VARCHAR(140),
    IN p_expected VARCHAR(100),
    IN p_actual   VARCHAR(100)
)
BEGIN
    INSERT INTO smoke_results (check_name, expected, actual, status)
    VALUES (p_name, p_expected, p_actual,
            IF(p_expected <=> p_actual, 'PASS', 'FAIL'));
END$$

CREATE PROCEDURE sp_smoke_test()
BEGIN
    -- ------------------------------------------------------------------
    -- Переменные фикстура
    -- ------------------------------------------------------------------
    DECLARE v_class_a   SMALLINT UNSIGNED;
    DECLARE v_class_g   SMALLINT UNSIGNED;
    DECLARE v_roomtype  SMALLINT UNSIGNED;
    DECLARE v_category  SMALLINT UNSIGNED;
    DECLARE v_diff1     TINYINT UNSIGNED;
    DECLARE v_diff2     TINYINT UNSIGNED;
    DECLARE v_tcat      SMALLINT UNSIGNED;
    DECLARE v_topic     SMALLINT UNSIGNED;
    DECLARE v_q1        INT UNSIGNED;
    DECLARE v_q2        INT UNSIGNED;
    DECLARE v_player    BIGINT UNSIGNED;
    DECLARE v_appliance INT UNSIGNED;
    DECLARE v_action    INT UNSIGNED;
    DECLARE v_room      INT UNSIGNED;
    DECLARE v_ach       SMALLINT UNSIGNED;
    DECLARE v_session   BIGINT UNSIGNED;
    DECLARE v_lvl       TINYINT UNSIGNED;
    -- id вариантов ответа (нельзя хардкодить: AUTO_INCREMENT растёт между прогонами)
    DECLARE v_q1_right  INT UNSIGNED;
    DECLARE v_q1_wrong  INT UNSIGNED;
    DECLARE v_q2_right  INT UNSIGNED;
    DECLARE v_q2_wrong  INT UNSIGNED;

    -- Переменные ожидаемых исключений
    DECLARE v_caught    TINYINT DEFAULT 0;

    -- Результаты
    DECLARE v_res       VARCHAR(100);
    DECLARE v_kwh       DECIMAL(14,3);
    DECLARE v_answer_id BIGINT UNSIGNED;
    DECLARE v_score     INT UNSIGNED;
    DECLARE v_xp        INT UNSIGNED;
    DECLARE v_coins     INT UNSIGNED;
    DECLARE v_unlocked  INT UNSIGNED;

    -- ---------------------------------------------------------------
    -- ЧИСТКА прошлых прогонов
    -- ---------------------------------------------------------------
    DELETE FROM player      WHERE username LIKE 'smoke_%';
    DELETE FROM question    WHERE question_text LIKE '[SMOKE]%';
    -- room удаляем ДО appliance: room_appliance ссылается на оба,
    -- и каскад идёт только от room
    DELETE FROM room        WHERE code LIKE 'SMOKE_%';
    DELETE FROM appliance   WHERE code LIKE 'SMOKE_%';
    DELETE FROM saving_action WHERE code LIKE 'SMOKE_%';
    DELETE FROM achievement WHERE code LIKE 'SMOKE_%';
    DELETE FROM topic       WHERE code LIKE 'SMOKE_%';
    DELETE FROM topic_category WHERE code LIKE 'SMOKE_%';
    DELETE FROM difficulty_level WHERE title LIKE 'SMOKE_%';
    DELETE FROM energy_class WHERE code LIKE 'SMOKE_%';
    DELETE FROM room_type   WHERE code LIKE 'SMOKE_%';
    DELETE FROM appliance_category WHERE code LIKE 'SMOKE_%';

    -- ---------------------------------------------------------------
    -- ФИКСТУР
    -- ---------------------------------------------------------------
    INSERT INTO energy_class (code, ordinal, ref_ratio, title)
    VALUES ('SMOKE_A', 901, 0.550, 'Тестовый A');
    SET v_class_a = LAST_INSERT_ID();

    INSERT INTO energy_class (code, ordinal, ref_ratio, title)
    VALUES ('SMOKE_G', 902, 2.000, 'Тестовый G');
    SET v_class_g = LAST_INSERT_ID();

    INSERT INTO room_type (code, title) VALUES ('SMOKE_LIVING', 'Тестовая комната');
    SET v_roomtype = LAST_INSERT_ID();

    INSERT INTO appliance_category (code, title) VALUES ('SMOKE_LIGHT', 'Тестовое освещение');
    SET v_category = LAST_INSERT_ID();

    -- Уровни сложности: CHECK допускает только 1..5, поэтому переиспользуем
    -- существующие, а если их нет — создаём на свободных номерах
    SET v_diff1 = NULL;
    SET v_diff2 = NULL;
    SELECT id INTO v_diff1 FROM difficulty_level WHERE level_no = 4;
    SELECT id INTO v_diff2 FROM difficulty_level WHERE level_no = 5;
    IF v_diff1 IS NULL THEN
        INSERT INTO difficulty_level (level_no, title, base_points, time_limit_sec)
        VALUES (4, 'SMOKE_легко', 10, 30);
        SET v_diff1 = LAST_INSERT_ID();
    END IF;
    IF v_diff2 IS NULL THEN
        INSERT INTO difficulty_level (level_no, title, base_points, time_limit_sec)
        VALUES (5, 'SMOKE_сложно', 20, 30);
        SET v_diff2 = LAST_INSERT_ID();
    END IF;

    INSERT INTO topic_category (code, title) VALUES ('SMOKE_LIGHTING', 'Тестовое освещение');
    SET v_tcat = LAST_INSERT_ID();

    INSERT INTO topic (topic_category_id, code, title)
    VALUES (v_tcat, 'SMOKE_LED', 'Тестовые светодиоды');
    SET v_topic = LAST_INSERT_ID();

    INSERT INTO question (topic_id, difficulty_level_id, question_type, question_text, explanation)
    VALUES (v_topic, v_diff1, 'ONE_CHOICE', '[SMOKE] Сколько потребляет лампа?', 'Разбор');
    SET v_q1 = LAST_INSERT_ID();

    INSERT INTO answer_option (question_id, position, option_text, is_correct)
    VALUES (v_q1, 1, '10 Вт', 1);
    SET v_q1_right = LAST_INSERT_ID();

    INSERT INTO answer_option (question_id, position, option_text, is_correct)
    VALUES (v_q1, 2, '100 Вт', 0);
    SET v_q1_wrong = LAST_INSERT_ID();

    INSERT INTO answer_option (question_id, position, option_text, is_correct)
    VALUES (v_q1, 3, '1000 Вт', 0);

    INSERT INTO question (topic_id, difficulty_level_id, question_type, question_text, explanation)
    VALUES (v_topic, v_diff2, 'TRUE_FALSE', '[SMOKE] LED-лампа экономичнее?', 'Да, экономичнее');
    SET v_q2 = LAST_INSERT_ID();

    INSERT INTO answer_option (question_id, position, option_text, is_correct)
    VALUES (v_q2, 1, 'Да', 1);
    SET v_q2_right = LAST_INSERT_ID();

    INSERT INTO answer_option (question_id, position, option_text, is_correct)
    VALUES (v_q2, 2, 'Нет', 0);
    SET v_q2_wrong = LAST_INSERT_ID();

    INSERT INTO player (username, display_name, xp, coins)
    VALUES ('smoke_player', 'Тестовый игрок', 0, 0);
    SET v_player = LAST_INSERT_ID();

    INSERT INTO appliance (category_id, energy_class_id, code, title, power_watts, daily_hours, standby_watts)
    VALUES (v_category, v_class_a, 'SMOKE_LAMP', 'Тестовая лампа', 100, 5, 0);
    SET v_appliance = LAST_INSERT_ID();

    INSERT INTO saving_action (code, action_kind, title, comfort_cost, cost_rub)
    VALUES ('SMOKE_REPLACE', 'REPLACE', 'Заменить на LED', 0, 300);
    SET v_action = LAST_INSERT_ID();

    INSERT INTO appliance_saving_action (appliance_id, saving_action_id, gain_kwh_per_year)
    VALUES (v_appliance, v_action, 146);

    -- Комната: ищем первый свободный уровень в допустимом диапазоне 1..99
    -- (в игре используются 1..9, остальные номера свободны для тестов)
    WITH RECURSIVE nums(n) AS (
        SELECT 1 UNION ALL SELECT n + 1 FROM nums WHERE n < 99
    )
    SELECT MIN(n) INTO v_lvl FROM nums WHERE n NOT IN (SELECT level_no FROM room);

    IF v_lvl IS NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'SMOKE: нет свободного номера комнаты';
    END IF;

    INSERT INTO room (room_type_id, code, title, level_no, budget_rub, target_saving_pct)
    VALUES (v_roomtype, 'SMOKE_ROOM', 'Тестовая комната', v_lvl, 1000, 20);
    SET v_room = LAST_INSERT_ID();

    INSERT INTO room_appliance (room_id, appliance_id, quantity, is_online)
    VALUES (v_room, v_appliance, 2, 1);

    INSERT INTO achievement (code, title, description, criterion, threshold, reward_coins, reward_xp)
    VALUES ('SMOKE_ACH', 'Тестовое достижение', 'Проверка', 'TOTAL_CORRECT', 2, 5, 5);
    SET v_ach = LAST_INSERT_ID();

    -- ===============================================================
    -- 1. ЧИСТАЯ ФУНКЦИЯ: fn_player_level
    -- ===============================================================
    CALL sp_check('1.1 fn_player_level(0) = 1',        '1', CAST(fn_player_level(0) AS CHAR));
    CALL sp_check('1.2 fn_player_level(100) = 2',      '2', CAST(fn_player_level(100) AS CHAR));
    CALL sp_check('1.3 fn_player_level(400) = 3',      '3', CAST(fn_player_level(400) AS CHAR));
    CALL sp_check('1.4 fn_player_level(900) = 4',      '4', CAST(fn_player_level(900) AS CHAR));
    CALL sp_check('1.5 fn_player_level(1600) = 5',     '5', CAST(fn_player_level(1600) AS CHAR));
    CALL sp_check('1.6 fn_player_level(999999) <= 50', '1', CAST(fn_player_level(999999) <= 50 AS CHAR));

    -- ===============================================================
    -- 2. ЧИСТАЯ ФУНКЦИЯ: fn_next_review_at (алгоритм SM-2)
    -- ===============================================================
    CALL sp_check('2.1 первый верный ответ → 1 день',  '1',  CAST(fn_next_review_at(2.50, 0, 1, 0) AS CHAR));
    CALL sp_check('2.2 второй верный ответ → 3 дня',   '3',  CAST(fn_next_review_at(2.50, 1, 1, 1) AS CHAR));
    CALL sp_check('2.3 третий верный ответ → 7 дней',  '7',  CAST(fn_next_review_at(2.50, 3, 1, 2) AS CHAR));
    CALL sp_check('2.4 далее → interval × ease = 18',  '18', CAST(fn_next_review_at(2.50, 7, 1, 3) AS CHAR));
    CALL sp_check('2.5 неверный ответ → сброс в 1',    '1',  CAST(fn_next_review_at(2.50, 30, 0, 5) AS CHAR));
    CALL sp_check('2.6 ease 3.90 ограничен 3.50',      '25', CAST(fn_next_review_at(3.90, 7, 1, 5) AS CHAR));
    CALL sp_check('2.7 ease 1.00 поднят до 1.30',      '9',  CAST(fn_next_review_at(1.00, 7, 1, 5) AS CHAR));

    -- ===============================================================
    -- 3. ФУНКЦИЯ с чтением данных: fn_room_consumption
    --    Ожидание: 2 лампы × 100 Вт × 5 ч = 1.000 кВт·ч/сутки
    -- ===============================================================
    SET v_kwh = fn_room_consumption(v_room, 1);
    CALL sp_check('3.1 расход комнаты за сутки', '1.000', CAST(v_kwh AS CHAR));
    CALL sp_check('3.2 расход комнаты за 30 дней', '30.000', CAST(fn_room_consumption(v_room, 30) AS CHAR));
    CALL sp_check('3.3 стоимость при тарифе 0.25', '0.25', CAST(fn_room_cost_rub(v_room, 1, 0.2500) AS CHAR));

    -- ===============================================================
    -- 4. ТРИГГЕР: trg_option_single_correct
    -- ===============================================================
    SET v_caught = 0;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLSTATE '45000' SET v_caught = 1;
        INSERT INTO answer_option (question_id, position, option_text, is_correct)
        VALUES (v_q1, 4, '[SMOKE] второй верный вариант', 1);
    END;
    CALL sp_check('4.1 второй верный вариант запрещён', '1', CAST(v_caught AS CHAR));

    -- MULTI_CHOICE допускает несколько верных
    SET v_caught = 0;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLSTATE '45000' SET v_caught = 1;
        INSERT INTO question (topic_id, difficulty_level_id, question_type, question_text)
        VALUES (v_topic, v_diff1, 'MULTI_CHOICE', '[SMOKE] Выберите все верные');
        SET @smoke_multi = LAST_INSERT_ID();
        INSERT INTO answer_option (question_id, position, option_text, is_correct)
        VALUES (@smoke_multi, 1, 'A', 1), (@smoke_multi, 2, 'B', 1);
    END;
    CALL sp_check('4.2 MULTI_CHOICE: несколько верных можно', '0', CAST(v_caught AS CHAR));

    -- ===============================================================
    -- 5. ТРИГГЕР: trg_option_guard_last_correct
    -- ===============================================================
    SET v_caught = 0;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLSTATE '45000' SET v_caught = 1;
        DELETE FROM answer_option WHERE question_id = v_q2 AND is_correct = 1;
    END;
    CALL sp_check('5.1 удаление последнего верного запрещено', '1', CAST(v_caught AS CHAR));

    -- ===============================================================
    -- 6. ТРИГГЕР: аудит вопросов
    -- ===============================================================
    SELECT COUNT(*) INTO v_res FROM question_audit
     WHERE question_id = v_q1 AND operation = 'INSERT';
    CALL sp_check('6.1 аудит INSERT записан', '1', CAST(v_res AS CHAR));

    UPDATE question SET explanation = 'Обновлённый разбор' WHERE id = v_q1;
    SELECT COUNT(*) INTO v_res FROM question_audit
     WHERE question_id = v_q1 AND operation = 'UPDATE';
    CALL sp_check('6.2 аудит UPDATE записан', '1', CAST(v_res AS CHAR));

    -- ===============================================================
    -- 7. ПРОЦЕДУРА: sp_apply_answer (запись ответа + SM-2)
    -- ===============================================================
    INSERT INTO game_session (player_id, mode, status, question_count)
    VALUES (v_player, 'QUIZ', 'ACTIVE', 2);
    SET v_session = LAST_INSERT_ID();

    INSERT INTO session_question (session_id, question_id, position)
    VALUES (v_session, v_q1, 1), (v_session, v_q2, 2);

    -- Верный ответ на первый вопрос (сложность 1 → 10 очков)
    CALL sp_apply_answer(v_session, v_q1, 1, 1500, JSON_ARRAY(v_q1_right), NULL, v_answer_id);
    CALL sp_check('6.1 sp_apply_answer вернул id ответа', '1', CAST(v_answer_id IS NOT NULL AS CHAR));

    SELECT p.interval_days INTO v_res FROM question_progress p
     WHERE p.player_id = v_player AND p.question_id = v_q1;
    CALL sp_check('7.1 после 1-го верного интервал = 1 день', '1', CAST(v_res AS CHAR));

    SELECT p.repetitions INTO v_res FROM question_progress p
     WHERE p.player_id = v_player AND p.question_id = v_q1;
    CALL sp_check('7.2 repetitions = 1', '1', CAST(v_res AS CHAR));

    SELECT p.correct_streak INTO v_res FROM question_progress p
     WHERE p.player_id = v_player AND p.question_id = v_q1;
    CALL sp_check('7.3 correct_streak = 1', '1', CAST(v_res AS CHAR));

    -- Проверка триггера trg_progress_defaults: next_review_at не NULL
    SELECT qp.next_review_at IS NOT NULL INTO v_res FROM question_progress qp
     WHERE qp.player_id = v_player AND qp.question_id = v_q1;
    CALL sp_check('7.4 next_review_at заполнен триггером', '1', CAST(v_res AS CHAR));

    -- Неверный ответ на второй вопрос
    CALL sp_apply_answer(v_session, v_q2, 0, 3000, JSON_ARRAY(v_q2_wrong), NULL, v_answer_id);

    SELECT p.interval_days INTO v_res FROM question_progress p
     WHERE p.player_id = v_player AND p.question_id = v_q2;
    CALL sp_check('7.5 неверный ответ → интервал 1 день', '1', CAST(v_res AS CHAR));

    SELECT p.wrong_count INTO v_res FROM question_progress p
     WHERE p.player_id = v_player AND p.question_id = v_q2;
    CALL sp_check('7.6 wrong_count = 1', '1', CAST(v_res AS CHAR));

    -- ===============================================================
    -- 7. ТРИГГЕР: trg_session_stats
    -- ===============================================================
    SELECT gs.correct_count INTO v_res FROM game_session gs WHERE gs.id = v_session;
    CALL sp_check('8.1 correct_count в сессии = 1', '1', CAST(v_res AS CHAR));

    SELECT gs.wrong_count INTO v_res FROM game_session gs WHERE gs.id = v_session;
    CALL sp_check('8.2 wrong_count в сессии = 1', '1', CAST(v_res AS CHAR));

    -- ===============================================================
    -- 8. ПРОЦЕДУРА: sp_finish_session
    -- ===============================================================
    CALL sp_finish_session(v_session, v_score, v_xp, v_coins);
    CALL sp_check('9.1 итоговый счёт = 10 (только верный ответ)', '10', CAST(v_score AS CHAR));
    CALL sp_check('9.2 XP за сессию = 10',                        '10', CAST(v_xp AS CHAR));

    SELECT gs.status INTO v_res FROM game_session gs WHERE gs.id = v_session;
    CALL sp_check('9.3 статус сессии FINISHED', 'FINISHED', v_res);

    SELECT p.xp INTO v_res FROM player p WHERE p.id = v_player;
    CALL sp_check('9.4 XP начислен игроку', '10', CAST(v_res AS CHAR));

    -- ===============================================================
    -- 9. ТРИГГЕР: trg_player_level_sync
    -- ===============================================================
    SELECT p.level_no INTO v_res FROM player p WHERE p.id = v_player;
    CALL sp_check('10.1 уровень пересчитан триггером (10 XP → 1)', '1', CAST(v_res AS CHAR));

    -- ===============================================================
    -- 10. ПРОЦЕДУРА: sp_unlock_achievements
    --     Порог TOTAL_CORRECT = 2, у игрока 1 верный ответ → пока не выдано
    -- ===============================================================
    SELECT COUNT(*) INTO v_res FROM player_achievement pa
     WHERE pa.player_id = v_player AND pa.achievement_id = v_ach;
    CALL sp_check('11.1 достижение ещё не выдано (1 < 2)', '0', CAST(v_res AS CHAR));

    -- Делаем второй ответ верным — порог достигнут
    UPDATE player_answer SET is_correct = 1
     WHERE session_id = v_session AND question_id = v_q2;
    CALL sp_unlock_achievements(v_player, v_unlocked);
    SELECT COUNT(*) INTO v_res FROM player_achievement pa
     WHERE pa.player_id = v_player AND pa.achievement_id = v_ach;
    CALL sp_check('11.2 достижение выдано при 2 верных (порог 2)', '1', CAST(v_res AS CHAR));
    CALL sp_check('11.3 процедура вернула число выданных', '1', CAST(v_unlocked AS CHAR));

    -- ===============================================================
    -- 11. ПРЕДСТАВЛЕНИЯ возвращают данные
    -- ===============================================================
    SELECT COUNT(*) INTO v_res FROM v_question_full qf WHERE qf.question_id = v_q1;
    CALL sp_check('12.1 v_question_full отдаёт вопрос', '1', CAST(v_res AS CHAR));

    SELECT qf.correct_option_count INTO v_res FROM v_question_full qf WHERE qf.question_id = v_q1;
    CALL sp_check('12.2 v_question_full: верных вариантов = 1', '1', CAST(v_res AS CHAR));

    SELECT COUNT(*) INTO v_res FROM v_player_stats ps WHERE ps.player_id = v_player;
    CALL sp_check('12.3 v_player_stats отдаёт строку игрока', '1', CAST(v_res AS CHAR));

    SELECT COUNT(*) INTO v_res FROM v_room_energy re WHERE re.room_id = v_room;
    CALL sp_check('12.4 v_room_energy отдаёт комнату', '1', CAST(v_res AS CHAR));

    SELECT COUNT(*) INTO v_res FROM v_leaderboard;
    CALL sp_check('12.5 v_leaderboard не пуст', '1', CAST(v_res >= 1 AS CHAR));

    SELECT COUNT(*) INTO v_res FROM v_category_mastery cm WHERE cm.player_id = v_player;
    CALL sp_check('12.6 v_category_mastery считает освоение', '1', CAST(v_res AS CHAR));

    -- ===============================================================
    -- ЧИСТКА фикстура
    -- ===============================================================
    DELETE FROM player    WHERE id = v_player;
    DELETE FROM question  WHERE question_text LIKE '[SMOKE]%';
    DELETE FROM room      WHERE code LIKE 'SMOKE_%';
    DELETE FROM appliance WHERE code LIKE 'SMOKE_%';
    DELETE FROM saving_action  WHERE code LIKE 'SMOKE_%';
    DELETE FROM achievement    WHERE code LIKE 'SMOKE_%';
    DELETE FROM topic          WHERE code LIKE 'SMOKE_%';
    DELETE FROM topic_category WHERE code LIKE 'SMOKE_%';
    DELETE FROM difficulty_level   WHERE title LIKE 'SMOKE_%';
    DELETE FROM energy_class       WHERE code LIKE 'SMOKE_%';
    DELETE FROM room_type          WHERE code LIKE 'SMOKE_%';
    DELETE FROM appliance_category WHERE code LIKE 'SMOKE_%';
END$$

DELIMITER ;

CALL sp_smoke_test();

SELECT
    SUM(status = 'PASS') AS passed,
    SUM(status = 'FAIL') AS failed,
    COUNT(*)             AS total_
FROM smoke_results;

SELECT step_no, status, check_name, expected, actual
FROM smoke_results
WHERE status = 'FAIL';

SELECT step_no, status, check_name
FROM smoke_results
ORDER BY step_no;

DROP PROCEDURE IF EXISTS sp_smoke_test;
DROP PROCEDURE IF EXISTS sp_check;
DROP TABLE IF EXISTS smoke_results;
