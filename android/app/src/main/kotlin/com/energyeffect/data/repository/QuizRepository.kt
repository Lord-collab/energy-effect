package com.energyeffect.data.repository

import com.energyeffect.data.local.PendingAnswerEntity
import com.energyeffect.data.local.QuestionEntity
import com.energyeffect.data.local.QuizDao
import com.energyeffect.data.remote.ApiException
import com.energyeffect.data.remote.EnergyApi
import com.energyeffect.shared.dto.AnswerOptionDto
import com.energyeffect.shared.dto.AnswerRequest
import com.energyeffect.shared.dto.DifficultyRefDto
import com.energyeffect.shared.dto.DueCountDto
import com.energyeffect.shared.dto.DueReviewDto
import com.energyeffect.shared.dto.FinishSessionResponse
import com.energyeffect.shared.dto.QuestionDto
import com.energyeffect.shared.dto.QuestionsResponse
import com.energyeffect.shared.dto.StartSessionRequest
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/** Ответ без сети уходит в очередь `pending_answer`; вердикт станет известен после синхронизации. */
@Singleton
class QuizRepository @Inject constructor(
    private val api: EnergyApi,
    private val dao: QuizDao,
) {

    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    val pendingCount: Flow<Int> = dao.observePendingCount()

    @Volatile
    private var currentSession: QuestionsResponse? = null

    suspend fun activeSession(): QuestionsResponse {
        currentSession?.let { return it }
        val response = api.activeSession()
        currentSession = response
        return response
    }

    suspend fun startSession(
        categoryId: Int?,
        difficultyId: Int?,
        questionCount: Int,
        mode: String = "QUIZ",
        questionIds: List<Int> = emptyList(),
    ): QuestionsResponse {
        val response = api.startSession(
            StartSessionRequest(
                topicCategoryId = categoryId,
                difficultyLevelId = difficultyId,
                questionCount = questionCount,
                mode = mode,
                questionIds = questionIds,
            ),
        )
        dao.insertQuestions(response.questions.map { it.toEntity() })
        currentSession = response
        return response
    }

    suspend fun cachedQuestions(ids: List<Int>): List<QuestionEntity> = dao.questionsByIds(ids)

    suspend fun answer(
        sessionId: Long,
        questionId: Int,
        selectedOptionIds: List<Long>,
        numericGiven: Double?,
        responseMs: Int,
        jokerUsed: String = "NONE",
    ): AnswerResult {
        val request = AnswerRequest(
            questionId = questionId,
            selectedOptionIds = selectedOptionIds,
            numericGiven = numericGiven,
            responseMs = responseMs,
            jokerUsed = jokerUsed,
        )
        return try {
            AnswerResult.Verified(api.sendAnswer(sessionId, request).result)
        } catch (e: ApiException) {
            throw e
        } catch (e: Exception) {
            // Сети нет — сохраняем ответ в очередь и продолжаем игру.
            dao.enqueueAnswer(
                PendingAnswerEntity(
                    sessionId = sessionId,
                    questionId = questionId,
                    selectedOptionIds = selectedOptionIds.joinToString(","),
                    numericGiven = numericGiven,
                    responseMs = responseMs,
                    jokerUsed = jokerUsed,
                    createdAt = System.currentTimeMillis(),
                ),
            )
            AnswerResult.Queued
        }
    }

    suspend fun finish(sessionId: Long): FinishSessionResponse = api.finishSession(sessionId)

    suspend fun dueForReview(limit: Int = 20): List<DueReviewDto> = api.dueForReview(limit)

    suspend fun dueCount(): DueCountDto = api.dueCount()

    suspend fun difficulties(): List<DifficultyRefDto> = api.difficulties()

    suspend fun flushPending(): Int {
        val pending = dao.pendingAnswers()
        if (pending.isEmpty()) return 0
        var sent = 0
        val done = mutableListOf<Long>()
        for (item in pending) {
            val optionIds = item.selectedOptionIds
                .split(",")
                .mapNotNull { it.trim().toLongOrNull() }
            try {
                api.sendAnswer(
                    item.sessionId,
                    AnswerRequest(
                        questionId = item.questionId,
                        selectedOptionIds = optionIds,
                        numericGiven = item.numericGiven,
                        responseMs = item.responseMs,
                        jokerUsed = item.jokerUsed,
                    ),
                )
                done += item.id
                sent++
            } catch (e: Exception) {
                // Остальные ответы ждут следующей попытки.
                break
            }
        }
        if (done.isNotEmpty()) dao.removePending(done)
        return sent
    }

    private fun QuestionDto.toEntity() = QuestionEntity(
        id = id,
        questionType = questionType,
        text = text,
        explanation = explanation,
        categoryTitle = categoryTitle,
        topicTitle = topicTitle,
        difficultyLevel = difficultyLevel,
        basePoints = basePoints,
        timeLimitSec = timeLimitSec,
        optionsJson = json.encodeToString(options),
        cachedAt = System.currentTimeMillis(),
    )

    fun decodeOptions(entity: QuestionEntity): List<AnswerOptionDto> =
        json.decodeFromString(entity.optionsJson)
}

sealed interface AnswerResult {
    data class Verified(val result: com.energyeffect.shared.dto.AnswerResultDto) : AnswerResult

    data object Queued : AnswerResult
}
