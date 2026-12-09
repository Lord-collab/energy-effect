--liquibase formatted sql

--changeset energy-effect:V12
-- ============================================================================
--  V12__question_links.sql - прямые связи вопроса с приборами и мерами
--
--  Зачем: до этой миграции фильтр поиска «по прибору» и «по мере» работал
--  через CASE в Kotlin, сопоставляя категории. Для курсовой по СУБД связь
--  должна храниться в базе, а не в коде сервера.
--
--  question_appliance      - M:N: вопрос ↔ прибор;
--  question_saving_action  - M:N: вопрос ↔ способ энергосбережения.
--
--  Наполнение выполняет seed/12_question_links.sql — после того как
--  загружены вопросы и справочники (миграции идут раньше сидов).
-- ============================================================================

CREATE TABLE question_appliance (
    question_id  INT UNSIGNED NOT NULL,
    appliance_id INT UNSIGNED NOT NULL,
    PRIMARY KEY (question_id, appliance_id),
    KEY idx_qa_appliance (appliance_id),
    CONSTRAINT fk_qa_question
        FOREIGN KEY (question_id)  REFERENCES question (id)  ON DELETE CASCADE,
    CONSTRAINT fk_qa_appliance
        FOREIGN KEY (appliance_id) REFERENCES appliance (id) ON DELETE CASCADE
) ENGINE = InnoDB COMMENT = 'M:N: вопрос банка ↔ бытовой прибор';

CREATE TABLE question_saving_action (
    question_id      INT UNSIGNED NOT NULL,
    saving_action_id INT UNSIGNED NOT NULL,
    PRIMARY KEY (question_id, saving_action_id),
    KEY idx_qsa_action (saving_action_id),
    CONSTRAINT fk_qsa_question
        FOREIGN KEY (question_id)      REFERENCES question (id)      ON DELETE CASCADE,
    CONSTRAINT fk_qsa_action
        FOREIGN KEY (saving_action_id) REFERENCES saving_action (id) ON DELETE CASCADE
) ENGINE = InnoDB COMMENT = 'M:N: вопрос банка ↔ способ энергосбережения';
