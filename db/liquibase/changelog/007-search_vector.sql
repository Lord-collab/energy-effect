--liquibase formatted sql

--changeset energy-effect:V7-1 splitStatements:false
-- ============================================================================
-- V7__search_vector.sql — поисковый вектор вопроса и полнотекстовый индекс
-- Проект «ЭнергоЭффект», СУБД MariaDB 11.4
--
-- Закрывает требование задания №13 «Расширенная система поиска и фильтрации
-- по темам, типам заданий, уровням сложности, приборам, способам
-- энергосбережения, ключевым словам».
--
-- Идея: для каждого вопроса поддерживается колонка `search_vector` —
-- это текст вопроса, разбор ответа, название темы и категории, склеенные
-- в одну строку. Полнотекстовый индекс по этой колонке позволяет искать
-- по ключевым словам сразу в тексте задания и в его тематике.
--
-- Почему не tsvector (как в PostgreSQL): MariaDB не поддерживает тип
-- tsvector, поэтому используется FULLTEXT-индекс по составной текстовой
-- колонке — эквивалент с тем же поведением поиска.
--
-- Вектор заполняется автоматически:
--   • BEFORE INSERT ON question — при создании вопроса;
--   • BEFORE UPDATE ON question — при изменении текста, разбора или темы.
-- BEFORE-триггер в MariaDB имеет право менять NEW, поэтому обновление
-- самой таблицы question из её же триггера не требуется.
--
-- Объекты, добавленные этой миграцией: 1 функция, 2 триггера, 1 индекс.
-- ============================================================================

SET NAMES utf8mb4

--changeset energy-effect:V7-2 splitStatements:false
SET time_zone = '+03:00'

--changeset energy-effect:V7-3 splitStatements:false

-- ----------------------------------------------------------------------------
-- Колонка поискового вектора и полнотекстовый индекс по ней
-- ----------------------------------------------------------------------------
ALTER TABLE question
    ADD COLUMN search_vector VARCHAR(2048) NULL
        COMMENT 'Поисковый текст: вопрос + разбор + тема + категория' AFTER explanation,
    ADD FULLTEXT KEY ft_question_search_vector (search_vector)

--changeset energy-effect:V7-4 splitStatements:false


-- ----------------------------------------------------------------------------
-- ФУНКЦИЯ 5. fn_search_vector — поисковый текст вопроса
--   Склеивает: текст вопроса + разбор ответа + название темы + категорию.
--   Длина ограничена 2048 символами — этого достаточно для полнотекстового
--   индекса и не раздувает строку таблицы.
-- ----------------------------------------------------------------------------
DROP FUNCTION IF EXISTS fn_search_vector

--changeset energy-effect:V7-5 splitStatements:false
CREATE FUNCTION fn_search_vector(
    p_question_id INT UNSIGNED,
    p_text        VARCHAR(1024),
    p_explanation VARCHAR(1024),
    p_topic_id    SMALLINT UNSIGNED
)
RETURNS VARCHAR(2048)
READS SQL DATA
COMMENT 'Поисковый текст вопроса: текст + разбор + тема + категория'
BEGIN
    DECLARE v_topic    VARCHAR(96);
    DECLARE v_category VARCHAR(64);
    DECLARE v_result   VARCHAR(2048);

    SELECT t.title, tc.title INTO v_topic, v_category
      FROM topic t
      JOIN topic_category tc ON tc.id = t.topic_category_id
     WHERE t.id = p_topic_id;

    SET v_result = CONCAT_WS(' ',
        COALESCE(p_text, ''),
        COALESCE(p_explanation, ''),
        COALESCE(v_topic, ''),
        COALESCE(v_category, ''));

    RETURN LEFT(COALESCE(v_result, ''), 2048);
END

--changeset energy-effect:V7-6 splitStatements:false

-- ----------------------------------------------------------------------------
-- ТРИГГЕР 11. trg_question_search_vector_ins
--   Вектор вычисляется до вставки строки, поэтому он сразу попадает
--   в полнотекстовый индекс.
-- ----------------------------------------------------------------------------
DROP TRIGGER IF EXISTS trg_question_search_vector_ins

--changeset energy-effect:V7-7 splitStatements:false
CREATE TRIGGER trg_question_search_vector_ins
BEFORE INSERT ON question
FOR EACH ROW
BEGIN
    SET NEW.search_vector = fn_search_vector(
        NEW.id, NEW.question_text, NEW.explanation, NEW.topic_id
    );
END

--changeset energy-effect:V7-8 splitStatements:false

-- ----------------------------------------------------------------------------
-- ТРИГГЕР 12. trg_question_search_vector_upd
--   Вектор пересчитывается при изменении текста вопроса, разбора ответа
--   или привязки к теме.
-- ----------------------------------------------------------------------------
DROP TRIGGER IF EXISTS trg_question_search_vector_upd

--changeset energy-effect:V7-9 splitStatements:false
CREATE TRIGGER trg_question_search_vector_upd
BEFORE UPDATE ON question
FOR EACH ROW
BEGIN
    IF NOT (NEW.question_text <=> OLD.question_text
        AND NEW.explanation  <=> OLD.explanation
        AND NEW.topic_id     <=> OLD.topic_id) THEN

        SET NEW.search_vector = fn_search_vector(
            NEW.id, NEW.question_text, NEW.explanation, NEW.topic_id
        );
    END IF;
END

--changeset energy-effect:V7-10 splitStatements:false

-- ----------------------------------------------------------------------------
-- Наполнение вектора для уже существующих вопросов (если миграция
-- применяется поверх базы с данными, а не через полное пересоздание).
-- ----------------------------------------------------------------------------
UPDATE question q
   SET q.search_vector = fn_search_vector(
           q.id, q.question_text, q.explanation, q.topic_id
       )
 WHERE q.search_vector IS NULL
    OR q.search_vector <> fn_search_vector(
           q.id, q.question_text, q.explanation, q.topic_id
       )
