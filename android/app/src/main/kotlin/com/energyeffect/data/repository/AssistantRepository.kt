package com.energyeffect.data.repository

import com.energyeffect.data.remote.EnergyApi
import com.energyeffect.shared.dto.AssistantRequest
import com.energyeffect.shared.dto.AssistantResponse
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AssistantRepository @Inject constructor(
    private val api: EnergyApi,
) {
    suspend fun ask(question: String): AssistantResponse =
        api.askAssistant(AssistantRequest(question = question))
}
