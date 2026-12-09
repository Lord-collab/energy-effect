package com.energyeffect.server

import com.energyeffect.server.config.ServerConfig
import com.energyeffect.server.db.Database
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

/**
 * Чужой идентификатор сессии не даёт ни прочитать игру, ни ответить,
 * ни завершить её — ни в викторине, ни в симуляторе.
 *
 * Тест интеграционный: нужна заполненная MariaDB, поэтому без неё он
 * пропускается, а не падает.
 */
class RouteOwnershipTest {

    private val config = ServerConfig.fromEnvironment()

    @Before
    fun initDatabase() {
        Database.init(config)
    }

    @After
    fun closeDatabase() {
        Database.close()
    }

    @Test
    fun `чужая сессия викторины и симулятора возвращает 403`() = testApplication {
        assumeTrue("MariaDB недоступна", Database.isHealthy())
        application { module(config) }

        val created = mutableListOf<Long>()
        try {
            val owner = guest(created)
            val stranger = guest(created)

            // --- Викторина -------------------------------------------------
            val started = client.post("/api/sessions") {
                header(HttpHeaders.Authorization, "Bearer ${owner.token}")
                contentType(ContentType.Application.Json)
                setBody("""{"questionCount":1}""")
            }
            assertEquals(HttpStatusCode.Created, started.status)
            val sessionId = started.json()["session"]!!.jsonObject["id"]!!.jsonPrimitive.long

            val ownRead = client.get("/api/sessions/$sessionId") {
                header(HttpHeaders.Authorization, "Bearer ${owner.token}")
            }
            assertEquals(HttpStatusCode.OK, ownRead.status)

            assertEquals(
                HttpStatusCode.Forbidden,
                client.get("/api/sessions/$sessionId") {
                    header(HttpHeaders.Authorization, "Bearer ${stranger.token}")
                }.status,
            )
            assertEquals(
                HttpStatusCode.Forbidden,
                client.post("/api/sessions/$sessionId/answers") {
                    header(HttpHeaders.Authorization, "Bearer ${stranger.token}")
                    contentType(ContentType.Application.Json)
                    setBody("{}")
                }.status,
            )
            assertEquals(
                HttpStatusCode.Forbidden,
                client.post("/api/sessions/$sessionId/finish") {
                    header(HttpHeaders.Authorization, "Bearer ${stranger.token}")
                }.status,
            )

            // --- Симулятор -------------------------------------------------
            val rooms = client.get("/api/rooms") {
                header(HttpHeaders.Authorization, "Bearer ${owner.token}")
            }
            val roomId = Json.parseToJsonElement(rooms.bodyAsText())
                .jsonArray[0].jsonObject["id"]!!.jsonPrimitive.long

            val simulated = client.post("/api/rooms/$roomId/simulations") {
                header(HttpHeaders.Authorization, "Bearer ${owner.token}")
            }
            assertEquals(HttpStatusCode.Created, simulated.status)
            val simulationId = simulated.json()["session"]!!.jsonObject["id"]!!.jsonPrimitive.long

            assertEquals(
                HttpStatusCode.Forbidden,
                client.get("/api/simulations/$simulationId") {
                    header(HttpHeaders.Authorization, "Bearer ${stranger.token}")
                }.status,
            )
            assertEquals(
                HttpStatusCode.Forbidden,
                client.post("/api/simulations/$simulationId/steps") {
                    header(HttpHeaders.Authorization, "Bearer ${stranger.token}")
                    contentType(ContentType.Application.Json)
                    setBody("{}")
                }.status,
            )
            assertEquals(
                HttpStatusCode.Forbidden,
                client.delete("/api/simulations/$simulationId/steps/1") {
                    header(HttpHeaders.Authorization, "Bearer ${stranger.token}")
                }.status,
            )
            assertEquals(
                HttpStatusCode.Forbidden,
                client.post("/api/simulations/$simulationId/finish") {
                    header(HttpHeaders.Authorization, "Bearer ${stranger.token}")
                }.status,
            )
        } finally {
            // Гостевые аккаунты теста не должны попадать в рейтинг.
            if (created.isNotEmpty()) {
                Database.use { conn ->
                    conn.prepareStatement(
                        "DELETE FROM player WHERE id IN (${created.joinToString(",") { "?" }})",
                    ).use { st ->
                        created.forEachIndexed { i, id -> st.setLong(i + 1, id) }
                        st.executeUpdate()
                    }
                }
            }
        }
    }

    /** Заводит гостя и запоминает его id для уборки. */
    private suspend fun io.ktor.server.testing.ApplicationTestBuilder.guest(created: MutableList<Long>): Guest {
        val response = client.post("/api/auth/guest")
        assertEquals(HttpStatusCode.OK, response.status)
        val body = response.json()
        val id = body["player"]!!.jsonObject["id"]!!.jsonPrimitive.long
        created += id
        return Guest(id, body["token"]!!.jsonPrimitive.content)
    }

    @Test
    fun `преподаватель читает админ-данные, но не меняет их`() = testApplication {
        assumeTrue("MariaDB недоступна", Database.isHealthy())
        application { module(config) }

        val teacher = login("teacher", "demo-teacher")
        val admin = login("admin", "demo-admin")
        assumeTrue("нет демо-аккаунтов teacher/admin", teacher != null && admin != null)

        assertEquals(
            HttpStatusCode.OK,
            client.get("/api/admin/students") {
                header(HttpHeaders.Authorization, "Bearer $teacher")
            }.status,
        )

        // Изменение и импорт — только администратору.
        assertEquals(
            HttpStatusCode.Forbidden,
            client.post("/api/admin/questions") {
                header(HttpHeaders.Authorization, "Bearer $teacher")
                contentType(ContentType.Application.Json)
                setBody("{}")
            }.status,
        )
        assertEquals(
            HttpStatusCode.Forbidden,
            client.post("/api/admin/import/questions") {
                header(HttpHeaders.Authorization, "Bearer $teacher")
                contentType(ContentType.Application.Json)
                setBody("{}")
            }.status,
        )

        // Администратор проходит проверку прав: запрос доходит до разбора тела.
        assertEquals(
            HttpStatusCode.BadRequest,
            client.post("/api/admin/questions") {
                header(HttpHeaders.Authorization, "Bearer $admin")
                contentType(ContentType.Application.Json)
                setBody("{}")
            }.status,
        )
    }

    private suspend fun io.ktor.server.testing.ApplicationTestBuilder.login(
        username: String,
        password: String,
    ): String? {
        val response = client.post("/api/auth/login") {
            contentType(ContentType.Application.Json)
            setBody("""{"username":"$username","password":"$password"}""")
        }
        if (response.status != HttpStatusCode.OK) return null
        return response.json()["token"]!!.jsonPrimitive.content
    }

    private suspend fun io.ktor.client.statement.HttpResponse.json() =
        Json.parseToJsonElement(bodyAsText()).jsonObject

    private data class Guest(val id: Long, val token: String)
}
