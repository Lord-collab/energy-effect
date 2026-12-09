package com.energyeffect.data.repository

import com.energyeffect.data.remote.EnergyApi
import com.energyeffect.shared.dto.RoomApplianceDto
import com.energyeffect.shared.dto.RoomDto
import com.energyeffect.shared.dto.RoomEnergyDto
import com.energyeffect.shared.dto.SavingActionDto
import com.energyeffect.shared.dto.SimulationResultDto
import com.energyeffect.shared.dto.SimulationStateDto
import com.energyeffect.shared.dto.SimulationStepRequest
import javax.inject.Inject
import javax.inject.Singleton

/** Расход и экономию считают функции СУБД, клиент только показывает результат. */
@Singleton
class SimulatorRepository @Inject constructor(
    private val api: EnergyApi,
) {

    suspend fun rooms(): List<RoomDto> = api.rooms()

    suspend fun energy(roomId: Int): RoomEnergyDto = api.roomEnergy(roomId)

    suspend fun appliances(roomId: Int): List<RoomApplianceDto> = api.roomAppliances(roomId)

    suspend fun actions(roomId: Int): List<SavingActionDto> = api.roomActions(roomId)

    suspend fun start(roomId: Int): SimulationStateDto = api.startSimulation(roomId)

    suspend fun applyStep(
        sessionId: Long,
        applianceId: Int,
        savingActionId: Int,
    ): SimulationStateDto = api.applyStep(sessionId, SimulationStepRequest(applianceId, savingActionId))

    suspend fun deleteStep(sessionId: Long, stepNo: Int): SimulationStateDto =
        api.deleteStep(sessionId, stepNo)

    suspend fun finish(sessionId: Long): SimulationResultDto = api.finishSimulation(sessionId)
}
