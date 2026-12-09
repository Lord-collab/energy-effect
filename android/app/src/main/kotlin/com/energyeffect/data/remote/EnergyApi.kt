package com.energyeffect.data.remote

import com.energyeffect.shared.dto.AdminMutationDto
import com.energyeffect.shared.dto.AdminQuestionDto
import com.energyeffect.shared.dto.AnswerResponse
import com.energyeffect.shared.dto.AnswerRequest
import com.energyeffect.shared.dto.AchievementsResponse
import com.energyeffect.shared.dto.ApplianceInfoDto
import com.energyeffect.shared.dto.ApplianceRefDto
import com.energyeffect.shared.dto.AchievementDto
import com.energyeffect.shared.dto.AssistantRequest
import com.energyeffect.shared.dto.AssistantResponse
import com.energyeffect.shared.dto.AuthResponse
import com.energyeffect.shared.dto.CategoryMasteryDto
import com.energyeffect.shared.dto.DailyChallengeDto
import com.energyeffect.shared.dto.DueCountDto
import com.energyeffect.shared.dto.DueReviewDto
import com.energyeffect.shared.dto.EnergyClassDto
import com.energyeffect.shared.dto.ErrorResponse
import com.energyeffect.shared.dto.FiftyFiftyDto
import com.energyeffect.shared.dto.FinishSessionResponse
import com.energyeffect.shared.dto.ImportResultDto
import com.energyeffect.shared.dto.JokerShopResponse
import com.energyeffect.shared.dto.LeaderboardEntryDto
import com.energyeffect.shared.dto.LoginRequest
import com.energyeffect.shared.dto.NotificationDto
import com.energyeffect.shared.dto.NotificationsResponse
import com.energyeffect.shared.dto.PlayerDto
import com.energyeffect.shared.dto.PlayerStatsDto
import com.energyeffect.shared.dto.ProgressDayDto
import com.energyeffect.shared.dto.QuestionsResponse
import com.energyeffect.shared.dto.RegisterRequest
import com.energyeffect.shared.dto.RoomDto
import com.energyeffect.shared.dto.RoomEnergyDto
import com.energyeffect.shared.dto.SavingActionDto
import com.energyeffect.shared.dto.SavingActionInfoDto
import com.energyeffect.shared.dto.SearchFacetsDto
import com.energyeffect.shared.dto.SearchResponseDto
import com.energyeffect.shared.dto.SimulationResultDto
import com.energyeffect.shared.dto.SimulationStateDto
import com.energyeffect.shared.dto.SimulationStepRequest
import com.energyeffect.shared.dto.StartSessionRequest
import com.energyeffect.shared.dto.TeacherStudentDto
import com.energyeffect.shared.dto.TeacherReportDto
import com.energyeffect.shared.dto.TopicCategoryDto
import com.energyeffect.shared.dto.TopicDto
import com.energyeffect.shared.dto.UnreadCountDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.delete
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

class ApiException(val status: Int, override val message: String) : Exception(message)

/** HTTP-клиент: токен подставляет Ktor, проверка ответов — на сервере. */
@Singleton
class EnergyApi @Inject constructor(
    private val client: HttpClient,
) {

    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    suspend fun register(
        username: String,
        displayName: String,
        password: String,
        email: String?,
    ): AuthResponse = postJson(
        "/api/auth/register",
        RegisterRequest(username, displayName, password, email),
    )

    suspend fun login(username: String, password: String): AuthResponse =
        postJson("/api/auth/login", LoginRequest(username, password))

    suspend fun guest(): AuthResponse = postJson("/api/auth/guest", emptyMap<String, String>())

    suspend fun me(): PlayerDto = getJson("/api/players/me")

    suspend fun categories(): List<TopicCategoryDto> = getJson("/api/categories")

    suspend fun topics(categoryId: Int): List<TopicDto> =
        getJson("/api/categories/$categoryId/topics")

    suspend fun achievements(): List<AchievementDto> = getJson("/api/achievements")

    suspend fun myAchievements(): List<AchievementDto> =
        getJson<AchievementsResponse>("/api/players/me/achievements").achievements

    suspend fun energyClasses(): List<EnergyClassDto> = getJson("/api/reference/energy-classes")

    suspend fun appliances(): List<ApplianceInfoDto> = getJson("/api/reference/appliances")

    suspend fun savingActions(): List<SavingActionInfoDto> = getJson("/api/reference/actions")

    suspend fun difficulties(): List<com.energyeffect.shared.dto.DifficultyRefDto> =
        getJson("/api/reference/difficulties")

    suspend fun rooms(): List<RoomDto> = getJson("/api/rooms")

    suspend fun startSession(request: StartSessionRequest): QuestionsResponse =
        postJson("/api/sessions", request)

    suspend fun activeSession(): QuestionsResponse = getJson("/api/sessions/active")

    suspend fun sendAnswer(sessionId: Long, request: AnswerRequest): AnswerResponse =
        postJson("/api/sessions/$sessionId/answers", request)

    suspend fun finishSession(sessionId: Long): FinishSessionResponse =
        postJson("/api/sessions/$sessionId/finish", emptyMap<String, String>())

    suspend fun dueForReview(limit: Int = 20): List<DueReviewDto> =
        getJson("/api/review/due?limit=$limit")

    suspend fun dueCount(): DueCountDto = getJson("/api/review/due/count")

    suspend fun daily(): DailyChallengeDto = getJson("/api/daily")

    suspend fun buyJoker(): JokerShopResponse =
        postJson("/api/shop/jokers", emptyMap<String, String>())

    suspend fun useJoker(): JokerShopResponse =
        postJson("/api/shop/jokers/use", emptyMap<String, String>())

    suspend fun fiftyFifty(questionId: Int): FiftyFiftyDto =
        postJson("/api/shop/jokers/fifty/$questionId", emptyMap<String, String>())

    suspend fun roomEnergy(roomId: Int): RoomEnergyDto = getJson("/api/rooms/$roomId/energy")

    suspend fun roomAppliances(roomId: Int) = getJson<List<com.energyeffect.shared.dto.RoomApplianceDto>>(
        "/api/rooms/$roomId/appliances",
    )

    suspend fun roomActions(roomId: Int): List<SavingActionDto> =
        getJson("/api/rooms/$roomId/saving-actions")

    suspend fun startSimulation(roomId: Int): SimulationStateDto =
        postJson("/api/rooms/$roomId/simulations", emptyMap<String, String>())

    suspend fun applyStep(sessionId: Long, request: SimulationStepRequest): SimulationStateDto =
        postJson("/api/simulations/$sessionId/steps", request)

    suspend fun deleteStep(sessionId: Long, stepNo: Int): SimulationStateDto =
        deleteJson("/api/simulations/$sessionId/steps/$stepNo")

    suspend fun finishSimulation(sessionId: Long): SimulationResultDto =
        postJson("/api/simulations/$sessionId/finish", emptyMap<String, String>())

    suspend fun myStats(): PlayerStatsDto = getJson("/api/players/me/stats")

    suspend fun mastery(): List<CategoryMasteryDto> = getJson("/api/players/me/mastery")

    suspend fun progressDays(days: Int = 30): List<ProgressDayDto> =
        getJson("/api/stats/progress-days?days=$days")

    suspend fun leaderboard(limit: Int = 20): List<LeaderboardEntryDto> =
        getJson("/api/leaderboard?limit=$limit")

    suspend fun search(
        query: String?,
        topicId: Int? = null,
        categoryId: Int? = null,
        questionType: String? = null,
        difficultyId: Int? = null,
        applianceId: Int? = null,
        savingActionId: Int? = null,
        tagCode: String? = null,
        limit: Int = 50,
        offset: Int = 0,
    ): SearchResponseDto {
        val params = buildList {
            query?.takeIf { it.isNotBlank() }?.let { add("q=" + it.encode()) }
            topicId?.let { add("topic=$it") }
            categoryId?.let { add("category=$it") }
            questionType?.let { add("type=" + it) }
            difficultyId?.let { add("difficulty=$it") }
            applianceId?.let { add("appliance=$it") }
            savingActionId?.let { add("action=$it") }
            tagCode?.let { add("tag=" + it) }
            add("limit=$limit")
            add("offset=$offset")
        }.joinToString("&")
        return getJson("/api/search?$params")
    }

    suspend fun searchFacets(): SearchFacetsDto = getJson("/api/search/facets")

    suspend fun askAssistant(request: AssistantRequest): AssistantResponse =
        postJson("/api/assistant", request)

    suspend fun notifications(limit: Int = 50): List<NotificationDto> =
        getJson<NotificationsResponse>("/api/notifications?limit=$limit").notifications

    suspend fun unreadCount(): UnreadCountDto = getJson("/api/notifications/unread-count")

    suspend fun markNotificationRead(id: Long): UnreadCountDto =
        postJson("/api/notifications/$id/read", emptyMap<String, String>())

    suspend fun markAllNotificationsRead(): UnreadCountDto =
        postJson("/api/notifications/read-all", emptyMap<String, String>())

    suspend fun students(): List<TeacherStudentDto> = getJson("/api/admin/students")

    suspend fun adminTopics(): List<TopicDto> = getJson("/api/admin/topics")

    suspend fun deleteTopic(id: Int): AdminMutationDto = deleteJson("/api/admin/topics/$id")

    suspend fun adminQuestions(limit: Int = 50, offset: Int = 0): List<AdminQuestionDto> =
        getJson("/api/admin/questions?limit=$limit&offset=$offset")

    suspend fun deleteQuestion(id: Int): AdminMutationDto = deleteJson("/api/admin/questions/$id")

    suspend fun adminAppliances(): List<ApplianceRefDto> = getJson("/api/admin/appliances")

    suspend fun deleteAppliance(id: Int): AdminMutationDto = deleteJson("/api/admin/appliances/$id")

    suspend fun importQuestions(body: String): ImportResultDto {
        val response = client.post("/api/admin/import/questions") {
            contentType(ContentType.Application.Json)
            setBody(body)
        }
        return response.read()
    }

    suspend fun teacherReport(): TeacherReportDto = getJson("/api/admin/report/teacher")

    suspend fun importAppliancesCsv(csv: String): ImportResultDto {
        val response = client.post("/api/admin/import/csv/appliances") {
            contentType(ContentType.Text.Plain)
            setBody(csv)
        }
        return response.read()
    }

    private suspend inline fun <reified T> getJson(url: String): T {
        val response = client.get(url)
        return response.read()
    }

    private suspend inline fun <reified T, reified B> postJson(url: String, body: B): T {
        val response = client.post(url) {
            contentType(ContentType.Application.Json)
            setBody(body)
        }
        return response.read()
    }

    private suspend inline fun <reified T> deleteJson(url: String): T {
        val response = client.delete(url)
        return response.read()
    }

    private suspend inline fun <reified T> HttpResponse.read(): T {
        if (!status.isSuccess()) {
            throw ApiException(status.value, errorMessage())
        }
        return body()
    }

    private suspend fun HttpResponse.errorMessage(): String {
        val text = bodyAsText()
        return try {
            json.decodeFromString<ErrorResponse>(text).error
        } catch (_: Exception) {
            text.ifBlank { "Ошибка сервера (${status.value})" }
        }
    }

    private fun String.encode(): String =
        java.net.URLEncoder.encode(this, Charsets.UTF_8.name())
}
