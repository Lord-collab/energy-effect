package com.energyeffect.data.repository

import com.energyeffect.data.remote.EnergyApi
import com.energyeffect.shared.dto.DailyChallengeDto
import com.energyeffect.shared.dto.FiftyFiftyDto
import com.energyeffect.shared.dto.JokerShopResponse
import javax.inject.Inject
import javax.inject.Singleton

/** Набор дня, серия и джокеры считаются на сервере и в СУБД. */
@Singleton
class EngagementRepository @Inject constructor(
    private val api: EnergyApi,
) {

    suspend fun daily(): DailyChallengeDto = api.daily()

    suspend fun buyJoker(): JokerShopResponse = api.buyJoker()

    suspend fun useJoker(): JokerShopResponse = api.useJoker()

    suspend fun fiftyFifty(questionId: Int): FiftyFiftyDto = api.fiftyFifty(questionId)
}
