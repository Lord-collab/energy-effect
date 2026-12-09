package com.energyeffect.server.routes

import com.energyeffect.server.db.NotificationRepository
import com.energyeffect.server.requirePlayerId
import com.energyeffect.shared.dto.NotificationsResponse
import com.energyeffect.shared.dto.UnreadCountDto
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route

fun Route.notificationRoutes() = authenticate("auth-jwt") {

    route("/notifications") {

        get {
            val playerId = call.requirePlayerId()
            val params = call.request.queryParameters
            val limit = (params["limit"]?.toIntOrNull() ?: 50).coerceIn(1, 200)
            val unreadOnly = params["unread"]?.toBooleanStrictOrNull() ?: false

            // Напоминание о повторении появляется только один раз,
            // пока оно не прочитано.
            NotificationRepository.ensureReviewReminder(playerId)

            call.respond(
                NotificationsResponse(
                    notifications = NotificationRepository.list(playerId, limit, unreadOnly),
                    unreadCount = NotificationRepository.unreadCount(playerId),
                ),
            )
        }

        get("/unread-count") {
            val playerId = call.requirePlayerId()
            call.respond(UnreadCountDto(NotificationRepository.unreadCount(playerId)))
        }

        post("/{id}/read") {
            val playerId = call.requirePlayerId()
            val notificationId = call.parameters["id"]?.toLongOrNull()
                ?: return@post call.respond(
                    HttpStatusCode.BadRequest,
                    com.energyeffect.shared.dto.ErrorResponse("Некорректный id уведомления"),
                )

            val ok = NotificationRepository.markRead(playerId, notificationId)
            if (!ok) {
                call.respond(
                    HttpStatusCode.NotFound,
                    com.energyeffect.shared.dto.ErrorResponse("Уведомление не найдено или уже прочитано"),
                )
                return@post
            }
            call.respond(UnreadCountDto(NotificationRepository.unreadCount(playerId)))
        }

        post("/read-all") {
            val playerId = call.requirePlayerId()
            val count = NotificationRepository.markAllRead(playerId)
            call.respond(UnreadCountDto(NotificationRepository.unreadCount(playerId)))
        }
    }
}
