package com.energyeffect.server.routes

import com.energyeffect.server.db.ContentRepository
import com.energyeffect.server.db.PlayerRepository
import com.energyeffect.server.db.SessionRepository
import com.energyeffect.server.db.StatsRepository
import com.energyeffect.server.requireOwnSession
import com.energyeffect.server.requirePlayerId
import com.energyeffect.shared.dto.AnswerRequest
import com.energyeffect.shared.dto.AnswerResponse
import com.energyeffect.shared.dto.AnswerResultDto
import com.energyeffect.shared.dto.ErrorResponse
import com.energyeffect.shared.dto.FinishSessionResponse
import com.energyeffect.shared.dto.QuestionsResponse
import com.energyeffect.shared.dto.StartSessionRequest
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route

/** Проверка ответа — на сервере по `answer_option`; SM-2 пересчитывает `sp_apply_answer`. */
fun Route.quizRoutes() = authenticate("auth-jwt") {

    route("/sessions") {

        post {
            val request = call.receive<StartSessionRequest>()
            val playerId = call.requirePlayerId()
            val count = request.questionCount.coerceIn(1, 50)
            val reviewOnly = request.mode.uppercase() == "REVIEW"

            val questionIds = if (request.questionIds.isNotEmpty()) {
                ContentRepository.publishedIds(request.questionIds)
            } else {
                ContentRepository.pickQuestionIds(
                    playerId = playerId,
                    categoryId = request.topicCategoryId,
                    difficultyId = request.difficultyLevelId,
                    count = count,
                    reviewOnly = reviewOnly,
                )
            }

            if (questionIds.isEmpty()) {
                call.respond(
                    HttpStatusCode.Conflict,
                    ErrorResponse("Не нашлось подходящих вопросов для выбранных условий"),
                )
                return@post
            }

            val sessionId = SessionRepository.start(
                playerId = playerId,
                mode = when {
                    reviewOnly -> "REVIEW"
                    request.questionIds.isNotEmpty() -> "DAILY"
                    else -> "QUIZ"
                },
                categoryId = request.topicCategoryId,
                difficultyId = request.difficultyLevelId,
                roomId = null,
                questionCount = questionIds.size,
            )
            SessionRepository.attachQuestions(sessionId, questionIds)

            val session = SessionRepository.session(sessionId)
                ?: return@post call.respond(
                    HttpStatusCode.InternalServerError,
                    ErrorResponse("Не удалось создать сессию"),
                )
            val questions = questionIds.mapNotNull { ContentRepository.question(it) }
            call.respond(HttpStatusCode.Created, QuestionsResponse(session, questions))
        }

        /** Объявлен раньше `/{id}`, иначе «active» уходил бы в параметр id. */
        get("/active") {
            val playerId = call.requirePlayerId()
            val sessionId = SessionRepository.lastActiveSessionId(playerId)
                ?: return@get call.respond(HttpStatusCode.NotFound, ErrorResponse("Активных сессий нет"))
            val session = SessionRepository.session(sessionId)
                ?: return@get call.respond(HttpStatusCode.NotFound, ErrorResponse("Сессия не найдена"))
            val questions = SessionRepository.questionIds(sessionId)
                .mapNotNull { ContentRepository.question(it) }
            call.respond(QuestionsResponse(session, questions))
        }

        get("/{id}") {
            val sessionId = call.parameters["id"]?.toLongOrNull()
                ?: return@get call.respond(HttpStatusCode.BadRequest, ErrorResponse("Некорректный id сессии"))
            val session = call.requireOwnSession(sessionId) ?: return@get
            val questions = SessionRepository.questionIds(sessionId)
                .mapNotNull { ContentRepository.question(it) }
            call.respond(QuestionsResponse(session, questions))
        }

        post("/{id}/answers") {
            val sessionId = call.parameters["id"]?.toLongOrNull()
                ?: return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("Некорректный id сессии"))
            val session = call.requireOwnSession(sessionId) ?: return@post
            if (session.status != "ACTIVE") {
                return@post call.respond(HttpStatusCode.Conflict, ErrorResponse("Сессия уже завершена"))
            }

            val request = call.receive<AnswerRequest>()
            val check = ContentRepository.checkAnswer(
                questionId = request.questionId,
                selectedOptionIds = request.selectedOptionIds,
                numericGiven = request.numericGiven,
            )

            val optionIdsJson = request.selectedOptionIds
                .takeIf { it.isNotEmpty() }
                ?.joinToString(prefix = "[", postfix = "]", separator = "")

            SessionRepository.applyAnswer(
                sessionId = sessionId,
                questionId = request.questionId,
                isCorrect = check.isCorrect,
                responseMs = request.responseMs,
                optionIdsJson = optionIdsJson,
                numericGiven = request.numericGiven,
            )

            val updated = SessionRepository.session(sessionId)
                ?: return@post call.respond(HttpStatusCode.NotFound, ErrorResponse("Сессия не найдена"))
            val points = SessionRepository.lastAnswerPoints(sessionId, request.questionId)
            val question = ContentRepository.question(request.questionId)

            val result = AnswerResultDto(
                isCorrect = check.isCorrect,
                correctOptionIds = check.correctOptionIds,
                numericAnswer = check.numericAnswerCorrect,
                explanation = question?.explanation,
                pointsAwarded = points,
                xpEarned = 0,
                coinsEarned = 0,
            )
            call.respond(AnswerResponse(updated, result))
        }

        post("/{id}/finish") {
            val sessionId = call.parameters["id"]?.toLongOrNull()
                ?: return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("Некорректный id сессии"))
            val session = call.requireOwnSession(sessionId) ?: return@post
            val playerId = call.requirePlayerId()

            // Снимок до завершения: в итог показываем только реально новые достижения.
            val before = StatsRepository.achievements(playerId).filter { it.unlocked }.map { it.id }.toSet()

            if (session.status == "ACTIVE") {
                if (session.mode == "SIMULATION") {
                    SessionRepository.markFinished(sessionId)
                    SessionRepository.unlockAchievements(playerId)
                } else {
                    SessionRepository.finish(sessionId)
                }
            }

            val finished = SessionRepository.session(sessionId)
                ?: return@post call.respond(HttpStatusCode.NotFound, ErrorResponse("Сессия не найдена"))
            val player = PlayerRepository.findById(playerId)
                ?: return@post call.respond(HttpStatusCode.NotFound, ErrorResponse("Игрок не найден"))
            val unlocked = StatsRepository.achievements(playerId)
                .filter { it.unlocked && it.id !in before }

            call.respond(FinishSessionResponse(session = finished, player = player, unlockedAchievements = unlocked))
        }
    }
}
