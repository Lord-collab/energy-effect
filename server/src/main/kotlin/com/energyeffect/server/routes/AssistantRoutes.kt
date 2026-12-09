package com.energyeffect.server.routes

import com.energyeffect.server.assistant.AssistantService
import com.energyeffect.server.config.ServerConfig
import com.energyeffect.shared.dto.AssistantRequest
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.post

fun Route.assistantRoutes(config: ServerConfig) = authenticate("auth-jwt") {

    post("/assistant") {
        val request = call.receive<AssistantRequest>()
        call.respond(AssistantService.ask(config, request))
    }
}
