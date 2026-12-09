package com.energyeffect.server.db

import com.energyeffect.shared.dto.ApplianceInfoDto
import com.energyeffect.shared.dto.DifficultyRefDto
import com.energyeffect.shared.dto.EnergyClassDto
import com.energyeffect.shared.dto.SavingActionInfoDto

object ReferenceRepository {

    fun energyClasses(): List<EnergyClassDto> = Database.use { conn ->
        conn.selectList(
            """
            SELECT ec.id, ec.code, ec.ordinal, ec.title, ec.description,
                   ec.color_hex, ec.ref_ratio,
                   COUNT(a.id) AS appliance_count
              FROM energy_class ec
              LEFT JOIN appliance a ON a.energy_class_id = ec.id
             GROUP BY ec.id, ec.code, ec.ordinal, ec.title, ec.description,
                      ec.color_hex, ec.ref_ratio
             ORDER BY ec.ordinal
            """.trimIndent(),
        ) { rs ->
            EnergyClassDto(
                id = rs.getInt("id"),
                code = rs.getString("code"),
                ordinal = rs.getInt("ordinal"),
                title = rs.getString("title"),
                description = rs.getString("description"),
                colorHex = rs.getString("color_hex"),
                refRatio = rs.getDouble("ref_ratio"),
                applianceCount = rs.getInt("appliance_count"),
            )
        }
    }

    fun appliances(): List<ApplianceInfoDto> = Database.use { conn ->
        conn.selectList(
            """
            SELECT a.id, a.code, a.title, ac.title AS category_title,
                   ec.code AS energy_class_code, ec.title AS energy_class_title,
                   a.power_watts, a.daily_hours, a.standby_watts,
                   a.price_rub, a.description,
                   ROUND(a.power_watts * a.daily_hours / 1000.0 * 365, 2) AS kwh_per_year
              FROM appliance a
              JOIN appliance_category ac ON ac.id = a.category_id
              LEFT JOIN energy_class ec ON ec.id = a.energy_class_id
             ORDER BY ac.title, a.title
            """.trimIndent(),
        ) { rs ->
            ApplianceInfoDto(
                id = rs.getInt("id"),
                code = rs.getString("code"),
                title = rs.getString("title"),
                categoryTitle = rs.getString("category_title"),
                energyClassCode = rs.getString("energy_class_code"),
                energyClassTitle = rs.getString("energy_class_title"),
                powerWatts = rs.getDouble("power_watts"),
                dailyHours = rs.getDouble("daily_hours"),
                standbyWatts = rs.getDouble("standby_watts"),
                priceRub = rs.getDouble("price_rub").takeIf { !rs.wasNull() },
                description = rs.getString("description"),
                kwhPerYear = rs.getDouble("kwh_per_year"),
            )
        }
    }

    fun difficulties(): List<DifficultyRefDto> = Database.use { conn ->
        conn.selectList(
            "SELECT id, level_no, title, base_points FROM difficulty_level ORDER BY level_no",
        ) { rs ->
            DifficultyRefDto(
                id = rs.getInt("id"),
                levelNo = rs.getInt("level_no"),
                title = rs.getString("title"),
                basePoints = rs.getInt("base_points"),
            )
        }
    }

    fun savingActions(): List<SavingActionInfoDto> = Database.use { conn ->
        conn.selectList(
            """
            SELECT sa.id, sa.code, sa.action_kind, sa.title, sa.description,
                   sa.comfort_cost, sa.cost_rub, sa.payback_note,
                   COUNT(asa.appliance_id) AS appliance_count
              FROM saving_action sa
              LEFT JOIN appliance_saving_action asa ON asa.saving_action_id = sa.id
             GROUP BY sa.id, sa.code, sa.action_kind, sa.title, sa.description,
                      sa.comfort_cost, sa.cost_rub, sa.payback_note
             ORDER BY sa.title
            """.trimIndent(),
        ) { rs ->
            SavingActionInfoDto(
                id = rs.getInt("id"),
                code = rs.getString("code"),
                actionKind = rs.getString("action_kind"),
                title = rs.getString("title"),
                description = rs.getString("description"),
                comfortCost = rs.getInt("comfort_cost"),
                costRub = rs.getDouble("cost_rub"),
                paybackNote = rs.getString("payback_note"),
                applianceCount = rs.getInt("appliance_count"),
            )
        }
    }
}
