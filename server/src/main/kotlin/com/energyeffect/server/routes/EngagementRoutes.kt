package com.energyeffect.server.routes

import com.energyeffect.server.db.EngagementRepository
import com.energyeffect.server.requirePlayerId
import com.energyeffect.shared.dto.ErrorResponse
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route

fun Route.engagementRoutes() = authenticate("auth-jwt") {

    get("/daily") {
        call.respond(EngagementRepository.daily(call.requirePlayerId()))
    }

    route("/shop/jokers") {

        post {
            val result = EngagementRepository.buyJoker(call.requirePlayerId())
            if (!result.purchased) {
                return@post call.respond(
                    HttpStatusCode.Conflict,
                    ErrorResponse("Не хватает монет или запас джокеров заполнен"),
                )
            }
            call.respond(result)
        }

        post("/use") {
            val result = EngagementRepository.useJoker(call.requirePlayerId())
            if (!result.purchased) {
                return@post call.respond(HttpStatusCode.Conflict, ErrorResponse("Джокеров нет"))
            }
            call.respond(result)
        }

        post("/fifty/{questionId}") {
            val questionId = call.parameters["questionId"]?.toIntOrNull()
                ?: return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("Неверный вопрос"))
            val result = EngagementRepository.fiftyFifty(call.requirePlayerId(), questionId)
            if (!result.used) {
                return@post call.respond(
                    HttpStatusCode.Conflict,
                    ErrorResponse("Для этого вопроса джокер не подходит или джокеров нет"),
                )
            }
            call.respond(result)
        }
    }
}
