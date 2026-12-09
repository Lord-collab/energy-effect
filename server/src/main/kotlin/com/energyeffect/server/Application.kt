package com.energyeffect.server

import com.energyeffect.server.config.DatabaseLauncher
import com.energyeffect.server.config.ServerConfig
import com.energyeffect.server.db.Database
import com.energyeffect.server.db.SessionRepository
import com.energyeffect.server.routes.adminRoutes
import com.energyeffect.server.routes.assistantRoutes
import com.energyeffect.server.routes.authRoutes
import com.energyeffect.server.routes.contentRoutes
import com.energyeffect.server.routes.notificationRoutes
import com.energyeffect.server.routes.engagementRoutes
import com.energyeffect.server.routes.quizRoutes
import com.energyeffect.server.routes.roomRoutes
import com.energyeffect.server.routes.searchRoutes
import com.energyeffect.server.routes.statsRoutes
import com.energyeffect.server.security.JwtService
import com.energyeffect.shared.dto.ErrorResponse
import com.energyeffect.shared.dto.GameSessionDto
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.jwt.jwt
import io.ktor.server.auth.principal
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.cors.routing.CORS
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.path
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import org.slf4j.LoggerFactory
import org.slf4j.event.Level
import java.sql.SQLException

private val log = LoggerFactory.getLogger("com.energyeffect.server")

fun main() {
    val config = ServerConfig.fromEnvironment()

    // Портативная MariaDB не запускается сама: если база молчит, сервер
    // поднимает её сам и затем следит за её состоянием.
    DatabaseLauncher.ensureRunning()

    Database.init(config)

    if (Database.isHealthy()) {
        log.info("Соединение с MariaDB установлено: {}", config.db.jdbcUrl)
    } else {
        log.error("Нет соединения с MariaDB: {}", config.db.jdbcUrl)
        log.error("Поднимите сервер БД вручную или проверьте переменную MARIADB_HOME")
    }

    // Контроль базы: если она остановилась, поднимаем её снова.
    val supervisor = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    supervisor.launch {
        while (true) {
            delay(30_000)
            if (!Database.isHealthy() && !DatabaseLauncher.isRunning()) {
                log.warn("База данных остановилась — перезапускаю")
                DatabaseLauncher.ensureRunning()
            }
        }
    }

    embeddedServer(Netty, port = config.port, host = config.host) {
        module(config)
    }.start(wait = true)
}

fun Application.module(config: ServerConfig = ServerConfig.fromEnvironment()) {
    val jwt = JwtService(config.jwt)

    install(ContentNegotiation) {
        json(Json {
            prettyPrint = true
            ignoreUnknownKeys = true
            encodeDefaults = true
        })
    }

    install(CallLogging) {
        level = Level.INFO
        filter { it.request.path().startsWith("/") }
    }

    install(CORS) {
        // Мобильному клиенту CORS не нужен, поэтому браузерные адреса — по списку.
        config.corsHosts.forEach { allowHost(it, schemes = listOf("http", "https")) }
        allowHeader(io.ktor.http.HttpHeaders.ContentType)
        allowHeader(io.ktor.http.HttpHeaders.Authorization)
        allowMethod(io.ktor.http.HttpMethod.Get)
        allowMethod(io.ktor.http.HttpMethod.Post)
        allowMethod(io.ktor.http.HttpMethod.Put)
        allowMethod(io.ktor.http.HttpMethod.Delete)
        allowMethod(io.ktor.http.HttpMethod.Options)
    }

    install(StatusPages) {
        exception<IllegalArgumentException> { call, cause ->
            call.respond(HttpStatusCode.BadRequest, ErrorResponse(cause.message ?: "Некорректный запрос"))
        }
        // Тело не разобралось в ожидаемую структуру: это ошибка клиента, не сервера.
        exception<io.ktor.server.plugins.BadRequestException> { call, cause ->
            log.warn("Некорректный запрос на {}: {}", call.request.path(), cause.message)
            call.respond(HttpStatusCode.BadRequest, ErrorResponse("Некорректный запрос"))
        }
        exception<io.ktor.serialization.ContentConvertException> { call, cause ->
            log.warn("Некорректное тело запроса на {}: {}", call.request.path(), cause.message)
            call.respond(HttpStatusCode.BadRequest, ErrorResponse("Некорректное тело запроса"))
        }
        exception<io.ktor.server.plugins.ContentTransformationException> { call, cause ->
            log.warn("Некорректное тело запроса на {}: {}", call.request.path(), cause.message)
            call.respond(HttpStatusCode.BadRequest, ErrorResponse("Некорректное тело запроса"))
        }
        exception<kotlinx.serialization.SerializationException> { call, cause ->
            log.warn("Некорректное тело запроса на {}: {}", call.request.path(), cause.message)
            call.respond(HttpStatusCode.BadRequest, ErrorResponse("Некорректное тело запроса"))
        }
        // Нарушения ограничений целостности — это ошибка данных, а не сбой сервера.
        exception<SQLException> { call, cause ->
            val detail = cause.message
            val connectionProblem = detail?.contains("Communications link failure", true) == true ||
                detail?.contains("Connection is closed", true) == true ||
                detail?.contains("connectionTimeout", true) == true ||
                cause.javaClass.simpleName.contains("Transient")

            if (connectionProblem) {
                // База данных недоступна — это не ошибка запроса.
                log.error("Нет соединения с MariaDB: {}", detail)
                call.respond(
                    HttpStatusCode.ServiceUnavailable,
                    ErrorResponse("База данных временно недоступна. Повторите попытку позже."),
                )
                return@exception
            }

            val error = when {
                detail?.contains("Duplicate entry", ignoreCase = true) == true ->
                    "Нарушено ограничение UNIQUE: такая запись уже существует"
                detail?.contains("foreign key", ignoreCase = true) == true ->
                    "Нарушено ограничение FOREIGN KEY: ссылка на несуществующую запись"
                detail?.contains("chk_", ignoreCase = true) == true ||
                    detail?.contains("CHECK constraint", ignoreCase = true) == true ->
                    "Нарушено ограничение CHECK: значение недопустимо"
                cause.sqlState == "45000" -> detail ?: "Недопустимая операция"
                else -> "Ошибка целостности данных"
            }
            // Текст SQL-ошибки остаётся в журнале: клиенту он не нужен и
            // раскрывает устройство базы.
            log.warn("Ошибка SQL: {}", detail)
            call.respond(HttpStatusCode.BadRequest, ErrorResponse(error))
        }
        exception<AccessDeniedException> { call, cause ->
            call.respond(HttpStatusCode.Forbidden, ErrorResponse(cause.message ?: "Доступ запрещён"))
        }
        exception<Throwable> { call, cause ->
            log.error("Необработанная ошибка на {}", call.request.path(), cause)
            call.respond(
                HttpStatusCode.InternalServerError,
                ErrorResponse("Внутренняя ошибка сервера"),
            )
        }
    }

    install(Authentication) {
        jwt("auth-jwt") {
            realm = jwt.realm
            verifier(jwt.verifier)
            validate { credential ->
                credential.payload.subject?.toLongOrNull()?.let { JWTPrincipal(credential.payload) }
            }
            challenge { _, _ ->
                call.respond(HttpStatusCode.Unauthorized, ErrorResponse("Токен недействителен или истёк"))
            }
        }

        // Доступ к админ-разделу: только преподаватель и администратор.
        // Роль берётся из claim `role` подписанного токена.
        jwt("auth-staff") {
            realm = jwt.realm
            verifier(jwt.verifier)
            validate { credential ->
                val role = credential.payload.getClaim("role")?.asString()
                if (role == JwtService.ROLE_TEACHER || role == JwtService.ROLE_ADMIN) {
                    JWTPrincipal(credential.payload)
                } else {
                    null
                }
            }
            challenge { _, _ ->
                call.respond(
                    HttpStatusCode.Forbidden,
                    ErrorResponse("Недостаточно прав: раздел доступен только преподавателю и администратору"),
                )
            }
        }
    }

    routing {
        healthRoutes()
        // Весь прикладной API живёт под префиксом /api — так он описан
        // в плане и в пояснительной записке (карта API).
        route("/api") {
            authRoutes(jwt)
            contentRoutes()
            quizRoutes()
            roomRoutes(config)
            statsRoutes()
            searchRoutes()
            assistantRoutes(config)
            notificationRoutes()
            adminRoutes()
            engagementRoutes()
        }
    }
}

class AccessDeniedException(message: String) : RuntimeException(message)

private fun Route.healthRoutes() = get("/health") {
    call.respond(
        HealthResponse(
            status = "ok",
            database = if (Database.isHealthy()) "up" else "down",
        ),
    )
}

@kotlinx.serialization.Serializable
data class HealthResponse(val status: String, val database: String)

fun ApplicationCall.requirePlayerId(): Long =
    principal<JWTPrincipal>()?.payload?.subject?.toLongOrNull()
        ?: error("Маршрут должен быть защищён аутентификацией")

fun ApplicationCall.currentRole(): String =
    principal<JWTPrincipal>()?.payload?.getClaim("role")?.asString()
        ?: JwtService.ROLE_PLAYER

fun ApplicationCall.currentUsername(): String =
    principal<JWTPrincipal>()?.payload?.getClaim("username")?.asString()
        ?: "unknown"

fun ApplicationCall.requireAdmin() {
    if (currentRole() != JwtService.ROLE_ADMIN) {
        throw AccessDeniedException("Изменять контент может только администратор")
    }
}

suspend fun ApplicationCall.requireOwnSession(sessionId: Long): GameSessionDto? {
    val owner = SessionRepository.playerId(sessionId)
    if (owner == null) {
        respond(HttpStatusCode.NotFound, ErrorResponse("Сессия не найдена"))
        return null
    }
    if (owner != requirePlayerId()) {
        respond(HttpStatusCode.Forbidden, ErrorResponse("Это чужая сессия"))
        return null
    }
    return SessionRepository.session(sessionId)
}
