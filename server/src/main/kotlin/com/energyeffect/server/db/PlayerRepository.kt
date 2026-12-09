package com.energyeffect.server.db

import at.favre.lib.crypto.bcrypt.BCrypt
import com.energyeffect.shared.dto.PlayerDto
import com.energyeffect.shared.dto.PlayerStatsDto
import java.sql.ResultSet

/** Пароль хранится BCrypt-хешем; открытый пароль в базу не попадает. */
object PlayerRepository {

    private const val BCRYPT_COST = 10

    private val hasher: BCrypt.Hasher = BCrypt.withDefaults()
    private val verifier: BCrypt.Verifyer = BCrypt.verifyer()

    private const val COLUMNS =
        "p.id, p.username, p.display_name, p.email, p.is_guest, p.xp, p.coins, p.jokers, p.level_no, r.code AS role"

    private const val FROM_PLAYER = " FROM player p JOIN role r ON r.id = p.role_id"

    fun create(username: String, displayName: String, email: String?, password: String): Long =
        Database.use { conn ->
            conn.insertReturningId(
                """
                INSERT INTO player (username, display_name, email, password_hash, is_guest)
                VALUES (?, ?, ?, ?, 0)
                """.trimIndent(),
                listOf(username, displayName, email?.takeIf { it.isNotBlank() }, hashPassword(password)),
            )
        }

    fun createGuest(): Long = Database.use { conn ->
        val suffix = System.currentTimeMillis().toString().takeLast(8)
        conn.insertReturningId(
            "INSERT INTO player (username, display_name, password_hash, is_guest) VALUES (?, ?, ?, 1)",
            listOf("guest_$suffix", "Гость $suffix", hashPassword("guest-$suffix")),
        )
    }

    fun findById(id: Long): PlayerDto? = Database.use { conn ->
        conn.selectList("SELECT $COLUMNS$FROM_PLAYER WHERE p.id = ?", listOf(id)) { it.toPlayerDto() }
            .firstOrNull()
    }

    /** Соль у каждого хеша своя, поэтому сверка — BCrypt, а не сравнение в SQL. */
    fun authenticate(username: String, password: String): PlayerDto? {
        val row = Database.use { conn ->
            conn.selectList(
                "SELECT $COLUMNS, p.password_hash$FROM_PLAYER WHERE p.username = ?",
                listOf(username),
            ) { rs ->
                rs.getString("password_hash") to rs.toPlayerDto()
            }.firstOrNull()
        } ?: return null

        val (hash, player) = row
        if (hash.isNullOrBlank()) return null
        if (!verifier.verify(password.toCharArray(), hash).verified) return null
        return player
    }

    fun existsByUsername(username: String): Boolean = Database.use { conn ->
        conn.selectList("SELECT 1 FROM player WHERE username = ?", listOf(username)) { 1 }.isNotEmpty()
    }

    fun touch(playerId: Long) {
        Database.use { conn ->
            conn.update("UPDATE player SET last_seen_at = NOW() WHERE id = ?", listOf(playerId))
        }
    }

    fun deletePlayer(playerId: Long): Boolean =
        Database.use { conn ->
            conn.prepareStatement("DELETE FROM player WHERE id = ?").use { st ->
                st.setLong(1, playerId)
                st.executeUpdate() > 0
            }
        }

    fun stats(playerId: Long): PlayerStatsDto? = Database.use { conn ->
        conn.selectList(
            """
            SELECT v.player_id, v.username, v.display_name, v.xp, v.coins, v.level_no,
                   v.total_answers, v.correct_answers, v.accuracy_pct, v.finished_sessions,
                   v.best_score, v.kwh_saved, v.achievements_unlocked,
                   v.questions_in_review, v.questions_in_progress, v.avg_response_ms,
                   p.jokers, fn_streak_days(v.player_id) AS streak_days
            FROM v_player_stats v
            JOIN player p ON p.id = v.player_id
            WHERE v.player_id = ?
            """.trimIndent(),
            listOf(playerId),
        ) { it.toStatsDto() }.firstOrNull()
    }

    fun hashPassword(password: String): String =
        hasher.hashToString(BCRYPT_COST, password.toCharArray())
}

internal fun ResultSet.toPlayerDto(): PlayerDto = PlayerDto(
    id = getLong("id"),
    username = getString("username"),
    displayName = getString("display_name") ?: getString("username"),
    email = getString("email"),
    isGuest = getBoolean("is_guest"),
    xp = getInt("xp"),
    coins = getInt("coins"),
    jokers = getInt("jokers"),
    levelNo = getInt("level_no"),
    role = getString("role"),
)

internal fun ResultSet.toStatsDto(): PlayerStatsDto = PlayerStatsDto(
    playerId = getLong("player_id"),
    username = getString("username"),
    displayName = getString("display_name"),
    xp = getInt("xp"),
    coins = getInt("coins"),
    levelNo = getInt("level_no"),
    totalAnswers = getInt("total_answers"),
    correctAnswers = getInt("correct_answers"),
    accuracyPct = getDouble("accuracy_pct"),
    finishedSessions = getInt("finished_sessions"),
    bestScore = getInt("best_score"),
    kwhSaved = getDouble("kwh_saved"),
    achievementsUnlocked = getInt("achievements_unlocked"),
    questionsInReview = getInt("questions_in_review"),
    questionsInProgress = getInt("questions_in_progress"),
    avgResponseMs = getInt("avg_response_ms"),
    streakDays = getInt("streak_days"),
    jokers = getInt("jokers"),
)
