package com.energyeffect.server.routes

import com.energyeffect.server.config.ServerConfig
import com.energyeffect.server.db.RoomRepository
import com.energyeffect.server.requireOwnSession
import com.energyeffect.server.requirePlayerId
import com.energyeffect.server.db.SessionRepository
import com.energyeffect.shared.dto.ErrorResponse
import com.energyeffect.shared.dto.SimulationResultDto
import com.energyeffect.shared.dto.SimulationStateDto
import com.energyeffect.shared.dto.SimulationStepRequest
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route

/** Расход считают функции СУБД; прогресс хранится в `simulation_step`. */
fun Route.roomRoutes(config: ServerConfig) = authenticate("auth-jwt") {

    get("/rooms") {
        call.respond(RoomRepository.rooms())
    }

    get("/rooms/{id}/energy") {
        val roomId = call.parameters["id"]?.toIntOrNull()
            ?: return@get call.respond(HttpStatusCode.BadRequest, ErrorResponse("Некорректный id комнаты"))
        val energy = RoomRepository.energy(roomId, config.tariffBynPerKwh)
            ?: return@get call.respond(HttpStatusCode.NotFound, ErrorResponse("Комната не найдена"))
        call.respond(energy)
    }

    get("/rooms/{id}/appliances") {
        val roomId = call.parameters["id"]?.toIntOrNull()
            ?: return@get call.respond(HttpStatusCode.BadRequest, ErrorResponse("Некорректный id комнаты"))
        call.respond(RoomRepository.appliances(roomId))
    }

    get("/rooms/{id}/saving-actions") {
        val roomId = call.parameters["id"]?.toIntOrNull()
            ?: return@get call.respond(HttpStatusCode.BadRequest, ErrorResponse("Некорректный id комнаты"))
        call.respond(RoomRepository.savingActions(roomId, config.tariffBynPerKwh))
    }

    route("/rooms/{id}/simulations") {
        post {
            val roomId = call.parameters["id"]?.toIntOrNull()
                ?: return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("Некорректный id комнаты"))
            RoomRepository.room(roomId)
                ?: return@post call.respond(HttpStatusCode.NotFound, ErrorResponse("Комната не найдена"))

            val playerId = call.requirePlayerId()
            val sessionId = SessionRepository.start(
                playerId = playerId,
                mode = "SIMULATION",
                categoryId = null,
                difficultyId = null,
                roomId = roomId,
                questionCount = 0,
            )
            val state = simulationState(sessionId, config.tariffBynPerKwh)
                ?: return@post call.respond(
                    HttpStatusCode.InternalServerError,
                    ErrorResponse("Не удалось создать сессию"),
                )
            call.respond(HttpStatusCode.Created, state)
        }
    }

    route("/simulations/{id}") {

        get {
            val sessionId = call.parameters["id"]?.toLongOrNull()
                ?: return@get call.respond(HttpStatusCode.BadRequest, ErrorResponse("Некорректный id сессии"))
            call.requireOwnSession(sessionId) ?: return@get
            val state = simulationState(sessionId, config.tariffBynPerKwh)
                ?: return@get call.respond(HttpStatusCode.NotFound, ErrorResponse("Сессия не найдена"))
            call.respond(state)
        }

        post("/steps") {
            val sessionId = call.parameters["id"]?.toLongOrNull()
                ?: return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("Некорректный id сессии"))
            val session = call.requireOwnSession(sessionId) ?: return@post
            if (session.mode != "SIMULATION") {
                return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("Это не сессия симулятора"))
            }
            if (session.status != "ACTIVE") {
                return@post call.respond(HttpStatusCode.Conflict, ErrorResponse("Прохождение уже завершено"))
            }
            val roomId = session.roomId
                ?: return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("У сессии нет комнаты"))

            val request = call.receive<SimulationStepRequest>()
            val measure = RoomRepository.measureInfo(request.applianceId, request.savingActionId)
            if (measure == null || measure.gainKwhPerYear <= 0.0) {
                return@post call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse("Эта мера неприменима к выбранному прибору"),
                )
            }

            // Одна и та же мера к одному прибору повторно не применяется.
            if (RoomRepository.isApplied(sessionId, request.applianceId, request.savingActionId)) {
                return@post call.respond(
                    HttpStatusCode.Conflict,
                    ErrorResponse("Эта мера уже применена к прибору"),
                )
            }

            // Бюджет комнаты: нельзя потратить больше, чем разрешено.
            val budget = RoomRepository.room(roomId)?.budgetRub ?: 0.0
            val spent = RoomRepository.spentRub(sessionId)
            if (spent + measure.costRub > budget) {
                val left = budget - spent
                return@post call.respond(
                    HttpStatusCode.Conflict,
                    ErrorResponse(
                        "Превышен бюджет комнаты: осталось ${"%.2f".format(left)} Br, " +
                            "а мера стоит ${"%.2f".format(measure.costRub)} Br",
                    ),
                )
            }

            // Лимит комфорта: нельзя пожертвовать слишком многим удобством.
            val comfortLimit = RoomRepository.comfortLimit()
            val comfort = RoomRepository.comfortPoints(sessionId)
            if (comfort + measure.comfortCost > comfortLimit) {
                return@post call.respond(
                    HttpStatusCode.Conflict,
                    ErrorResponse(
                        "Превышен лимит комфорта: можно применить ещё " +
                            "${comfortLimit - comfort} таких мер",
                    ),
                )
            }

            val stepNo = RoomRepository.maxStep(sessionId) + 1
            RoomRepository.recordStep(
                sessionId = sessionId,
                stepNo = stepNo,
                applianceId = request.applianceId,
                savingActionId = request.savingActionId,
                kwhBefore = 0.0,
                kwhAfter = 0.0,
                savingKwh = 0.0,
                savingRub = 0.0,
            )
            // Формулу потребления считает база: sp_recalc_simulation_steps.
            RoomRepository.recalcSteps(sessionId, config.tariffBynPerKwh)

            val state = simulationState(sessionId, config.tariffBynPerKwh)
                ?: return@post call.respond(HttpStatusCode.NotFound, ErrorResponse("Сессия не найдена"))
            call.respond(state)
        }

        delete("/steps/{stepNo}") {
            val sessionId = call.parameters["id"]?.toLongOrNull()
                ?: return@delete call.respond(HttpStatusCode.BadRequest, ErrorResponse("Некорректный id сессии"))
            val stepNo = call.parameters["stepNo"]?.toIntOrNull()
                ?: return@delete call.respond(HttpStatusCode.BadRequest, ErrorResponse("Некорректный номер шага"))
            val session = call.requireOwnSession(sessionId) ?: return@delete
            if (session.status != "ACTIVE") {
                return@delete call.respond(HttpStatusCode.Conflict, ErrorResponse("Прохождение уже завершено"))
            }
            val state = simulationState(sessionId, config.tariffBynPerKwh)
                ?: return@delete call.respond(HttpStatusCode.NotFound, ErrorResponse("Сессия не найдена"))
            if (state.steps.none { it.stepNo == stepNo }) {
                return@delete call.respond(HttpStatusCode.NotFound, ErrorResponse("Шаг не найден"))
            }

            RoomRepository.deleteStep(sessionId, stepNo, config.tariffBynPerKwh)

            val updated = simulationState(sessionId, config.tariffBynPerKwh)
                ?: return@delete call.respond(HttpStatusCode.NotFound, ErrorResponse("Сессия не найдена"))
            call.respond(updated)
        }

        post("/finish") {
            val sessionId = call.parameters["id"]?.toLongOrNull()
                ?: return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("Некорректный id сессии"))
            val session = call.requireOwnSession(sessionId) ?: return@post
            if (session.mode != "SIMULATION") {
                return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("Это не сессия симулятора"))
            }
            val roomId = session.roomId
                ?: return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("У сессии нет комнаты"))
            val room = RoomRepository.room(roomId)
                ?: return@post call.respond(HttpStatusCode.NotFound, ErrorResponse("Комната не найдена"))

            // Оценку, XP и монеты считает процедура sp_finish_simulation.
            val outcome = RoomRepository.finishSimulation(sessionId)
            SessionRepository.unlockAchievements(call.requirePlayerId())

            val state = simulationState(sessionId, config.tariffBynPerKwh)
                ?: return@post call.respond(HttpStatusCode.NotFound, ErrorResponse("Сессия не найдена"))

            call.respond(
                SimulationResultDto(
                    sessionId = sessionId,
                    roomId = roomId,
                    roomTitle = room.title,
                    baselineKwhPerDay = state.baselineKwhPerDay,
                    currentKwhPerDay = state.currentKwhPerDay,
                    savingPct = outcome.savedPct,
                    savingKwhPerYear = state.savingKwhPerYear,
                    savingRubPerYear = state.savingRubPerYear,
                    budgetRub = state.budgetRub,
                    spentRub = state.spentRub,
                    comfortPoints = state.comfortPoints,
                    comfortLimit = state.comfortLimit,
                    targetSavingPct = outcome.targetSavingPct,
                    targetReached = outcome.savedPct >= outcome.targetSavingPct,
                    grade = outcome.grade,
                    xpEarned = outcome.xpEarned,
                    coinsEarned = outcome.coinsEarned,
                    steps = state.steps,
                ),
            )
        }
    }
}

private fun simulationState(sessionId: Long, tariff: Double): SimulationStateDto? {
    val session = SessionRepository.session(sessionId) ?: return null
    val roomId = session.roomId ?: return null

    val baseline = RoomRepository.baseline(roomId)
    val steps = RoomRepository.steps(sessionId)
    val current = steps.lastOrNull()?.kwhAfter ?: baseline
    val savingPct = if (baseline > 0) (baseline - current) / baseline * 100.0 else 0.0
    val room = RoomRepository.room(roomId)
    val target = room?.targetSavingPct ?: 0.0

    return SimulationStateDto(
        session = session,
        steps = steps,
        baselineKwhPerDay = baseline,
        currentKwhPerDay = current,
        savingPct = savingPct,
        savingRubPerYear = (baseline - current) * 365 * tariff,
        targetSavingPct = target,
        reached = savingPct >= target,
        budgetRub = room?.budgetRub ?: 0.0,
        spentRub = RoomRepository.spentRub(sessionId),
        comfortPoints = RoomRepository.comfortPoints(sessionId),
        comfortLimit = RoomRepository.comfortLimit(),
        savingKwhPerYear = (baseline - current) * 365,
    )
}
