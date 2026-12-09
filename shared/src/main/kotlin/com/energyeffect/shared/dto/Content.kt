package com.energyeffect.shared.dto

import kotlinx.serialization.Serializable

@Serializable
data class TopicCategoryDto(
    val id: Int,
    val code: String,
    val title: String,
    val icon: String? = null,
    val questionCount: Int = 0,
)

@Serializable
data class TopicDto(
    val id: Int,
    val categoryId: Int,
    val code: String,
    val title: String,
)

@Serializable
data class AnswerOptionDto(
    val id: Long,
    val position: Int,
    val text: String,
    val isCorrect: Boolean = false,
)

/** Правильный ответ клиенту не отдаётся — только варианты и метаданные. */
@Serializable
data class QuestionDto(
    val id: Int,
    val questionType: String,
    val text: String,
    val explanation: String? = null,
    val categoryTitle: String,
    val topicTitle: String,
    val difficultyLevel: Int,
    val basePoints: Int,
    val timeLimitSec: Int,
    val numericTolerance: Double? = null,
    val options: List<AnswerOptionDto> = emptyList(),
)

@Serializable
data class AnswerResultDto(
    val isCorrect: Boolean,
    val correctOptionIds: List<Long> = emptyList(),
    val numericAnswer: Double? = null,
    val explanation: String? = null,
    val pointsAwarded: Int = 0,
    val xpEarned: Int = 0,
    val coinsEarned: Int = 0,
    val nextReviewAt: String? = null,
)
