package com.energyeffect.server.routes

import com.energyeffect.server.db.PlayerRepository
import com.energyeffect.server.db.StatsRepository
import com.energyeffect.server.requirePlayerId
import com.energyeffect.shared.dto.AnalyticsResponse
import com.energyeffect.shared.dto.AchievementsResponse
import com.energyeffect.shared.dto.DueCountDto
import com.energyeffect.shared.dto.ErrorResponse
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get

/** Агрегаты считаются в представлениях `v_*`; сервер их не пересчитывает. */
fun Route.statsRoutes() = authenticate("auth-jwt") {

    get("/players/me/stats") {
        val playerId = call.requirePlayerId()
        val stats = PlayerRepository.stats(playerId)
            ?: return@get call.respond(HttpStatusCode.NotFound, ErrorResponse("Игрок не найден"))
        call.respond(stats)
    }

    get("/players/me/mastery") {
        call.respond(StatsRepository.mastery(call.requirePlayerId()))
    }

    get("/players/me/achievements") {
        call.respond(AchievementsResponse(StatsRepository.achievements(call.requirePlayerId())))
    }

    get("/players/me/analytics") {
        val playerId = call.requirePlayerId()
        val stats = PlayerRepository.stats(playerId)
            ?: return@get call.respond(HttpStatusCode.NotFound, ErrorResponse("Игрок не найден"))
        call.respond(
            AnalyticsResponse(
                stats = stats,
                mastery = StatsRepository.mastery(playerId),
                dueForReview = StatsRepository.dueForReview(playerId, limit = 10),
            ),
        )
    }

    get("/review/due") {
        val playerId = call.requirePlayerId()
        val limit = call.request.queryParameters["limit"]?.toIntOrNull() ?: 20
        call.respond(StatsRepository.dueForReview(playerId, limit.coerceIn(1, 100)))
    }

    /** Считается по той же выборке, что и экран, поэтому бейдж совпадает с содержимым. */
    get("/review/due/count") {
        val playerId = call.requirePlayerId()
        call.respond(DueCountDto(StatsRepository.dueCount(playerId)))
    }

    get("/leaderboard") {
        val limit = call.request.queryParameters["limit"]?.toIntOrNull() ?: 50
        call.respond(StatsRepository.leaderboard(limit.coerceIn(1, 200)))
    }

    get("/players/me/progress-days") {
        val playerId = call.requirePlayerId()
        val days = (call.request.queryParameters["days"]?.toIntOrNull() ?: 30).coerceIn(1, 365)
        call.respond(StatsRepository.progressDays(playerId, days))
    }

    get("/stats/progress-days") {
        val playerId = call.requirePlayerId()
        val days = (call.request.queryParameters["days"]?.toIntOrNull() ?: 30).coerceIn(1, 365)
        call.respond(StatsRepository.progressDays(playerId, days))
    }
}
