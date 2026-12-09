package com.energyeffect.server.config

data class ServerConfig(
    val host: String,
    val port: Int,
    val db: DbConfig,
    val jwt: JwtConfig,
    /** Тариф 0,2581 BYN/кВт·ч — субсидируемый для домов с электроплитой, energosbyt.by. */
    val tariffBynPerKwh: Double,
    val llm: LlmConfig,
    val corsHosts: List<String>,
) {
    companion object {
        fun fromEnvironment(env: Map<String, String> = System.getenv()): ServerConfig = ServerConfig(
            host = env["SERVER_HOST"] ?: "0.0.0.0",
            port = (env["SERVER_PORT"] ?: "8080").toInt(),
            db = DbConfig(
                host = env["DB_HOST"] ?: "127.0.0.1",
                port = (env["DB_PORT"] ?: "3306").toInt(),
                name = env["DB_NAME"] ?: "energy_effect",
                user = env["DB_USER"] ?: "energy_app",
                password = env["DB_PASSWORD"] ?: "EnergyApp_2026!",
                poolSize = (env["DB_POOL_SIZE"] ?: "8").toInt(),
            ),
            jwt = JwtConfig(
                secret = env["JWT_SECRET"] ?: "energy-effect-dev-secret-change-me-0123456789",
                issuer = env["JWT_ISSUER"] ?: "energy-effect",
                realm = env["JWT_REALM"] ?: "energy-effect-api",
                ttlSeconds = (env["JWT_TTL_SECONDS"] ?: (7 * 24 * 3600).toString()).toLong(),
            ),
            tariffBynPerKwh = (env["TARIFF_BYN_PER_KWH"] ?: "0.2581").toDouble(),
            llm = LlmConfig(
                baseUrl = env["LLM_BASE_URL"] ?: "https://openrouter.ai/api/v1",
                apiKey = env["LLM_API_KEY"] ?: "",
                model = env["LLM_MODEL"] ?: "dots-studio/dots-3-note-preview:free",
                timeoutSeconds = (env["LLM_TIMEOUT_SECONDS"] ?: "20").toLong(),
            ),
            corsHosts = (env["CORS_HOSTS"] ?: "localhost:8080,127.0.0.1:8080")
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() },
        )
    }
}

/** OpenAI-совместимый шлюз; без ключа помощник отвечает только карточками из базы. */
data class LlmConfig(
    val baseUrl: String,
    val apiKey: String,
    val model: String,
    val timeoutSeconds: Long,
) {
    val enabled: Boolean get() = apiKey.isNotBlank()
}

data class DbConfig(
    val host: String,
    val port: Int,
    val name: String,
    val user: String,
    val password: String,
    val poolSize: Int,
) {
    val jdbcUrl: String get() = "jdbc:mariadb://$host:$port/$name?useUnicode=true&characterEncoding=utf8mb4"
}

data class JwtConfig(
    val secret: String,
    val issuer: String,
    val realm: String,
    val ttlSeconds: Long,
)
