package com.energyeffect.server.routes

import com.energyeffect.server.db.AdminRepository
import com.energyeffect.server.currentUsername
import com.energyeffect.server.requireAdmin
import com.energyeffect.shared.dto.AdminMutationDto
import com.energyeffect.shared.dto.AchievementUpsertRequest
import com.energyeffect.shared.dto.ApplianceUpsertRequest
import com.energyeffect.shared.dto.ErrorResponse
import com.energyeffect.shared.dto.ImportQuestionsRequest
import com.energyeffect.shared.dto.QuestionUpsertRequest
import com.energyeffect.shared.dto.SavingActionUpsertRequest
import com.energyeffect.shared.dto.TopicUpsertRequest
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.withCharset
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import kotlinx.serialization.json.Json

/** TEACHER читает и экспортирует, менять и импортировать может только ADMIN. */
fun Route.adminRoutes() = authenticate("auth-staff") {

    route("/admin") {

        get("/students") {
            call.respond(AdminRepository.students())
        }

        get("/report/teacher") {
            call.respond(AdminRepository.teacherReport())
        }

        get("/topics") {
            call.respond(AdminRepository.listTopics())
        }

        post("/topics") {
            call.requireAdmin()
            val request = call.receive<TopicUpsertRequest>()
            val id = AdminRepository.createTopic(request)
            call.respond(
                HttpStatusCode.Created,
                AdminMutationDto("topic", id, created = true, message = "Тема создана"),
            )
        }

        put("/topics/{id}") {
            call.requireAdmin()
            val id = call.idParam()
            val request = call.receive<TopicUpsertRequest>()
            if (AdminRepository.updateTopic(id, request)) {
                call.respond(AdminMutationDto("topic", id, created = false, message = "Тема обновлена"))
            } else {
                call.respond(HttpStatusCode.NotFound, ErrorResponse("Тема не найдена"))
            }
        }

        delete("/topics/{id}") {
            call.requireAdmin()
            val id = call.idParam()
            if (AdminRepository.deleteTopic(id)) {
                call.respond(AdminMutationDto("topic", id, created = false, message = "Тема удалена"))
            } else {
                call.respond(HttpStatusCode.NotFound, ErrorResponse("Тема не найдена"))
            }
        }

        get("/questions") {
            val params = call.request.queryParameters
            call.respond(
                AdminRepository.listQuestions(
                    limit = (params["limit"]?.toIntOrNull() ?: 100).coerceIn(1, 500),
                    offset = (params["offset"]?.toIntOrNull() ?: 0).coerceAtLeast(0),
                ),
            )
        }

        post("/questions") {
            call.requireAdmin()
            val request = call.receive<QuestionUpsertRequest>()
            val id = AdminRepository.createQuestion(request, call.currentUsername())
            call.respond(
                HttpStatusCode.Created,
                AdminMutationDto("question", id, created = true, message = "Вопрос создан"),
            )
        }

        put("/questions/{id}") {
            call.requireAdmin()
            val id = call.idParam()
            val request = call.receive<QuestionUpsertRequest>()
            if (AdminRepository.updateQuestion(id, request, call.currentUsername())) {
                call.respond(
                    AdminMutationDto("question", id, created = false, message = "Вопрос обновлён"),
                )
            } else {
                call.respond(HttpStatusCode.NotFound, ErrorResponse("Вопрос не найден"))
            }
        }

        delete("/questions/{id}") {
            call.requireAdmin()
            val id = call.idParam()
            if (AdminRepository.deleteQuestion(id, call.currentUsername())) {
                call.respond(
                    AdminMutationDto("question", id, created = false, message = "Вопрос удалён"),
                )
            } else {
                call.respond(HttpStatusCode.NotFound, ErrorResponse("Вопрос не найден"))
            }
        }

        get("/appliances") {
            call.respond(AdminRepository.listAppliances())
        }

        post("/appliances") {
            call.requireAdmin()
            val request = call.receive<ApplianceUpsertRequest>()
            val id = AdminRepository.createAppliance(request)
            call.respond(
                HttpStatusCode.Created,
                AdminMutationDto("appliance", id, created = true, message = "Прибор добавлен"),
            )
        }

        put("/appliances/{id}") {
            call.requireAdmin()
            val id = call.idParam()
            val request = call.receive<ApplianceUpsertRequest>()
            if (AdminRepository.updateAppliance(id, request)) {
                call.respond(
                    AdminMutationDto("appliance", id, created = false, message = "Прибор обновлён"),
                )
            } else {
                call.respond(HttpStatusCode.NotFound, ErrorResponse("Прибор не найден"))
            }
        }

        delete("/appliances/{id}") {
            call.requireAdmin()
            val id = call.idParam()
            if (AdminRepository.deleteAppliance(id)) {
                call.respond(
                    AdminMutationDto("appliance", id, created = false, message = "Прибор удалён"),
                )
            } else {
                call.respond(HttpStatusCode.NotFound, ErrorResponse("Прибор не найден"))
            }
        }

        get("/actions") {
            call.respond(AdminRepository.listActions())
        }

        post("/actions") {
            call.requireAdmin()
            val request = call.receive<SavingActionUpsertRequest>()
            val id = AdminRepository.createAction(request)
            call.respond(
                HttpStatusCode.Created,
                AdminMutationDto("action", id, created = true, message = "Мера добавлена"),
            )
        }

        put("/actions/{id}") {
            call.requireAdmin()
            val id = call.idParam()
            val request = call.receive<SavingActionUpsertRequest>()
            if (AdminRepository.updateAction(id, request)) {
                call.respond(
                    AdminMutationDto("action", id, created = false, message = "Мера обновлена"),
                )
            } else {
                call.respond(HttpStatusCode.NotFound, ErrorResponse("Мера не найдена"))
            }
        }

        delete("/actions/{id}") {
            call.requireAdmin()
            val id = call.idParam()
            if (AdminRepository.deleteAction(id)) {
                call.respond(
                    AdminMutationDto("action", id, created = false, message = "Мера удалена"),
                )
            } else {
                call.respond(HttpStatusCode.NotFound, ErrorResponse("Мера не найдена"))
            }
        }

        get("/achievements") {
            call.respond(AdminRepository.listAchievements())
        }

        post("/achievements") {
            call.requireAdmin()
            val request = call.receive<AchievementUpsertRequest>()
            val id = AdminRepository.createAchievement(request)
            call.respond(
                HttpStatusCode.Created,
                AdminMutationDto("achievement", id, created = true, message = "Достижение добавлено"),
            )
        }

        put("/achievements/{id}") {
            call.requireAdmin()
            val id = call.idParam()
            val request = call.receive<AchievementUpsertRequest>()
            if (AdminRepository.updateAchievement(id, request)) {
                call.respond(
                    AdminMutationDto("achievement", id, created = false, message = "Достижение обновлено"),
                )
            } else {
                call.respond(HttpStatusCode.NotFound, ErrorResponse("Достижение не найдено"))
            }
        }

        delete("/achievements/{id}") {
            call.requireAdmin()
            val id = call.idParam()
            if (AdminRepository.deleteAchievement(id)) {
                call.respond(
                    AdminMutationDto("achievement", id, created = false, message = "Достижение удалено"),
                )
            } else {
                call.respond(HttpStatusCode.NotFound, ErrorResponse("Достижение не найдено"))
            }
        }

        /** Ktor 3 разбирает «{a}.{b}» как один параметр, поэтому ресурс и формат режем вручную. */
        get("/export/{resource}") {
            val raw = call.parameters["resource"]?.lowercase().orEmpty()
            val dot = raw.lastIndexOf('.')
            val resource = if (dot > 0) raw.substring(0, dot) else raw
            val format = call.request.queryParameters["format"]?.lowercase()?.takeIf { it == "csv" }
                ?: if (dot > 0 && raw.substring(dot + 1) == "csv") "csv" else "json"
            call.respondExport(resource, format)
        }

        post("/import/questions") {
            call.requireAdmin()
            val request = call.receive<ImportQuestionsRequest>()
            val result = AdminRepository.importQuestions(request, call.currentUsername())
            call.respond(result)
        }

        post("/import/csv/appliances") {
            call.requireAdmin()
            val csvText = call.receive<String>()
            val result = AdminRepository.importAppliancesCsv(csvText, call.currentUsername())
            call.respond(result)
        }
    }
}

private fun ApplicationCall.idParam(): Int =
    parameters["id"]?.toIntOrNull() ?: throw IllegalArgumentException("Некорректный id в пути")

private suspend fun ApplicationCall.respondExport(resource: String, format: String) {
    val json = Json { prettyPrint = true; encodeDefaults = true }

    when (resource) {
        "questions" -> {
            val rows = AdminRepository.exportQuestions()
            if (format == "csv") {
                val header = "id,topic_code,topic_title,category_title,difficulty_level_no," +
                    "question_type,question_text,explanation,source_ref,is_published," +
                    "options_count,correct_option"
                val body = rows.joinToString("\n") { row ->
                    listOf(
                        row.id,
                        row.topicCode,
                        row.topicTitle,
                        row.categoryTitle,
                        row.difficultyLevelNo,
                        row.questionType,
                        row.questionText,
                        row.explanation,
                        row.sourceRef,
                        row.isPublished,
                        row.options.size,
                        row.options.firstOrNull { it.isCorrect }?.optionText,
                    ).joinToString(",") { csvCell(it) }
                }
                respondFile("questions.csv", format, header + "\n" + body)
            } else {
                respondFile("questions.json", format, json.encodeToString(rows))
            }
        }

        "players" -> {
            val rows = AdminRepository.exportPlayers()
            if (format == "csv") {
                val header = "id,username,display_name,role_code,level_no,xp,coins," +
                    "total_answers,correct_answers,accuracy_pct,finished_sessions," +
                    "achievements_unlocked,kwh_saved,created_at,last_seen_at"
                val body = rows.joinToString("\n") { row ->
                    listOf(
                        row.id,
                        row.username,
                        row.displayName,
                        row.roleCode,
                        row.levelNo,
                        row.xp,
                        row.coins,
                        row.totalAnswers,
                        row.correctAnswers,
                        row.accuracyPct,
                        row.finishedSessions,
                        row.achievementsUnlocked,
                        row.kwhSaved,
                        row.createdAt,
                        row.lastSeenAt,
                    ).joinToString(",") { csvCell(it) }
                }
                respondFile("players.csv", format, header + "\n" + body)
            } else {
                respondFile("players.json", format, json.encodeToString(rows))
            }
        }

        "stats" -> {
            val rows = AdminRepository.students()
            if (format == "csv") {
                val header = "player_id,username,display_name,role_code,level_no,xp,coins," +
                    "total_answers,correct_answers,accuracy_pct,finished_sessions," +
                    "questions_in_review,achievements_unlocked,kwh_saved,avg_response_ms," +
                    "active_days,last_activity,weakest_category,weakest_category_pct," +
                    "recommended_topic"
                val body = rows.joinToString("\n") { row ->
                    listOf(
                        row.playerId,
                        row.username,
                        row.displayName,
                        row.roleCode,
                        row.levelNo,
                        row.xp,
                        row.coins,
                        row.totalAnswers,
                        row.correctAnswers,
                        row.accuracyPct,
                        row.finishedSessions,
                        row.questionsInReview,
                        row.achievementsUnlocked,
                        row.kwhSaved,
                        row.avgResponseMs,
                        row.activeDays,
                        row.lastActivity,
                        row.weakestCategory,
                        row.weakestCategoryPct,
                        row.recommendedTopic,
                    ).joinToString(",") { csvCell(it) }
                }
                respondFile("stats.csv", format, header + "\n" + body)
            } else {
                respondFile("stats.json", format, json.encodeToString(rows))
            }
        }

        else -> respond(
            HttpStatusCode.NotFound,
            ErrorResponse("Неизвестный ресурс выгрузки: $resource"),
        )
    }
}

private suspend fun ApplicationCall.respondFile(fileName: String, format: String, body: String) {
    val contentType = if (format == "csv") {
        ContentType.Text.Plain.withCharset(Charsets.UTF_8)
    } else {
        ContentType.Application.Json
    }
    response.header(
        HttpHeaders.ContentDisposition,
        "attachment; filename=\"$fileName\"",
    )
    respondText(body, contentType)
}

private fun csvCell(value: Any?): String {
    val text = value?.toString() ?: ""
    return if (text.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
        "\"" + text.replace("\"", "\"\"") + "\""
    } else {
        text
    }
}
