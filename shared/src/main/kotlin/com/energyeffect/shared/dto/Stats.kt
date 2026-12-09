package com.energyeffect.shared.dto

import kotlinx.serialization.Serializable

@Serializable
data class PlayerStatsDto(
    val playerId: Long,
    val username: String,
    val displayName: String,
    val xp: Int,
    val coins: Int,
    val levelNo: Int,
    val totalAnswers: Int,
    val correctAnswers: Int,
    val accuracyPct: Double,
    val finishedSessions: Int,
    val bestScore: Int,
    val kwhSaved: Double,
    val achievementsUnlocked: Int,
    val questionsInReview: Int,
    val questionsInProgress: Int,
    val avgResponseMs: Int,
    val streakDays: Int = 0,
    val jokers: Int = 0,
)

/** `answeredToday` считает только сегодняшний набор, не все ответы за день. */
@Serializable
data class DailyChallengeDto(
    val date: String,
    val target: Int,
    val answeredToday: Int,
    val completed: Boolean,
    val questionIds: List<Int> = emptyList(),
)

@Serializable
data class JokerShopResponse(
    val coins: Int,
    val jokers: Int,
    val price: Int,
    val purchased: Boolean = false,
)

/** Скрытые варианты выбирает сервер — только он знает правильный ответ. */
@Serializable
data class FiftyFiftyDto(
    val hiddenOptionIds: List<Long> = emptyList(),
    val jokers: Int = 0,
    val used: Boolean = false,
)

@Serializable
data class CategoryMasteryDto(
    val topicCategoryId: Int,
    val categoryCode: String,
    val categoryTitle: String,
    val answersTotal: Int,
    val answersCorrect: Int,
    val masteryPct: Double,
    val categoryRank: Int,
    val masteryGrade: String,
)

@Serializable
data class LeaderboardEntryDto(
    val rank: Int,
    val playerId: Long,
    val username: String,
    val displayName: String,
    val levelNo: Int,
    val xp: Int,
    val coins: Int,
    val correctAnswers: Int,
    val totalAnswers: Int,
    val sessionsFinished: Int,
    val kwhSaved: Double,
)

@Serializable
data class DueReviewDto(
    val questionId: Int,
    val questionText: String,
    val categoryTitle: String,
    val repetitions: Int,
    val wrongCount: Int,
    val easeFactor: Double,
    val nextReviewAt: String? = null,
    val overdueDays: Int = 0,
)

/** Бейдж показывает ровно то, что откроется на экране повторения. */
@Serializable
data class DueCountDto(
    val count: Int = 0,
)

@Serializable
data class AnalyticsResponse(
    val stats: PlayerStatsDto,
    val mastery: List<CategoryMasteryDto> = emptyList(),
    val dueForReview: List<DueReviewDto> = emptyList(),
)

@Serializable
data class ProgressDayDto(
    val day: String,
    val answers: Int,
    val correct: Int,
    val xpEarned: Int,
    val accuracyPct: Double,
    val sessions: Int,
)
