--liquibase formatted sql

--changeset energy-effect:V13
-- ============================================================================
--  V13__db_users.sql - пользователи СУБД и права
--
--  Зачем: до этой миграции сервер работал под одним пользователем `energy`
--  с полными правами на базу. Для пункта «целостность и безопасность»
--  права разделены по назначению:
--
--    energy_app   - рабочий пользователь сервера: только DML и вызов
--                   процедур/функций, без DDL;
--    energy_ro    - только чтение и вызов функций (отчёты, DBA);
--    energy_admin - миграции и обслуживание (DDL).
--
--  Учебные пароли видны в репозитории осознанно: база слушает только
--  localhost. Перед публикацией на сервере пароли меняются.
--
--  Миграция требует прав GRANT, поэтому apply-migrations.ps1 запускает
--  её от root, а не от рабочего пользователя.
-- ============================================================================

CREATE USER IF NOT EXISTS 'energy_app'@'%'   IDENTIFIED BY 'EnergyApp_2026!';
CREATE USER IF NOT EXISTS 'energy_ro'@'%'    IDENTIFIED BY 'EnergyRo_2026!';
CREATE USER IF NOT EXISTS 'energy_admin'@'%' IDENTIFIED BY 'EnergyAdmin_2026!';

-- Сервер: чтение, запись и вызов процедур. Структуру менять нельзя.
GRANT SELECT, INSERT, UPDATE, DELETE ON energy_effect_practice.* TO 'energy_app'@'%';
GRANT EXECUTE ON energy_effect_practice.* TO 'energy_app'@'%';

-- Отчёты: только чтение и функции расчёта.
GRANT SELECT ON energy_effect_practice.* TO 'energy_ro'@'%';
GRANT EXECUTE ON FUNCTION energy_effect_practice.fn_next_review_at      TO 'energy_ro'@'%';
GRANT EXECUTE ON FUNCTION energy_effect_practice.fn_player_level        TO 'energy_ro'@'%';
GRANT EXECUTE ON FUNCTION energy_effect_practice.fn_room_consumption    TO 'energy_ro'@'%';
GRANT EXECUTE ON FUNCTION energy_effect_practice.fn_room_cost_rub       TO 'energy_ro'@'%';
GRANT EXECUTE ON FUNCTION energy_effect_practice.fn_search_vector       TO 'energy_ro'@'%';
GRANT EXECUTE ON FUNCTION energy_effect_practice.fn_sim_comfort         TO 'energy_ro'@'%';
GRANT EXECUTE ON FUNCTION energy_effect_practice.fn_sim_comfort_limit   TO 'energy_ro'@'%';
GRANT EXECUTE ON FUNCTION energy_effect_practice.fn_sim_spent_rub       TO 'energy_ro'@'%';
GRANT EXECUTE ON FUNCTION energy_effect_practice.fn_streak_days         TO 'energy_ro'@'%';

-- Администратор базы: миграции, сиды, обслуживание.
GRANT ALL PRIVILEGES ON energy_effect_practice.* TO 'energy_admin'@'%';

FLUSH PRIVILEGES;
