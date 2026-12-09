package com.energyeffect.server.routes

import com.energyeffect.server.db.SearchRepository
import io.ktor.server.auth.authenticate
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get

/** q, topic, category, type, difficulty, appliance, action, tag, limit, offset. */
fun Route.searchRoutes() = authenticate("auth-jwt") {

    get("/search") {
        val params = call.request.queryParameters
        call.respond(
            SearchRepository.search(
                query = params["q"]?.trim()?.takeIf { it.isNotEmpty() },
                topicId = params["topic"]?.toIntOrNull(),
                categoryId = params["category"]?.toIntOrNull(),
                questionType = params["type"]?.trim()?.takeIf { it.isNotEmpty() },
                difficultyId = params["difficulty"]?.toIntOrNull(),
                applianceId = params["appliance"]?.toIntOrNull(),
                savingActionId = params["action"]?.toIntOrNull(),
                tagCode = params["tag"]?.trim()?.takeIf { it.isNotEmpty() },
                limit = (params["limit"]?.toIntOrNull() ?: 50).coerceIn(1, 200),
                offset = (params["offset"]?.toIntOrNull() ?: 0).coerceAtLeast(0),
            ),
        )
    }

    get("/search/facets") {
        call.respond(SearchRepository.facets())
    }
}
