package com.energyeffect.server.db

import com.energyeffect.shared.dto.GameSessionDto
import java.sql.ResultSet
import java.sql.Types

/** SM-2, очки и достижения — в процедурах; сервер только собирает вызов. */
object SessionRepository {

    private const val COLUMNS =
        "id, mode, status, topic_category_id, difficulty_level_id, room_id, " +
            "question_count, correct_count, wrong_count, score, xp_earned, coins_earned"

    fun start(
        playerId: Long,
        mode: String,
        categoryId: Int?,
        difficultyId: Int?,
        roomId: Int?,
        questionCount: Int,
    ): Long = Database.use { conn ->
        conn.insertReturningId(
            """
            INSERT INTO game_session
                (player_id, mode, topic_category_id, difficulty_level_id, room_id,
                 status, question_count, joker_count)
            VALUES (?, ?, ?, ?, ?, 'ACTIVE', ?, 0)
            """.trimIndent(),
            listOf(playerId, mode, categoryId, difficultyId, roomId, questionCount),
        )
    }

    fun attachQuestions(sessionId: Long, questionIds: List<Int>) = Database.use { conn ->
        questionIds.forEachIndexed { index, questionId ->
            conn.update(
                "INSERT INTO session_question (session_id, question_id, position, joker_used) " +
                    "VALUES (?, ?, ?, 'NONE')",
                listOf<Any?>(sessionId, questionId, index + 1),
            )
        }
    }

    fun questionIds(sessionId: Long): List<Int> = Database.use { conn ->
        conn.selectList(
            "SELECT question_id FROM session_question WHERE session_id = ? ORDER BY position",
            listOf<Any?>(sessionId),
        ) { it.getInt("question_id") }
    }

    fun session(sessionId: Long): GameSessionDto? = Database.use { conn ->
        conn.selectList(
            "SELECT $COLUMNS FROM game_session WHERE id = ?",
            listOf<Any?>(sessionId),
        ) { it.toSessionDto() }.firstOrNull()
    }

    /** `sp_apply_answer` пишет ответ, раскладывает варианты и пересчитывает SM-2. */
    fun applyAnswer(
        sessionId: Long,
        questionId: Int,
        isCorrect: Boolean,
        responseMs: Int,
        optionIdsJson: String?,
        numericGiven: Double?,
    ): Long = Database.use { conn ->
        conn.prepareCall("{CALL sp_apply_answer(?, ?, ?, ?, ?, ?, ?)}").use { st ->
            st.setLong(1, sessionId)
            st.setInt(2, questionId)
            st.setInt(3, if (isCorrect) 1 else 0)
            st.setInt(4, responseMs.coerceAtLeast(0))
            if (optionIdsJson == null) st.setNull(5, Types.LONGVARCHAR) else st.setString(5, optionIdsJson)
            if (numericGiven == null) st.setNull(6, Types.DECIMAL) else st.setDouble(6, numericGiven)
            st.registerOutParameter(7, Types.BIGINT)
            st.execute()
            st.getLong(7)
        }
    }

    fun finish(sessionId: Long): FinishOutcome = Database.use { conn ->
        conn.prepareCall("{CALL sp_finish_session(?, ?, ?, ?)}").use { st ->
            st.setLong(1, sessionId)
            st.registerOutParameter(2, Types.INTEGER)
            st.registerOutParameter(3, Types.INTEGER)
            st.registerOutParameter(4, Types.INTEGER)
            st.execute()
            FinishOutcome(st.getInt(2), st.getInt(3), st.getInt(4))
        }
    }

    fun unlockAchievements(playerId: Long): Int = Database.use { conn ->
        conn.prepareCall("{CALL sp_unlock_achievements(?, ?)}").use { st ->
            st.setLong(1, playerId)
            st.registerOutParameter(2, Types.INTEGER)
            st.execute()
            st.getInt(2)
        }
    }

    fun questionCount(sessionId: Long): Int = Database.use { conn ->
        conn.selectList(
            "SELECT COUNT(*) AS n FROM session_question WHERE session_id = ?",
            listOf<Any?>(sessionId),
        ) { it.getInt("n") }.firstOrNull() ?: 0
    }

    /** Последняя незакрытая сессия — чтобы продолжить викторину после перезапуска. */
    fun lastActiveSessionId(playerId: Long): Long? = Database.use { conn ->
        conn.selectList(
            """
            SELECT id FROM game_session
             WHERE player_id = ? AND status = 'ACTIVE'
             ORDER BY started_at DESC
             LIMIT 1
            """.trimIndent(),
            listOf<Any?>(playerId),
        ) { it.getLong("id") }.firstOrNull()
    }

    fun playerId(sessionId: Long): Long? = Database.use { conn ->
        conn.selectList(
            "SELECT player_id FROM game_session WHERE id = ?",
            listOf<Any?>(sessionId),
        ) { it.getLong("player_id") }.firstOrNull()
    }

    fun lastAnswerPoints(sessionId: Long, questionId: Int): Int = Database.use { conn ->
        conn.selectList(
            "SELECT points_awarded FROM player_answer WHERE session_id = ? AND question_id = ? ORDER BY id DESC LIMIT 1",
            listOf<Any?>(sessionId, questionId),
        ) { it.getInt("points_awarded") }.firstOrNull() ?: 0
    }

    fun markFinished(sessionId: Long): Int = Database.use { conn ->
        conn.update(
            "UPDATE game_session SET status = 'FINISHED', finished_at = NOW() " +
                "WHERE id = ? AND status = 'ACTIVE'",
            listOf<Any?>(sessionId),
        )
    }
}

data class FinishOutcome(val score: Int, val xpEarned: Int, val coinsEarned: Int)

internal fun ResultSet.toSessionDto(): GameSessionDto = GameSessionDto(
    id = getLong("id"),
    mode = getString("mode"),
    status = getString("status"),
    topicCategoryId = getInt("topic_category_id").takeIf { !wasNull() },
    difficultyLevelId = getInt("difficulty_level_id").takeIf { !wasNull() },
    roomId = getInt("room_id").takeIf { !wasNull() },
    questionCount = getInt("question_count"),
    correctCount = getInt("correct_count"),
    wrongCount = getInt("wrong_count"),
    score = getInt("score"),
    xpEarned = getInt("xp_earned"),
    coinsEarned = getInt("coins_earned"),
)
