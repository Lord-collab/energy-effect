package com.energyeffect.shared.dto

import kotlinx.serialization.Serializable

/** Строка `v_teacher_overview`: прогресс, точность, активность, слабая категория. */
@Serializable
data class TeacherStudentDto(
    val playerId: Long,
    val username: String,
    val displayName: String,
    val roleCode: String,
    val levelNo: Int,
    val xp: Int,
    val coins: Int,
    val totalAnswers: Int,
    val correctAnswers: Int,
    val accuracyPct: Double,
    val finishedSessions: Int,
    val questionsInReview: Int,
    val achievementsUnlocked: Int,
    val kwhSaved: Double,
    val avgResponseMs: Int,
    val activeDays: Int,
    val lastActivity: String? = null,
    val weakestCategory: String? = null,
    val weakestCategoryPct: Double? = null,
    val recommendedTopic: String? = null,
)

@Serializable
data class AdminOptionDto(
    val id: Long,
    val position: Int,
    val optionText: String,
    val isCorrect: Boolean = false,
)

/** В админском DTO виден правильный вариант — преподаватель редактирует ключ. */
@Serializable
data class AdminQuestionDto(
    val id: Int,
    val topicId: Int,
    val topicTitle: String,
    val categoryTitle: String,
    val difficultyId: Int,
    val difficultyLevel: Int,
    val questionType: String,
    val questionText: String,
    val explanation: String? = null,
    val sourceRef: String? = null,
    val numericAnswer: Double? = null,
    val numericTolerance: Double? = null,
    val isPublished: Boolean = true,
    val tagCodes: String? = null,
    val options: List<AdminOptionDto> = emptyList(),
)

@Serializable
data class TopicUpsertRequest(
    val id: Int? = null,
    val categoryId: Int,
    val code: String,
    val title: String,
    val summary: String? = null,
)

@Serializable
data class AnswerOptionUpsertRequest(
    val id: Long? = null,
    val position: Int,
    val optionText: String,
    val isCorrect: Boolean = false,
)

@Serializable
data class QuestionUpsertRequest(
    val id: Int? = null,
    val topicId: Int,
    val difficultyLevelId: Int,
    val questionType: String,
    val questionText: String,
    val explanation: String? = null,
    val sourceRef: String? = null,
    val numericAnswer: Double? = null,
    val numericTolerance: Double? = null,
    val isPublished: Boolean = true,
    val options: List<AnswerOptionUpsertRequest> = emptyList(),
)

@Serializable
data class ApplianceUpsertRequest(
    val id: Int? = null,
    val categoryId: Int,
    val code: String,
    val title: String,
    val powerWatts: Double,
    val dailyHours: Double = 1.0,
    val standbyWatts: Double = 0.0,
    val energyClassId: Int? = null,
    val priceRub: Double? = null,
    val lifespanYears: Int? = null,
    val description: String? = null,
)

@Serializable
data class SavingActionUpsertRequest(
    val id: Int? = null,
    val code: String,
    val actionKind: String,
    val title: String,
    val description: String? = null,
    val comfortCost: Int = 0,
    val costRub: Double = 0.0,
    val paybackNote: String? = null,
)

@Serializable
data class AchievementUpsertRequest(
    val id: Int? = null,
    val code: String,
    val title: String,
    val description: String,
    val criterion: String,
    val threshold: Double,
    val icon: String? = null,
    val rewardCoins: Int = 0,
    val rewardXp: Int = 0,
    val sortOrder: Int = 0,
)

@Serializable
data class AdminMutationDto(
    val entity: String,
    val id: Int,
    val created: Boolean,
    val message: String,
)

@Serializable
data class ImportResultDto(
    val questions: Int = 0,
    val options: Int = 0,
    val topics: Int = 0,
    val appliances: Int = 0,
    val actions: Int = 0,
    val errors: List<String> = emptyList(),
)

@Serializable
data class TeacherReportDto(
    val totalStudents: Int = 0,
    val totalAnswers: Int = 0,
    val totalCorrect: Int = 0,
    val avgAccuracyPct: Double = 0.0,
    val totalSessions: Int = 0,
    val totalKwhSaved: Double = 0.0,
    val weakStudents: Int = 0,
)

@Serializable
data class ImportOptionDto(
    val position: Int,
    val optionText: String,
    val isCorrect: Boolean = false,
)

/** Тема и сложность задаются кодами, а не id. */
@Serializable
data class ImportQuestionDto(
    val topicCode: String,
    val questionText: String,
    val difficultyLevelNo: Int = 1,
    val questionType: String = "ONE_CHOICE",
    val explanation: String? = null,
    val sourceRef: String? = null,
    val numericAnswer: Double? = null,
    val numericTolerance: Double? = null,
    val isPublished: Boolean = true,
    val options: List<ImportOptionDto> = emptyList(),
)

@Serializable
data class ImportQuestionsRequest(
    val questions: List<ImportQuestionDto> = emptyList(),
)

@Serializable
data class ExportOptionDto(
    val position: Int,
    val optionText: String,
    val isCorrect: Boolean = false,
)

@Serializable
data class ExportQuestionDto(
    val id: Int,
    val topicCode: String,
    val topicTitle: String,
    val categoryTitle: String,
    val difficultyLevelNo: Int,
    val difficultyTitle: String,
    val questionType: String,
    val questionText: String,
    val explanation: String? = null,
    val sourceRef: String? = null,
    val numericAnswer: Double? = null,
    val numericTolerance: Double? = null,
    val isPublished: Boolean = true,
    val options: List<ExportOptionDto> = emptyList(),
)

@Serializable
data class ExportPlayerDto(
    val id: Long,
    val username: String,
    val displayName: String,
    val roleCode: String,
    val levelNo: Int,
    val xp: Int,
    val coins: Int,
    val totalAnswers: Int,
    val correctAnswers: Int,
    val accuracyPct: Double,
    val finishedSessions: Int,
    val achievementsUnlocked: Int,
    val kwhSaved: Double,
    val createdAt: String? = null,
    val lastSeenAt: String? = null,
)
