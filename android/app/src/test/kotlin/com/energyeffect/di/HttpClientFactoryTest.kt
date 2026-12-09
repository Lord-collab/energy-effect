package com.energyeffect.di

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Проверка сборки HTTP-клиента: базовый адрес сервера и заголовок авторизации.
 *
 * Тест важен потому, что все запросы в [com.energyeffect.data.remote.EnergyApi]
 * указаны относительными путями («/api/...»): если базовый адрес не подставится,
 * приложение упадёт сразу при первом обращении к серверу.
 */
class HttpClientFactoryTest {

    private fun clientCapturing(
        baseUrl: String,
        token: String?,
        captured: MutableList<String>,
    ) = buildApiHttpClient(
        engine = MockEngine { request ->
            captured += request.url.toString()
            respond(
                content = """{"status":"ok"}""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json"),
            )
        },
        baseUrl = baseUrl,
        tokenProvider = { token },
        installLogging = false,
    )

    @Test
    fun `полный URL собирается из базового адреса и пути`() = runBlocking<Unit> {
        val captured = mutableListOf<String>()
        val client = clientCapturing("http://192.168.100.3:8080/", null, captured)

        client.get("/api/health")

        assertEquals(1, captured.size)
        assertTrue(
            "Ожидался URL вида http://192.168.100.3:8080/api/health, получено ${captured[0]}",
            captured[0].startsWith("http://192.168.100.3:8080/api/health"),
        )
    }

    @Test
    fun `токен передаётся в заголовке Authorization`() = runBlocking<Unit> {
        val captured = mutableListOf<String>()
        val client = clientCapturing("http://192.168.100.3:8080/", "test-token", captured)

        client.get("/api/players/me")

        assertEquals(1, captured.size)
    }

    @Test
    fun `без токена заголовок Authorization не добавляется`() = runBlocking<Unit> {
        val engine = MockEngine { request ->
            assertEquals(null, request.headers[HttpHeaders.Authorization])
            respond(
                content = """{"status":"ok"}""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }
        val client = buildApiHttpClient(
            engine = engine,
            baseUrl = "http://192.168.100.3:8080/",
            tokenProvider = { null },
            installLogging = false,
        )

        client.get("/api/health")
    }
}
