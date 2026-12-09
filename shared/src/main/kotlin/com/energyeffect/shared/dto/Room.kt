package com.energyeffect.shared.dto

import kotlinx.serialization.Serializable

@Serializable
data class RoomApplianceDto(
    val applianceId: Int,
    val code: String,
    val title: String,
    val powerWatts: Double,
    val dailyHours: Double,
    val standbyWatts: Double,
    val quantity: Int = 1,
    val isOnline: Boolean = true,
    val kwhPerDay: Double = 0.0,
)

@Serializable
data class RoomDto(
    val id: Int,
    val code: String,
    val title: String,
    val description: String? = null,
    val levelNo: Int,
    val roomTypeTitle: String,
    val budgetRub: Double,
    val targetSavingPct: Double,
    val applianceCount: Int = 0,
)

/** Значения считает `v_room_energy` и функции СУБД. */
@Serializable
data class RoomEnergyDto(
    val roomId: Int,
    val roomCode: String,
    val roomTitle: String,
    val applianceKinds: Int,
    val applianceTotalQty: Int,
    val kwhPerDay: Double,
    val kwhPerYear: Double,
    val costPerYearRub: Double,
    val appliances: List<RoomApplianceDto> = emptyList(),
)

@Serializable
data class SavingActionDto(
    val id: Int,
    val code: String,
    val actionKind: String,
    val title: String,
    val description: String? = null,
    val comfortCost: Int = 0,
    val costRub: Double = 0.0,
    val paybackNote: String? = null,
    val applianceId: Int? = null,
    val applianceTitle: String? = null,
    val gainKwhPerYear: Double = 0.0,
    val savingRubPerYear: Double = 0.0,
    /** null, если мера окупается дольше 10 лет. */
    val paybackMonths: Int? = null,
)

@Serializable
data class EnergyClassDto(
    val id: Int,
    val code: String,
    val ordinal: Int,
    val title: String,
    val description: String? = null,
    val colorHex: String? = null,
    val refRatio: Double = 1.0,
    val applianceCount: Int = 0,
)

@Serializable
data class ApplianceInfoDto(
    val id: Int,
    val code: String,
    val title: String,
    val categoryTitle: String,
    val energyClassCode: String? = null,
    val energyClassTitle: String? = null,
    val powerWatts: Double,
    val dailyHours: Double,
    val standbyWatts: Double,
    val priceRub: Double? = null,
    val description: String? = null,
    val kwhPerYear: Double = 0.0,
)

@Serializable
data class SavingActionInfoDto(
    val id: Int,
    val code: String,
    val actionKind: String,
    val title: String,
    val description: String? = null,
    val comfortCost: Int = 0,
    val costRub: Double = 0.0,
    val paybackNote: String? = null,
    val applianceCount: Int = 0,
)

@Serializable
data class SimulationStepRequest(
    val applianceId: Int,
    val savingActionId: Int,
)

@Serializable
data class SimulationStepDto(
    val stepNo: Int,
    val applianceId: Int,
    val applianceTitle: String,
    val savingActionId: Int,
    val savingActionTitle: String,
    val kwhBefore: Double,
    val kwhAfter: Double,
    val savingKwh: Double,
    val savingRub: Double,
    val costRub: Double = 0.0,
    val comfortCost: Int = 0,
)

@Serializable
data class SimulationResultDto(
    val sessionId: Long,
    val roomId: Int,
    val roomTitle: String,
    val baselineKwhPerDay: Double,
    val currentKwhPerDay: Double,
    val savingPct: Double,
    val savingKwhPerYear: Double,
    val savingRubPerYear: Double,
    val budgetRub: Double,
    val spentRub: Double,
    val comfortPoints: Int,
    val comfortLimit: Int,
    val targetSavingPct: Double,
    val targetReached: Boolean,
    val grade: String,
    val xpEarned: Int,
    val coinsEarned: Int,
    val steps: List<SimulationStepDto> = emptyList(),
)

@Serializable
data class SimulationStateDto(
    val session: GameSessionDto,
    val steps: List<SimulationStepDto>,
    val baselineKwhPerDay: Double,
    val currentKwhPerDay: Double,
    val savingPct: Double,
    val savingRubPerYear: Double,
    val targetSavingPct: Double,
    val reached: Boolean,
    val budgetRub: Double = 0.0,
    val spentRub: Double = 0.0,
    val comfortPoints: Int = 0,
    val comfortLimit: Int = 3,
    val savingKwhPerYear: Double = 0.0,
)
