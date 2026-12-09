package com.energyeffect.server.assistant

import com.energyeffect.server.config.LlmConfig
import com.energyeffect.server.config.ServerConfig
import com.energyeffect.server.db.SearchRepository
import com.energyeffect.shared.dto.AssistantRequest
import com.energyeffect.shared.dto.AssistantResponse
import com.energyeffect.shared.dto.AssistantSourceDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.slf4j.LoggerFactory
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

/** Навигацию разбирает детерминированно, остальное ищет в базе; без LLM отдаёт только источники. */
object AssistantService {

    private const val MAX_QUESTION = 300
    private const val MAX_SOURCES = 4
    private const val CACHE_SIZE = 200

    private val STOP_WORDS = setOf(
        "что", "как", "где", "зачем", "почему", "когда", "кто", "это",
        "мне", "мой", "мои", "моя", "наш", "наши", "ваш", "для", "или",
        "при", "про", "без", "над", "под", "так", "там", "тут", "если",
        "чем", "этот", "эта", "эти", "быть", "есть", "надо", "нужно",
        "можно", "много", "такой", "такая", "такие", "очень", "более",
        "менее", "самый", "самая", "всё", "все", "ещё", "уже", "только",
        "которая", "который", "которые", "которое", "которых", "вам", "вас",
        "меня", "тебе", "себе", "его", "её", "их", "она", "оно",
    )

    /** Корни энергетических тем — отсекают посторонние вопросы. */
    private val ENERGY_ROOTS = listOf(
        "энерг", "электр", "квт", "киловатт", "ватт", "тариф", "счёт", "счет",
        "платеж", "платёж", "рубл", "деньг", "сбереж", "эконом", "расход",
        "потреблен", "мощност",
        "ламп", "свет", "освещ", "люстр",
        "холодиль", "стираль", "посудомоеч", "бойлер", "водонагрев", "обогрев",
        "конвектор", "радиатор", "батаре", "плит", "духов", "микроволн",
        "чайник", "утюг", "пылесос", "телевизор", "компьютер", "ноутбук",
        "зарядк", "аккумулятор", "розетк", "прибор", "техник", "компрессор",
        "утепл", "окн", "двер", "стеклопакет", "вентил", "кондиционер",
        "климат", "тепло", "отоплен",
        "вода", "воды", "воде", "водой", "водоснабж", "водонагрев", "протеч", "аэратор", "смесител", "душ", "кран",
        "кухн", "ванн", "спальн", "гостин", "прихож", "детск", "кабинет",
        "счётчик", "счетчик", "показан",
    )

    private val log = LoggerFactory.getLogger("com.energyeffect.server.assistant")
    private val json = Json { ignoreUnknownKeys = true }
    private val http = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(5))
        .build()

    private val cache = object : LinkedHashMap<String, AssistantResponse>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, AssistantResponse>?): Boolean =
            size > CACHE_SIZE
    }

    suspend fun ask(config: ServerConfig, request: AssistantRequest): AssistantResponse =
        withContext(Dispatchers.IO) {
            val question = request.question.trim().replace(Regex("\\s+"), " ").take(MAX_QUESTION)
            require(question.length >= 2) { "Вопрос слишком короткий" }

            navigation(question)?.let { nav ->
                return@withContext AssistantResponse(answer = nav.first, action = nav.second)
            }

            val key = question.lowercase()
            synchronized(cache) { cache[key] }?.let { return@withContext it }

            val sources = findSources(question)
            val answer = if (config.llm.enabled && sources.isNotEmpty()) {
                askModel(config.llm, question, sources)
            } else {
                null
            }

            val response = AssistantResponse(answer = answer, sources = sources)
            if (answer != null) synchronized(cache) { cache[key] = response }
            response
        }

    /** Три прохода: точные слова, естественный язык, обрубки до 4 букв (MySQL не склоняет). */
    private fun findSources(question: String): List<AssistantSourceDto> {
        if (!isEnergyRelated(question)) return emptyList()
        val terms = contentTerms(question)
        if (terms.isEmpty()) return emptyList()
        fun search(query: String, natural: Boolean, anyWord: Boolean = false): List<AssistantSourceDto> =
            SearchRepository.search(
                query = query,
                topicId = null,
                categoryId = null,
                questionType = null,
                difficultyId = null,
                applianceId = null,
                savingActionId = null,
                tagCode = null,
                limit = MAX_SOURCES,
                naturalLanguage = natural,
                anyWord = anyWord,
            ).items.map { item ->
                AssistantSourceDto(
                    questionId = item.questionId,
                    text = item.text,
                    topicTitle = item.topicTitle,
                    explanation = item.explanation,
                )
            }.sortedByDescending { source ->
                // Сначала карточки, где совпала тема по самому длинному слову,
                // а не случайное «машина» в чужой теме.
                val topic = source.topicTitle?.lowercase().orEmpty()
                topic.contains(terms.maxByOrNull { it.length }?.take(4).orEmpty())
            }

        // Первое — все слова целиком, второе — естественный язык, третье —
        // обрубки по 4 буквы, любое из них. Так «лампы» находит «лампа».
        val stems = terms.joinToString(" ") { it.take(4) }
        return search(terms.joinToString(" "), natural = false)
            .ifEmpty { search(terms.joinToString(" "), natural = true) }
            .ifEmpty { search(stems, natural = false, anyWord = true) }
    }

    private fun isEnergyRelated(question: String): Boolean {
        val q = question.lowercase()
        return ENERGY_ROOTS.any { q.contains(it) }
    }

    private fun contentTerms(question: String): List<String> =
        question.lowercase()
            .split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.length >= 3 && it !in STOP_WORDS }
            .distinct()
            .take(10)

    private fun navigation(question: String): Pair<String, String>? {
        val q = question.lowercase()
        fun has(vararg words: String) = words.any { q.contains(it) }

        return when {
            has("монет", "xp", "уровен", "профил", "достижен", "статистик", "выйти", "выход", "аккаунт", "серия") ->
                "Монеты, XP, уровень, достижения и статистика — в разделе «Профиль». " +
                    "Там же кнопка выхода из аккаунта." to "profile"

            has("повтор", "ошиб") ->
                "Вопросы, в которых ошиблись, возвращаются в разделе «Повторение» — " +
                    "он открывается с главной. Правильный ответ там тоже даёт XP." to "review"

            has("аудит", "симулятор", "комнат", "макет", "бюджет", "комфорт", "меру", "меры") ->
                "Откройте «Дом» и тапните по комнате — начнётся аудит. Внутри выбирайте " +
                    "меры: бюджет и комфорт показывают, что можно применить." to "simulator"

            has("викторин", "вопрос", "отвеч", "играть") ->
                "Викторина — на вкладке «Играть». Выберите тему и сложность, дальше будет " +
                    "10 вопросов; правильные ответы дают XP и монеты." to "quiz"

            has("поиск", "найти", "фильтр") ->
                "Вкладка «Поиск» ищет по темам, приборам, мерам и ключевым словам. " +
                    "Можно отфильтровать по сложности и типу задания." to "search"

            has("справочник", "класс") ->
                "Классы энергоэффективности и характеристики приборов — в «Справочнике». " +
                    "Чем больше плюсов у класса, тем меньше прибор тратит электричества." to "reference"

            has("уведомлен") ->
                "Уведомления о новом уровне, достижениях и повторении показываются карточкой " +
                    "на главной; полный список — в меню." to "notifications"

            else -> null
        }
    }

    private fun askModel(
        config: LlmConfig,
        question: String,
        sources: List<AssistantSourceDto>,
    ): String? {
        val body = json.encodeToString(
            ChatRequest(
                model = config.model,
                messages = listOf(
                    ChatMessage("system", SYSTEM_PROMPT),
                    ChatMessage("user", userPrompt(question, sources)),
                ),
                temperature = 0.2,
                maxTokens = 220,
                // Бесплатные модели OpenRouter по умолчанию тратят лимит
                // на размышления и не оставляют текста. Нам нужен только ответ.
                reasoning = if (config.baseUrl.contains("openrouter.ai")) Reasoning(enabled = false) else null,
            ),
        )

        val request = HttpRequest.newBuilder(URI.create(config.baseUrl.trimEnd('/') + "/chat/completions"))
            .timeout(Duration.ofSeconds(config.timeoutSeconds))
            .header("Content-Type", "application/json")
            .header("Authorization", "Bearer ${config.apiKey}")
            .POST(HttpRequest.BodyPublishers.ofString(body, Charsets.UTF_8))
            .build()

        return try {
            val response = http.send(request, HttpResponse.BodyHandlers.ofString(Charsets.UTF_8))
            if (response.statusCode() !in 200..299) {
                log.warn("LLM вернула {}: {}", response.statusCode(), response.body().take(200))
                return null
            }
            json.decodeFromString<ChatResponse>(response.body())
                .choices.firstOrNull()?.message?.content?.trim()?.takeIf { it.isNotEmpty() }
        } catch (e: Exception) {
            log.warn("LLM недоступна: {}", e.message)
            null
        }
    }

    private fun userPrompt(question: String, sources: List<AssistantSourceDto>): String = buildString {
        appendLine("Фрагменты из базы знаний приложения «ЭнергоЭффект»:")
        sources.forEachIndexed { index, source ->
            appendLine("${index + 1}. ${source.topicTitle ?: "Тема"}: ${source.text.take(500)}")
            source.explanation?.takeIf { it.isNotBlank() }?.let {
                appendLine("   Разбор: ${it.take(500)}")
            }
        }
        appendLine()
        appendLine("Вопрос пользователя: $question")
    }

    private val SYSTEM_PROMPT = """
        Ты — помощник учебного приложения «ЭнергоЭффект» про энергосбережение в быту.
        Отвечай по-русски, не длиннее трёх предложений, простым текстом без Markdown.
        Пиши только по-русски, без английских слов.
        Используй только факты из фрагментов ниже; не выдумывай цифры.
        Деньги называй только в белорусских рублях (Br), расход — в кВт·ч.
        Тариф для расчётов — 0,2581 Br/кВт·ч.
        Не давай советов по электромонтажу: это работа электрика.
        Если вопрос не про энергию или приложение — вежливо откажись и предложи
        спросить про энергосбережение.
    """.trimIndent()

    @Serializable
    private data class ChatRequest(
        val model: String,
        val messages: List<ChatMessage>,
        val temperature: Double,
        @SerialName("max_tokens") val maxTokens: Int,
        val reasoning: Reasoning? = null,
    )

    @Serializable
    private data class Reasoning(val enabled: Boolean)

    @Serializable
    private data class ChatMessage(val role: String, val content: String)

    @Serializable
    private data class ChatResponse(val choices: List<ChatChoice> = emptyList())

    @Serializable
    private data class ChatChoice(val message: ChatMessage? = null)
}
