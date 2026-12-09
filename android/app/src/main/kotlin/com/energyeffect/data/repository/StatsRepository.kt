package com.energyeffect.data.repository

import com.energyeffect.data.remote.EnergyApi
import com.energyeffect.shared.dto.CategoryMasteryDto
import com.energyeffect.shared.dto.LeaderboardEntryDto
import com.energyeffect.shared.dto.PlayerStatsDto
import com.energyeffect.shared.dto.ProgressDayDto
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StatsRepository @Inject constructor(
    private val api: EnergyApi,
) {

    suspend fun stats(): PlayerStatsDto = api.myStats()

    suspend fun mastery(): List<CategoryMasteryDto> = api.mastery()

    suspend fun progressDays(days: Int = 30): List<ProgressDayDto> = api.progressDays(days)

    suspend fun leaderboard(limit: Int = 20): List<LeaderboardEntryDto> = api.leaderboard(limit)

    suspend fun achievements() = api.myAchievements()
}
