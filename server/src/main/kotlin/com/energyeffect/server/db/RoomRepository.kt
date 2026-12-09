package com.energyeffect.server.db

import com.energyeffect.shared.dto.RoomApplianceDto
import com.energyeffect.shared.dto.RoomDto
import com.energyeffect.shared.dto.RoomEnergyDto
import com.energyeffect.shared.dto.SavingActionDto
import com.energyeffect.shared.dto.SimulationStepDto
import java.sql.Types

/** Потребление комнаты считают `fn_room_consumption` / `fn_room_cost_rub`. */
object RoomRepository {

    fun rooms(): List<RoomDto> = Database.use { conn ->
        conn.selectList(
            """
            SELECT r.id, r.code, r.title, r.description, r.level_no,
                   r.budget_rub, r.target_saving_pct,
                   rt.title AS room_type_title,
                   (SELECT COUNT(*) FROM room_appliance ra WHERE ra.room_id = r.id) AS appliance_count
              FROM room r
              JOIN room_type rt ON rt.id = r.room_type_id
             ORDER BY r.level_no
            """.trimIndent(),
        ) { rs ->
            RoomDto(
                id = rs.getInt("id"),
                code = rs.getString("code"),
                title = rs.getString("title"),
                description = rs.getString("description"),
                levelNo = rs.getInt("level_no"),
                roomTypeTitle = rs.getString("room_type_title"),
                budgetRub = rs.getDouble("budget_rub"),
                targetSavingPct = rs.getDouble("target_saving_pct"),
                applianceCount = rs.getInt("appliance_count"),
            )
        }
    }

    fun room(roomId: Int): RoomDto? = rooms().firstOrNull { it.id == roomId }

    fun baseline(roomId: Int): Double = Database.use { conn ->
        conn.selectList("SELECT fn_room_consumption(?, 1) AS kwh", listOf<Any?>(roomId)) {
            it.getDouble("kwh")
        }.firstOrNull() ?: 0.0
    }

    fun appliances(roomId: Int): List<RoomApplianceDto> = Database.use { conn ->
        conn.selectList(
            """
            SELECT a.id, a.code, a.title, a.power_watts, a.daily_hours, a.standby_watts,
                   ra.quantity, ra.is_online, ra.hours_override
              FROM room_appliance ra
              JOIN appliance a ON a.id = ra.appliance_id
             WHERE ra.room_id = ?
             ORDER BY a.title
            """.trimIndent(),
            listOf<Any?>(roomId),
        ) { rs ->
            val quantity = rs.getInt("quantity")
            val powerWatts = rs.getDouble("power_watts")
            val standby = rs.getDouble("standby_watts")
            val hoursOverride = rs.getDouble("hours_override").takeIf { !rs.wasNull() }
            val hours = hoursOverride ?: rs.getDouble("daily_hours")
            val kwhPerDay = quantity * (powerWatts * hours + standby * 24) / 1000.0

            RoomApplianceDto(
                applianceId = rs.getInt("id"),
                code = rs.getString("code"),
                title = rs.getString("title"),
                powerWatts = powerWatts,
                dailyHours = hours,
                standbyWatts = standby,
                quantity = quantity,
                isOnline = rs.getBoolean("is_online"),
                kwhPerDay = kwhPerDay,
            )
        }
    }

    fun energy(roomId: Int, tariff: Double): RoomEnergyDto? = Database.use { conn ->
        conn.selectList(
            """
            SELECT re.room_id, re.room_code, re.room_title, re.appliance_kinds,
                   re.appliance_total_qty, re.kwh_per_day, re.kwh_per_year,
                   fn_room_cost_rub(re.room_id, 365, ?) AS cost_per_year
              FROM v_room_energy re
             WHERE re.room_id = ?
            """.trimIndent(),
            listOf<Any?>(tariff, roomId),
        ) { rs ->
            RoomEnergyDto(
                roomId = rs.getInt("room_id"),
                roomCode = rs.getString("room_code"),
                roomTitle = rs.getString("room_title"),
                applianceKinds = rs.getInt("appliance_kinds"),
                applianceTotalQty = rs.getInt("appliance_total_qty"),
                kwhPerDay = rs.getDouble("kwh_per_day"),
                kwhPerYear = rs.getDouble("kwh_per_year"),
                costPerYearRub = rs.getDouble("cost_per_year"),
            )
        }.firstOrNull()?.copy(appliances = appliances(roomId))
    }

    fun savingActions(roomId: Int, tariffBynPerKwh: Double = 0.2581): List<SavingActionDto> = Database.use { conn ->
        conn.selectList(
            """
            SELECT sa.id, sa.code, sa.action_kind, sa.title, sa.description,
                   sa.comfort_cost, sa.cost_rub, sa.payback_note,
                   a.id AS appliance_id, a.title AS appliance_title,
                   asa.gain_kwh_per_year
              FROM room_appliance ra
              JOIN appliance a               ON a.id = ra.appliance_id
              JOIN appliance_saving_action asa ON asa.appliance_id = a.id
              JOIN saving_action sa          ON sa.id = asa.saving_action_id
             WHERE ra.room_id = ?
             ORDER BY sa.id, a.title
            """.trimIndent(),
            listOf<Any?>(roomId),
        ) { rs ->
            val gainKwh = rs.getDouble("gain_kwh_per_year")
            val cost = rs.getDouble("cost_rub")
            val savingRub = gainKwh * tariffBynPerKwh
            SavingActionDto(
                id = rs.getInt("id"),
                code = rs.getString("code"),
                actionKind = rs.getString("action_kind"),
                title = rs.getString("title"),
                description = rs.getString("description"),
                comfortCost = rs.getInt("comfort_cost"),
                costRub = cost,
                paybackNote = rs.getString("payback_note"),
                applianceId = rs.getInt("appliance_id"),
                applianceTitle = rs.getString("appliance_title"),
                gainKwhPerYear = gainKwh,
                savingRubPerYear = savingRub,
                paybackMonths = if (savingRub > 0) {
                    val months = (cost / (savingRub / 12.0)).toInt().coerceAtLeast(1)
                    if (months <= 120) months else null
                } else {
                    null
                },
            )
        }
    }

    fun lastAfter(sessionId: Long): Double = Database.use { conn ->
        conn.selectList(
            "SELECT kwh_after FROM simulation_step WHERE session_id = ? ORDER BY step_no DESC LIMIT 1",
            listOf<Any?>(sessionId),
        ) { it.getDouble("kwh_after") }.firstOrNull() ?: Double.NaN
    }

    fun maxStep(sessionId: Long): Int = Database.use { conn ->
        conn.selectList(
            "SELECT COALESCE(MAX(step_no), 0) AS n FROM simulation_step WHERE session_id = ?",
            listOf<Any?>(sessionId),
        ) { it.getInt("n") }.firstOrNull() ?: 0
    }

    fun recordStep(
        sessionId: Long,
        stepNo: Int,
        applianceId: Int,
        savingActionId: Int,
        kwhBefore: Double,
        kwhAfter: Double,
        savingKwh: Double,
        savingRub: Double,
    ) = Database.use { conn ->
        conn.update(
            """
            INSERT INTO simulation_step
                (session_id, step_no, appliance_id, saving_action_id,
                 kwh_before, kwh_after, saving_kwh, saving_rub)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent(),
            listOf<Any?>(sessionId, stepNo, applianceId, savingActionId, kwhBefore, kwhAfter, savingKwh, savingRub),
        )
    }

    fun steps(sessionId: Long): List<SimulationStepDto> = Database.use { conn ->
        conn.selectList(
            """
            SELECT ss.step_no, ss.appliance_id, a.title AS appliance_title,
                   ss.saving_action_id, sa.title AS action_title,
                   ss.kwh_before, ss.kwh_after, ss.saving_kwh, ss.saving_rub,
                   sa.cost_rub, sa.comfort_cost
              FROM simulation_step ss
              JOIN appliance a    ON a.id = ss.appliance_id
              LEFT JOIN saving_action sa ON sa.id = ss.saving_action_id
             WHERE ss.session_id = ?
             ORDER BY ss.step_no
            """.trimIndent(),
            listOf<Any?>(sessionId),
        ) { rs ->
            SimulationStepDto(
                stepNo = rs.getInt("step_no"),
                applianceId = rs.getInt("appliance_id"),
                applianceTitle = rs.getString("appliance_title"),
                savingActionId = rs.getInt("saving_action_id"),
                savingActionTitle = rs.getString("action_title") ?: "—",
                kwhBefore = rs.getDouble("kwh_before"),
                kwhAfter = rs.getDouble("kwh_after"),
                savingKwh = rs.getDouble("saving_kwh"),
                savingRub = rs.getDouble("saving_rub"),
                costRub = rs.getDouble("cost_rub"),
                comfortCost = rs.getInt("comfort_cost"),
            )
        }
    }

    fun gainKwhPerYear(applianceId: Int, savingActionId: Int): Double = Database.use { conn ->
        conn.selectList(
            "SELECT gain_kwh_per_year FROM appliance_saving_action WHERE appliance_id = ? AND saving_action_id = ?",
            listOf<Any?>(applianceId, savingActionId),
        ) { it.getDouble("gain_kwh_per_year") }.firstOrNull() ?: 0.0
    }

    /** Возвращает null, если мера к прибору неприменима. */
    fun measureInfo(applianceId: Int, savingActionId: Int): MeasureInfo? = Database.use { conn ->
        conn.selectList(
            """
            SELECT asa.gain_kwh_per_year, sa.cost_rub, sa.comfort_cost
              FROM appliance_saving_action asa
              JOIN saving_action sa ON sa.id = asa.saving_action_id
             WHERE asa.appliance_id = ? AND asa.saving_action_id = ?
            """.trimIndent(),
            listOf<Any?>(applianceId, savingActionId),
        ) { rs ->
            MeasureInfo(
                gainKwhPerYear = rs.getDouble("gain_kwh_per_year"),
                costRub = rs.getDouble("cost_rub"),
                comfortCost = rs.getInt("comfort_cost"),
            )
        }.firstOrNull()
    }

    fun spentRub(sessionId: Long): Double = Database.use { conn ->
        conn.selectList("SELECT fn_sim_spent_rub(?) AS v", listOf<Any?>(sessionId)) {
            it.getDouble("v")
        }.firstOrNull() ?: 0.0
    }

    fun comfortPoints(sessionId: Long): Int = Database.use { conn ->
        conn.selectList("SELECT fn_sim_comfort(?) AS v", listOf<Any?>(sessionId)) {
            it.getInt("v")
        }.firstOrNull() ?: 0
    }

    fun comfortLimit(): Int = Database.use { conn ->
        conn.selectList("SELECT fn_sim_comfort_limit() AS v") {
            it.getInt("v")
        }.firstOrNull() ?: 3
    }

    fun isApplied(sessionId: Long, applianceId: Int, savingActionId: Int): Boolean =
        Database.use { conn ->
            conn.selectList(
                """
                SELECT COUNT(*) AS n
                  FROM simulation_step
                 WHERE session_id = ? AND appliance_id = ? AND saving_action_id = ?
                """.trimIndent(),
                listOf<Any?>(sessionId, applianceId, savingActionId),
            ) { it.getInt("n") }.firstOrNull() ?: 0 > 0
        }

    fun deleteStep(sessionId: Long, stepNo: Int, tariff: Double) = Database.use { conn ->
        conn.update(
            "DELETE FROM simulation_step WHERE session_id = ? AND step_no = ?",
            listOf<Any?>(sessionId, stepNo),
        )
        conn.prepareCall("{CALL sp_recalc_simulation_steps(?, ?)}").use { st ->
            st.setLong(1, sessionId)
            st.setDouble(2, tariff)
            st.execute()
        }
    }

    fun recalcSteps(sessionId: Long, tariff: Double) = Database.use { conn ->
        conn.prepareCall("{CALL sp_recalc_simulation_steps(?, ?)}").use { st ->
            st.setLong(1, sessionId)
            st.setDouble(2, tariff)
            st.execute()
        }
    }

    /** Оценку, XP и монеты начисляет `sp_finish_simulation`. */
    fun finishSimulation(sessionId: Long): SimulationFinish = Database.use { conn ->
        conn.prepareCall("{CALL sp_finish_simulation(?, ?, ?, ?, ?, ?)}").use { st ->
            st.setLong(1, sessionId)
            st.registerOutParameter(2, Types.INTEGER)
            st.registerOutParameter(3, Types.INTEGER)
            st.registerOutParameter(4, Types.VARCHAR)
            st.registerOutParameter(5, Types.DECIMAL)
            st.registerOutParameter(6, Types.DECIMAL)
            st.execute()
            SimulationFinish(
                xpEarned = st.getInt(2),
                coinsEarned = st.getInt(3),
                grade = st.getString(4) ?: "Новичок",
                savedPct = st.getBigDecimal(5)?.toDouble() ?: 0.0,
                targetSavingPct = st.getBigDecimal(6)?.toDouble() ?: 0.0,
            )
        }
    }
}

data class MeasureInfo(
    val gainKwhPerYear: Double,
    val costRub: Double,
    val comfortCost: Int,
)

data class SimulationFinish(
    val xpEarned: Int,
    val coinsEarned: Int,
    val grade: String,
    val savedPct: Double,
    val targetSavingPct: Double,
)
