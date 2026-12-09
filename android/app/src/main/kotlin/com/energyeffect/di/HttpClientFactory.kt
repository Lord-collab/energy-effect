package com.energyeffect.di

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

/** Собирается отдельной функцией, чтобы URL-склейку можно было проверить с MockEngine. */
fun buildApiHttpClient(
    engine: HttpClientEngine,
    baseUrl: String,
    tokenProvider: () -> String?,
    installLogging: Boolean,
): HttpClient = HttpClient(engine) {
    expectSuccess = false

    install(ContentNegotiation) {
        json(Json {
            ignoreUnknownKeys = true
            explicitNulls = false
            encodeDefaults = true
        })
    }

    install(HttpTimeout) {
        requestTimeoutMillis = 15_000
        connectTimeoutMillis = 10_000
        socketTimeoutMillis = 20_000
    }

    if (installLogging) {
        install(Logging) { level = LogLevel.INFO }
    }

    // Базовый адрес сервера. Все запросы в EnergyApi указаны относительными
    // путями («/api/...»), поэтому без этой строки Ktor не сможет собрать
    // полный URL.
    defaultRequest {
        url(baseUrl)
        tokenProvider()?.let { token ->
            header(HttpHeaders.Authorization, "Bearer $token")
        }
    }
}
