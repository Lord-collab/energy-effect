package com.energyeffect.server.db

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import java.math.BigDecimal
import java.sql.Connection
import java.sql.PreparedStatement
import java.sql.ResultSet
import java.sql.Statement
import java.sql.Types

/** SM-2, итоги сессий и достижения живут в процедурах СУБД, сервер их только вызывает. */
object Database {

    @Volatile
    private var pool: HikariDataSource? = null

    fun init(config: com.energyeffect.server.config.ServerConfig) {
        pool = HikariDataSource(HikariConfig().apply {
            jdbcUrl = config.db.jdbcUrl
            username = config.db.user
            password = config.db.password
            driverClassName = "org.mariadb.jdbc.Driver"
            maximumPoolSize = config.db.poolSize
            minimumIdle = 1
            // Небольшая пауза: если БД недоступна, клиент должен получить
            // ответ быстро, а не ждать десять секунд.
            connectionTimeout = 3_000
            validationTimeout = 2_000
            poolName = "energy-effect-pool"
            addDataSourceProperty("characterEncoding", "utf8mb4")
        })
    }

    fun connection(): Connection =
        (pool ?: error("Database не инициализирован")).connection

    fun <T> use(block: (Connection) -> T): T = connection().use(block)

    fun close() {
        pool?.close()
        pool = null
    }

    fun isHealthy(): Boolean = try {
        connection().use { it.isValid(2) }
    } catch (_: Exception) {
        false
    }
}

fun PreparedStatement.bindAll(params: List<Any?>) {
    params.forEachIndexed { i, value ->
        val index = i + 1
        when (value) {
            null -> setNull(index, Types.NULL)
            is String -> setString(index, value)
            is Int -> setInt(index, value)
            is Long -> setLong(index, value)
            is Double -> setDouble(index, value)
            is Float -> setFloat(index, value)
            is Boolean -> setBoolean(index, value)
            is BigDecimal -> setBigDecimal(index, value)
            else -> setObject(index, value)
        }
    }
}

fun Connection.selectOne(sql: String, params: List<Any?> = emptyList(), mapper: (ResultSet) -> Any): Any? =
    prepareStatement(sql).use { st ->
        st.bindAll(params)
        st.executeQuery().use { rs -> if (rs.next()) mapper(rs) else null }
    }

inline fun <T> Connection.selectList(
    sql: String,
    params: List<Any?> = emptyList(),
    crossinline mapper: (ResultSet) -> T,
): List<T> = prepareStatement(sql).use { st ->
    st.bindAll(params)
    st.executeQuery().use { rs ->
        val rows = ArrayList<T>()
        while (rs.next()) rows += mapper(rs)
        rs.close()
        rows
    }
}

fun Connection.update(sql: String, params: List<Any?> = emptyList()): Int =
    prepareStatement(sql).use { st ->
        st.bindAll(params)
        st.executeUpdate()
    }

/** `@app_user` живёт в соединении из пула — выставляем перед каждой правкой вопроса. */
fun Connection.setAuditUser(login: String) {
    prepareStatement("SET @app_user = ?").use { st ->
        st.setString(1, login)
        st.execute()
    }
}

fun Connection.insertReturningId(sql: String, params: List<Any?> = emptyList()): Long =
    prepareStatement(sql, Statement.RETURN_GENERATED_KEYS).use { st ->
        st.bindAll(params)
        st.executeUpdate()
        st.generatedKeys.use { keys -> if (keys.next()) keys.getLong(1) else 0L }
    }
