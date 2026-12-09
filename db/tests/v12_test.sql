-- ============================================================================
-- v12_test.sql — проверка связей «вопрос ↔ прибор» и «вопрос ↔ мера»
--
-- Запуск:
--   mysql -u energy -penergy energy_effect -e "source db/tests/v12_test.sql"
--
-- Проверяет таблицы миграции V12, запрет дублей и висячих ссылок,
-- а также что связи заполнены и фильтр поиска по прибору работает.
-- ============================================================================

DROP PROCEDURE IF EXISTS sp_v12_test;
DROP PROCEDURE IF EXISTS sp_v12_check;

DROP TABLE IF EXISTS v12_results;
CREATE TABLE v12_results (
    step_no    INT AUTO_INCREMENT PRIMARY KEY,
    check_name VARCHAR(140) NOT NULL,
    expected   VARCHAR(100) NOT NULL,
    actual     VARCHAR(100) NOT NULL,
    status     VARCHAR(4)   NOT NULL
) ENGINE = InnoDB;

DELIMITER $$

CREATE PROCEDURE sp_v12_check(
    IN p_name VARCHAR(140), IN p_expected VARCHAR(100), IN p_actual VARCHAR(100)
)
BEGIN
    INSERT INTO v12_results (check_name, expected, actual, status)
    VALUES (p_name, p_expected, p_actual, IF(p_expected <=> p_actual, 'PASS', 'FAIL'));
END$$

CREATE PROCEDURE sp_v12_test()
BEGIN
    DECLARE v_res    VARCHAR(100);
    DECLARE v_caught TINYINT DEFAULT 0;
    DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET v_caught = 1;

    SELECT COUNT(*) INTO v_res FROM information_schema.tables
     WHERE table_schema = DATABASE() AND table_name = 'question_appliance';
    CALL sp_v12_check('1.1 таблица question_appliance создана', '1', CAST(v_res AS CHAR));

    SELECT COUNT(*) INTO v_res FROM information_schema.tables
     WHERE table_schema = DATABASE() AND table_name = 'question_saving_action';
    CALL sp_v12_check('1.2 таблица question_saving_action создана', '1', CAST(v_res AS CHAR));

    SELECT COUNT(*) INTO v_res FROM question_appliance WHERE appliance_id = 10;
    CALL sp_v12_check('2.1 у старого холодильника есть связанные вопросы', '1',
                      IF(v_res > 0, '1', '0'));

    SELECT COUNT(*) INTO v_res FROM question_saving_action WHERE saving_action_id = 2;
    CALL sp_v12_check('2.2 у меры «заменить холодильник» есть вопросы', '1',
                      IF(v_res > 0, '1', '0'));

    -- Каждая связь с мерой должна опираться на связанный прибор.
    SELECT COUNT(*) INTO v_res
      FROM question_saving_action qsa
     WHERE NOT EXISTS (
           SELECT 1 FROM question_appliance qa
             JOIN appliance_saving_action asa ON asa.appliance_id = qa.appliance_id
            WHERE qa.question_id = qsa.question_id
              AND asa.saving_action_id = qsa.saving_action_id);
    CALL sp_v12_check('2.3 нет мер без связи через прибор', '0', CAST(v_res AS CHAR));

    -- Повторная вставка той же пары отвергается первичным ключом.
    SET v_caught = 0;
    INSERT INTO question_appliance (question_id, appliance_id)
    SELECT question_id, appliance_id FROM question_appliance LIMIT 1;
    CALL sp_v12_check('3.1 дубль связи отвергнут', '1', CAST(v_caught AS CHAR));

    -- Вопрос вне банка не привязывается.
    SET v_caught = 0;
    INSERT INTO question_appliance (question_id, appliance_id) VALUES (999999999, 1);
    CALL sp_v12_check('3.2 FK отвергает несуществующий вопрос', '1', CAST(v_caught AS CHAR));

    SELECT COUNT(*) INTO v_res
      FROM question q
     WHERE q.is_published = 1
       AND EXISTS (SELECT 1 FROM question_appliance qa
                    WHERE qa.question_id = q.id AND qa.appliance_id = 10);
    CALL sp_v12_check('3.3 фильтр по прибору возвращает вопросы', '1',
                      IF(v_res > 0, '1', '0'));
END$$

DELIMITER ;

CALL sp_v12_test();

SELECT SUM(status = 'PASS') AS passed, SUM(status = 'FAIL') AS failed, COUNT(*) AS total_
  FROM v12_results;

SELECT step_no, status, check_name, expected, actual
  FROM v12_results WHERE status = 'FAIL';

SELECT step_no, status, check_name FROM v12_results ORDER BY step_no;

DROP PROCEDURE IF EXISTS sp_v12_test;
DROP PROCEDURE IF EXISTS sp_v12_check;
DROP TABLE IF EXISTS v12_results;
