package com.energyeffect.server.routes

import com.energyeffect.server.db.ContentRepository
import com.energyeffect.server.db.ReferenceRepository
import com.energyeffect.server.requirePlayerId
import com.energyeffect.server.db.StatsRepository
import com.energyeffect.shared.dto.AchievementsResponse
import com.energyeffect.shared.dto.ErrorResponse
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get

fun Route.contentRoutes() = authenticate("auth-jwt") {

    get("/categories") {
        call.respond(ContentRepository.categories())
    }

    get("/categories/{id}/topics") {
        val categoryId = call.parameters["id"]?.toIntOrNull()
            ?: return@get call.respond(HttpStatusCode.BadRequest, ErrorResponse("Некорректный id категории"))
        call.respond(ContentRepository.topics(categoryId))
    }

    get("/questions/{id}") {
        val questionId = call.parameters["id"]?.toIntOrNull()
            ?: return@get call.respond(HttpStatusCode.BadRequest, ErrorResponse("Некорректный id вопроса"))
        val question = ContentRepository.question(questionId)
            ?: return@get call.respond(HttpStatusCode.NotFound, ErrorResponse("Вопрос не найден"))
        call.respond(question)
    }

    get("/achievements") {
        call.respond(StatsRepository.achievements(0))
    }

    get("/players/me/achievements") {
        val playerId = call.requirePlayerId()
        call.respond(AchievementsResponse(StatsRepository.achievements(playerId)))
    }

    get("/reference/energy-classes") {
        call.respond(ReferenceRepository.energyClasses())
    }

    get("/reference/appliances") {
        call.respond(ReferenceRepository.appliances())
    }

    get("/reference/actions") {
        call.respond(ReferenceRepository.savingActions())
    }

    get("/reference/difficulties") {
        call.respond(ReferenceRepository.difficulties())
    }
}
