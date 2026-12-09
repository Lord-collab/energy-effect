--liquibase formatted sql

--changeset energy-effect:seed-12
-- ============================================================================
--  12_question_links.sql - заполнение связей вопроса с приборами и мерами
--
--  Запускается после сидов с вопросами и справочниками.
--  Правила (идемпотентно, можно запускать повторно):
--
--   1. Прямое упоминание: первое слово названия прибора («Холодильник»,
--      «Стиральная», «Люстра») встречается в тексте вопроса или разбора.
--   2. Если прямых упоминаний нет — наследуем приборы категории темы
--      (та же логика, что раньше была зашита в SearchRepository.kt).
--   3. Меры выводятся из приборов через appliance_saving_action:
--      мера связана с вопросом, если применима к связанному прибору.
-- ============================================================================

DELETE FROM question_appliance;
DELETE FROM question_saving_action;

-- 1. Прибор явно упомянут в вопросе или разборе.
INSERT IGNORE INTO question_appliance (question_id, appliance_id)
SELECT q.id, a.id
  FROM question q
  JOIN appliance a
    ON CHAR_LENGTH(SUBSTRING_INDEX(a.title, ' ', 1)) >= 5
   AND LOWER(CONCAT(q.question_text, ' ', COALESCE(q.explanation, '')))
       LIKE CONCAT('%', LOWER(SUBSTRING_INDEX(a.title, ' ', 1)), '%');

-- 2. Для остальных вопросов — приборы категории темы.
INSERT IGNORE INTO question_appliance (question_id, appliance_id)
SELECT q.id, a.id
  FROM question q
  JOIN topic t           ON t.id = q.topic_id
  JOIN topic_category tc ON tc.id = t.topic_category_id
  JOIN appliance_category ac ON
       (tc.code = 'LIGHTING'   AND ac.code = 'LIGHTING')
    OR (tc.code = 'HEATING'    AND ac.code IN ('CLIMATE', 'VENTILATION'))
    OR (tc.code = 'WATER'      AND ac.code = 'WATER_HEATING')
    OR (tc.code = 'APPLIANCES' AND ac.code IN
        ('COLD', 'LAUNDRY', 'COOKING', 'ENTERTAINMENT', 'COMPUTING', 'OTHER'))
  JOIN appliance a ON a.category_id = ac.id
 WHERE NOT EXISTS (
       SELECT 1 FROM question_appliance qa WHERE qa.question_id = q.id
 );

-- 3. Меры энергосбережения — через связанные приборы.
INSERT IGNORE INTO question_saving_action (question_id, saving_action_id)
SELECT DISTINCT qa.question_id, asa.saving_action_id
  FROM question_appliance qa
  JOIN appliance_saving_action asa ON asa.appliance_id = qa.appliance_id;

SELECT
    (SELECT COUNT(*) FROM question)              AS questions,
    (SELECT COUNT(*) FROM question_appliance)    AS question_appliance,
    (SELECT COUNT(*) FROM question_saving_action) AS question_saving_action;
