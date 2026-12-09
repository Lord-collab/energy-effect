package com.energyeffect.data.remote

import com.energyeffect.di.buildApiHttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.http.HttpHeaders
import io.ktor.http.ContentType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Контрактный тест клиента: реальные ответы сервера должны разбираться
 * клиентом без ошибок.
 *
 * Фикстуры сняты с работающего сервера скриптом `docs/api_contract.ps1`.
 * Тест ловит рассинхронизацию форм JSON между клиентом и сервером —
 * именно так проявился баг, когда клиент ждал массив, а сервер отдавал
 * объект с полем `notifications` / `achievements`.
 */
class EnergyApiContractTest {

    /** Создаёт клиент, который на любой запрос отдаёт сохранённый ответ. */
    private fun clientWith(body: String, onUrl: (String) -> Unit = {}) = EnergyApi(
        buildApiHttpClient(
            engine = MockEngine { request: HttpRequestData ->
                onUrl(request.url.toString())
                respond(
                    content = body,
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
            },
            baseUrl = "http://test.local:8080/",
            tokenProvider = { null },
            installLogging = false,
        ),
    )

    private fun fixture(name: String): String =
        checkNotNull(javaClass.classLoader?.getResourceAsStream("responses/$name.json")) {
            "Нет фикстуры responses/$name.json — снимите её скриптом docs/api_contract.ps1"
        }.use { it.readBytes().toString(Charsets.UTF_8) }

    // ------------------------------------------------------------------
    // Списки, которые сервер отдаёт как JSON-массив
    // ------------------------------------------------------------------

    @Test
    fun `категории тем разбираются`() = runBlocking<Unit> {
        val result = clientWith(fixture("categories")).categories()
        assertEquals(9, result.size)
        assertTrue(result.first().title.isNotBlank())
    }

    @Test
    fun `темы категории разбираются`() = runBlocking<Unit> {
        val result = clientWith(fixture("topics")).topics(1)
        assertTrue(result.isNotEmpty())
    }

    @Test
    fun `список всех достижений разбирается`() = runBlocking<Unit> {
        val result = clientWith(fixture("all_achievements")).achievements()
        assertEquals(12, result.size)
    }

    @Test
    fun `справочник классов энергоэффективности разбирается`() = runBlocking<Unit> {
        val result = clientWith(fixture("energy_classes")).energyClasses()
        assertEquals(10, result.size)
    }

    @Test
    fun `реестр приборов разбирается`() = runBlocking<Unit> {
        val result = clientWith(fixture("appliances")).appliances()
        assertEquals(45, result.size)
    }

    @Test
    fun `справочник мер разбирается`() = runBlocking<Unit> {
        val result = clientWith(fixture("actions")).savingActions()
        assertEquals(20, result.size)
    }

    @Test
    fun `уровни сложности разбираются`() = runBlocking<Unit> {
        val result = clientWith(fixture("difficulties")).difficulties()
        assertEquals(5, result.size)
    }

    @Test
    fun `комнаты разбираются`() = runBlocking<Unit> {
        val result = clientWith(fixture("rooms")).rooms()
        assertEquals(9, result.size)
    }

    @Test
    fun `освоение категорий разбирается`() = runBlocking<Unit> {
        val result = clientWith(fixture("mastery")).mastery()
        assertTrue(result.isNotEmpty())
    }

    @Test
    fun `динамика по дням разбирается`() = runBlocking<Unit> {
        val result = clientWith(fixture("progress_days")).progressDays(30)
        assertEquals(31, result.size)
    }

    @Test
    fun `таблица рекордов разбирается`() = runBlocking<Unit> {
        val result = clientWith(fixture("leaderboard")).leaderboard(10)
        assertTrue(result.isNotEmpty())
    }

    @Test
    fun `вопросы к повторению разбираются`() = runBlocking<Unit> {
        val result = clientWith(fixture("due_for_review")).dueForReview(10)
        assertTrue(result.size >= 0)
    }

    @Test
    fun `счётчик вопросов к повторению разбирается`() = runBlocking<Unit> {
        val result = clientWith(fixture("due_count")).dueCount()
        assertTrue(result.count >= 0)
    }

    @Test
    fun `сводка для преподавателя разбирается`() = runBlocking<Unit> {
        val result = clientWith(fixture("students")).students()
        assertTrue(result.isNotEmpty())
        assertTrue(result.first().username.isNotBlank())
    }

    @Test
    fun `темы админ-раздела разбираются`() = runBlocking<Unit> {
        val result = clientWith(fixture("admin_topics")).adminTopics()
        assertTrue(result.isNotEmpty())
    }

    @Test
    fun `вопросы админ-раздела разбираются вместе с правильным вариантом`() = runBlocking<Unit> {
        val result = clientWith(fixture("admin_questions")).adminQuestions(5)
        assertTrue(result.isNotEmpty())
        assertTrue(result.first().options.isNotEmpty())
    }

    // ------------------------------------------------------------------
    // Объекты: сервер отдаёт их как JSON-объект
    // ------------------------------------------------------------------

    @Test
    fun `уведомления разбираются из объекта с полем notifications`() = runBlocking<Unit> {
        val result = clientWith(fixture("notifications")).notifications(20)
        assertTrue(result.isNotEmpty())
        assertTrue(result.first().kind.isNotBlank())
    }

    @Test
    fun `достижения игрока разбираются из объекта с полем achievements`() = runBlocking<Unit> {
        val result = clientWith(fixture("achievements")).myAchievements()
        assertTrue(result.isNotEmpty())
    }

    @Test
    fun `счётчик непрочитанных разбирается`() = runBlocking<Unit> {
        val result = clientWith(fixture("unread_count")).unreadCount()
        assertTrue(result.unreadCount >= 0)
    }

    @Test
    fun `статистика игрока разбирается`() = runBlocking<Unit> {
        val result = clientWith(fixture("stats")).myStats()
        assertTrue(result.playerId > 0)
    }

    @Test
    fun `результаты поиска разбираются`() = runBlocking<Unit> {
        val result = clientWith(fixture("search")).search("лампа", limit = 5)
        assertTrue(result.total >= 0)
    }

    @Test
    fun `поиск передаёт offset следующей страницы`() = runBlocking<Unit> {
        var url = ""
        clientWith(fixture("search")) { url = it }.search("лампа", limit = 50, offset = 50)
        assertTrue(url, url.contains("offset=50"))
    }

    @Test
    fun `справочник фильтров поиска разбирается`() = runBlocking<Unit> {
        val result = clientWith(fixture("search_facets")).searchFacets()
        assertEquals(9, result.categories.size)
        assertEquals(45, result.appliances.size)
        assertEquals(4, result.questionTypes.size)
    }
}
