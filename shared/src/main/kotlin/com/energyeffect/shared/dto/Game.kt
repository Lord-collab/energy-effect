package com.energyeffect.shared.dto

import kotlinx.serialization.Serializable

@Serializable
data class SessionQuestionDto(
    val position: Int,
    val question: QuestionDto,
)

@Serializable
data class GameSessionDto(
    val id: Long,
    val mode: String,
    val status: String,
    val topicCategoryId: Int? = null,
    val difficultyLevelId: Int? = null,
    val roomId: Int? = null,
    val questionCount: Int = 0,
    val correctCount: Int = 0,
    val wrongCount: Int = 0,
    val score: Int = 0,
    val xpEarned: Int = 0,
    val coinsEarned: Int = 0,
)

@Serializable
data class StartSessionRequest(
    val topicCategoryId: Int? = null,
    val difficultyLevelId: Int? = null,
    val questionCount: Int = 10,
    val mode: String = "QUIZ",
    val questionIds: List<Int> = emptyList(),
)

@Serializable
data class AnswerRequest(
    val questionId: Int,
    val selectedOptionIds: List<Long> = emptyList(),
    val numericGiven: Double? = null,
    val responseMs: Int = 1000,
    val jokerUsed: String = "NONE",
)

@Serializable
data class FinishSessionResponse(
    val session: GameSessionDto,
    val player: PlayerDto,
    val unlockedAchievements: List<AchievementDto> = emptyList(),
)

@Serializable
data class AchievementDto(
    val id: Int,
    val code: String,
    val title: String,
    val description: String? = null,
    val criterion: String,
    val threshold: Int,
    val icon: String? = null,
    val rewardCoins: Int = 0,
    val rewardXp: Int = 0,
    val unlocked: Boolean = false,
    val progressValue: Int = 0,
    val unlockedAt: String? = null,
)

@Serializable
data class QuestionsResponse(
    val session: GameSessionDto,
    val questions: List<QuestionDto>,
)

@Serializable
data class AnswerResponse(
    val session: GameSessionDto,
    val result: AnswerResultDto,
)

@Serializable
data class AchievementsResponse(
    val achievements: List<AchievementDto>,
)
