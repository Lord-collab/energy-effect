package com.energyeffect.server.routes

import com.energyeffect.server.requirePlayerId
import com.energyeffect.server.security.JwtService
import com.energyeffect.server.db.PlayerRepository
import com.energyeffect.shared.dto.AuthResponse
import com.energyeffect.shared.dto.ErrorResponse
import com.energyeffect.shared.dto.LoginRequest
import com.energyeffect.shared.dto.PlayerDto
import com.energyeffect.shared.dto.RegisterRequest
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.delete
import io.ktor.server.routing.route
import java.sql.SQLException
import java.util.concurrent.ConcurrentHashMap

/** Пароль — BCrypt, роль кладётся в claim `role` подписанного токена. */
fun Route.authRoutes(jwt: JwtService) {

    route("/auth") {

        post("/register") {
            val request = call.receive<RegisterRequest>()
            validate(request)

            val playerId = try {
                PlayerRepository.create(
                    username = request.username.trim(),
                    displayName = request.displayName.trim().ifBlank { request.username.trim() },
                    email = request.email?.trim()?.takeIf { it.isNotBlank() },
                    password = request.password,
                )
            } catch (e: SQLException) {
                throw IllegalArgumentException("Логин ${request.username} уже занят", e)
            }

            val player = PlayerRepository.findById(playerId)
                ?: throw IllegalStateException("Не удалось создать игрока")

            call.respond(HttpStatusCode.Created, authResponse(jwt, player))
        }

        post("/login") {
            val request = call.receive<LoginRequest>()
            val key = request.username.trim().lowercase()
            if (LoginThrottle.isBlocked(key)) {
                call.respond(
                    HttpStatusCode.TooManyRequests,
                    ErrorResponse("Слишком много попыток входа. Повторите через 5 минут"),
                )
                return@post
            }
            val player = PlayerRepository.authenticate(request.username.trim(), request.password)
            if (player == null) {
                LoginThrottle.recordFailure(key)
                call.respond(HttpStatusCode.Unauthorized, ErrorResponse("Неверный логин или пароль"))
                return@post
            }
            LoginThrottle.clear(key)
            call.respond(authResponse(jwt, player))
        }

        post("/guest") {
            val playerId = PlayerRepository.createGuest()
            val player = PlayerRepository.findById(playerId)
                ?: throw IllegalStateException("Не удалось создать гостя")
            call.respond(authResponse(jwt, player))
        }
    }

    authenticate("auth-jwt") {
        get("/players/me") {
            val id = call.requirePlayerId()
            val player = PlayerRepository.findById(id)
                ?: return@get call.respond(HttpStatusCode.NotFound, ErrorResponse("Игрок не найден"))
            call.respond(player)
        }

        delete("/me") {
            val playerId = call.requirePlayerId()
            if (PlayerRepository.deletePlayer(playerId)) {
                call.respond(HttpStatusCode.NoContent)
            } else {
                call.respond(HttpStatusCode.NotFound, ErrorResponse("Игрок не найден"))
            }
        }
    }
}

private fun authResponse(jwt: JwtService, player: PlayerDto): AuthResponse = AuthResponse(
    token = jwt.issue(player.id, player.username, player.role),
    expiresInSeconds = jwt.ttlSeconds,
    player = player,
)

private fun validate(request: RegisterRequest) {
    val username = request.username.trim()
    require(username.length in 3..32) { "Логин должен быть от 3 до 32 символов" }
    require(request.password.length >= 6) { "Пароль должен быть не короче 6 символов" }
    require(request.username.all { it.isLetterOrDigit() || it == '_' || it == '-' }) {
        "В логине допустимы только буквы, цифры, «_» и «-»"
    }
}

/** Пять неудачных входов за пять минут на логин.
 * shortcut: счётчик в памяти процесса, вынести в Redis при запуске в кластере. */
internal object LoginThrottle {
    private const val MAX_FAILURES = 5
    private const val WINDOW_MS = 5 * 60 * 1000L

    // ключ -> [начало окна, число неудач]
    private val attempts = ConcurrentHashMap<String, LongArray>()

    fun isBlocked(key: String, now: Long = System.currentTimeMillis()): Boolean {
        val entry = attempts[key] ?: return false
        if (now - entry[0] > WINDOW_MS) {
            attempts.remove(key)
            return false
        }
        return entry[1] >= MAX_FAILURES
    }

    fun recordFailure(key: String, now: Long = System.currentTimeMillis()) {
        attempts.compute(key) { _, entry ->
            if (entry == null || now - entry[0] > WINDOW_MS) {
                longArrayOf(now, 1)
            } else {
                longArrayOf(entry[0], entry[1] + 1)
            }
        }
        // Не копим записи по разным логинам: после 10 000 чистим просроченные.
        if (attempts.size > 10_000) {
            attempts.entries.removeIf { now - it.value[0] > WINDOW_MS }
        }
    }

    fun clear(key: String) {
        attempts.remove(key)
    }
}
