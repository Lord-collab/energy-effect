-- ============================================================================
-- v6_test.sql — функциональный тест объектов миграции V6
-- Проект «ЭнергоЭффект»
--
-- Проверяет роли, уведомления, триггеры авто-уведомлений и представление
-- для преподавателя. Дополняет smoke_test.sql (44 проверки), не меняя его.
--
-- Запуск:
--   mysql -u energy -penergy energy_effect -e "source db/tests/v6_test.sql"
--
-- Тест самодостаточен: создаёт минимальный фикстур, проверяет логику
-- и удаляет за собой данные. Повторный запуск безопасен.
-- ============================================================================

DROP PROCEDURE IF EXISTS sp_v6_test;
DROP PROCEDURE IF EXISTS sp_v6_check;

-- Таблица для сбора результатов проверок
DROP TABLE IF EXISTS v6_results;
CREATE TABLE v6_results (
    step_no    INT AUTO_INCREMENT PRIMARY KEY,
    check_name VARCHAR(140) NOT NULL,
    expected   VARCHAR(100) NOT NULL,
    actual     VARCHAR(100) NOT NULL,
    status     VARCHAR(4)   NOT NULL
) ENGINE = InnoDB;

DELIMITER $$

CREATE PROCEDURE sp_v6_check(
    IN p_name     VARCHAR(140),
    IN p_expected VARCHAR(100),
    IN p_actual   VARCHAR(100)
)
BEGIN
    INSERT INTO v6_results (check_name, expected, actual, status)
    VALUES (p_name, p_expected, p_actual,
            IF(p_expected <=> p_actual, 'PASS', 'FAIL'));
END$$

CREATE PROCEDURE sp_v6_test()
BEGIN
    -- ------------------------------------------------------------------
    -- Переменные фикстура
    -- ------------------------------------------------------------------
    DECLARE v_player     BIGINT UNSIGNED;
    DECLARE v_role_teacher TINYINT UNSIGNED;
    DECLARE v_achievement SMALLINT UNSIGNED;
    DECLARE v_session    BIGINT UNSIGNED;

    DECLARE v_res        VARCHAR(100);
    DECLARE v_level      SMALLINT UNSIGNED;
    DECLARE v_caught     TINYINT DEFAULT 0;

    -- Ошибка FK перехватывается, а не рвёт весь тест
    DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET v_caught = 1;

    -- ------------------------------------------------------------------
    -- 1. Справочник ролей
    -- ------------------------------------------------------------------
    SELECT COUNT(*) INTO v_res FROM role WHERE code IN ('PLAYER', 'TEACHER', 'ADMIN');
    CALL sp_v6_check('1.1 в role три роли PLAYER/TEACHER/ADMIN', '3', CAST(v_res AS CHAR));

    SELECT id INTO v_role_teacher FROM role WHERE code = 'TEACHER';
    CALL sp_v6_check('1.2 роль TEACHER имеет id', '2', CAST(v_role_teacher AS CHAR));

    -- ------------------------------------------------------------------
    -- 2. Фикстур: игрок в роли PLAYER
    -- ------------------------------------------------------------------
    INSERT INTO player (username, display_name, password_hash, is_guest, xp, coins, level_no)
    VALUES ('v6_test_user', 'Тест V6', SHA2('v6', 256), 0, 0, 0, 1);
    SET v_player = LAST_INSERT_ID();

    SELECT role_id INTO v_res FROM player WHERE id = v_player;
    CALL sp_v6_check('2.1 новый игрок получает роль PLAYER', '1', v_res);

    -- FK на player.role_id реально работает
    SET v_caught = 0;
    UPDATE player SET role_id = 99 WHERE id = v_player;
    CALL sp_v6_check('2.2 FK player.role_id отвергает несуществующую роль', '1', CAST(v_caught AS CHAR));

    -- Смена роли на TEACHER работает
    SET v_caught = 0;
    UPDATE player SET role_id = v_role_teacher WHERE id = v_player;
    SELECT role_id INTO v_res FROM player WHERE id = v_player;
    CALL sp_v6_check('2.3 игроку назначена роль TEACHER', '2', v_res);

    -- ------------------------------------------------------------------
    -- 3. Триггер авто-уведомления о повышении уровня
    -- ------------------------------------------------------------------
    SELECT COUNT(*) INTO v_res FROM notification
     WHERE player_id = v_player AND kind = 'LEVEL_UP';
    CALL sp_v6_check('3.1 до повышения уровня уведомлений LEVEL_UP нет', '0', CAST(v_res AS CHAR));

    UPDATE player SET xp = 400 WHERE id = v_player;

    SELECT level_no INTO v_level FROM player WHERE id = v_player;
    CALL sp_v6_check('3.2 уровень пересчитан по XP (400 → 3)', '3', CAST(v_level AS CHAR));

    SELECT COUNT(*) INTO v_res FROM notification
     WHERE player_id = v_player AND kind = 'LEVEL_UP';
    CALL sp_v6_check('3.3 триггер создал уведомление LEVEL_UP', '1', CAST(v_res AS CHAR));

    -- ------------------------------------------------------------------
    -- 4. Триггер авто-уведомления о достижении
    -- ------------------------------------------------------------------
    SELECT id INTO v_achievement FROM achievement ORDER BY id LIMIT 1;

    SELECT COUNT(*) INTO v_res FROM notification
     WHERE player_id = v_player AND kind = 'ACHIEVEMENT';
    CALL sp_v6_check('4.1 до выдачи достижения уведомлений нет', '0', CAST(v_res AS CHAR));

    INSERT INTO player_achievement (player_id, achievement_id, progress_value)
    VALUES (v_player, v_achievement, 1);

    SELECT COUNT(*) INTO v_res FROM notification
     WHERE player_id = v_player AND kind = 'ACHIEVEMENT';
    CALL sp_v6_check('4.2 триггер создал уведомнение ACHIEVEMENT', '1', CAST(v_res AS CHAR));

    SELECT COUNT(*) INTO v_res FROM notification
     WHERE player_id = v_player AND kind = 'ACHIEVEMENT'
       AND title LIKE 'Достижение открыто%';
    CALL sp_v6_check('4.3 уведомление о достижении содержит заголовок', '1', CAST(v_res AS CHAR));

    -- ------------------------------------------------------------------
    -- 5. Представление непрочитанных уведомлений
    -- ------------------------------------------------------------------
    SELECT COUNT(*) INTO v_res FROM v_unread_notifications WHERE player_id = v_player;
    CALL sp_v6_check('5.1 v_unread_notifications отдаёт непрочитанные', '2', CAST(v_res AS CHAR));

    UPDATE notification SET is_read = 1, read_at = NOW()
     WHERE player_id = v_player AND kind = 'ACHIEVEMENT';

    SELECT COUNT(*) INTO v_res FROM v_unread_notifications WHERE player_id = v_player;
    CALL sp_v6_check('5.2 прочитанное уведомление исчезло из выборки', '1', CAST(v_res AS CHAR));

    SELECT COUNT(*) INTO v_res FROM notification
     WHERE player_id = v_player AND is_read = 1 AND read_at IS NULL;
    CALL sp_v6_check('5.3 прочитанное уведомление получило read_at', '0', CAST(v_res AS CHAR));

    -- ------------------------------------------------------------------
    -- 6. Сводка для преподавателя
    -- ------------------------------------------------------------------
    UPDATE player SET role_id = 1 WHERE id = v_player;

    SELECT COUNT(*) INTO v_res FROM v_teacher_overview WHERE player_id = v_player;
    CALL sp_v6_check('6.1 v_teacher_overview содержит строку по игроку', '1', CAST(v_res AS CHAR));

    SELECT COUNT(*) INTO v_res FROM v_teacher_overview WHERE player_id = v_player
     AND role_code = 'PLAYER';
    CALL sp_v6_check('6.2 в сводке видна роль игрока', '1', CAST(v_res AS CHAR));

    SELECT COUNT(*) INTO v_res FROM v_teacher_overview
     WHERE player_id = v_player AND total_answers >= 0;
    CALL sp_v6_check('6.3 сводка содержит счётчик ответов', '1', CAST(v_res AS CHAR));

    -- Служебные роли в сводке по обучающимся не показываются
    UPDATE player SET role_id = v_role_teacher WHERE id = v_player;
    SELECT COUNT(*) INTO v_res FROM v_teacher_overview WHERE player_id = v_player;
    CALL sp_v6_check('6.4 преподаватель не попадает в сводку по обучающимся', '0', CAST(v_res AS CHAR));

    -- ------------------------------------------------------------------
    -- 7. Индексы уведомлений
    -- ------------------------------------------------------------------
    SELECT COUNT(DISTINCT index_name) INTO v_res FROM information_schema.statistics
     WHERE table_schema = DATABASE()
       AND table_name   = 'notification'
       AND index_name   = 'idx_notification_player_read';
    CALL sp_v6_check('7.1 есть индекс notification(player_id, is_read)', '1', CAST(v_res AS CHAR));

    -- ------------------------------------------------------------------
    -- ЧИСТКА фикстура
    -- ------------------------------------------------------------------
    DELETE FROM player WHERE id = v_player;
    SELECT COUNT(*) INTO v_res FROM notification WHERE player_id = v_player;
    CALL sp_v6_check('8.1 удаление игрока каскадом удаляет уведомления', '0', CAST(v_res AS CHAR));
END$$

DELIMITER ;

CALL sp_v6_test();

SELECT
    SUM(status = 'PASS') AS passed,
    SUM(status = 'FAIL') AS failed,
    COUNT(*)             AS total_
FROM v6_results;

SELECT step_no, status, check_name, expected, actual
FROM v6_results
WHERE status = 'FAIL';

SELECT step_no, status, check_name
FROM v6_results
ORDER BY step_no;

DROP PROCEDURE IF EXISTS sp_v6_test;
DROP PROCEDURE IF EXISTS sp_v6_check;
DROP TABLE IF EXISTS v6_results;
