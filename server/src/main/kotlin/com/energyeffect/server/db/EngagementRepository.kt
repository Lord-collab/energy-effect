package com.energyeffect.server.db

import com.energyeffect.shared.dto.DailyChallengeDto
import com.energyeffect.shared.dto.FiftyFiftyDto
import com.energyeffect.shared.dto.JokerShopResponse
import java.sql.Types

/** Правила дня, серии и джокеров — в представлениях и процедурах СУБД. */
object EngagementRepository {

    private const val JOKER_PRICE = 200

    fun daily(playerId: Long): DailyChallengeDto = Database.use { conn ->
        val ids = conn.selectList(
            "SELECT question_id FROM v_daily_questions ORDER BY pos",
        ) { it.getInt(1) }

        val answered = if (ids.isEmpty()) 0 else conn.selectList(
            """
            SELECT COUNT(DISTINCT pa.question_id)
              FROM player_answer pa
              JOIN game_session gs ON gs.id = pa.session_id
             WHERE gs.player_id = ?
               AND DATE(pa.answered_at) = CURDATE()
               AND pa.question_id IN (${ids.joinToString(",") { "?" }})
            """.trimIndent(),
            listOf<Any?>(playerId) + ids,
        ) { it.getInt(1) }.firstOrNull() ?: 0

        DailyChallengeDto(
            date = conn.selectList("SELECT CURDATE()") { it.getString(1) }.firstOrNull() ?: "",
            target = ids.size,
            answeredToday = answered,
            completed = ids.isNotEmpty() && answered >= ids.size,
            questionIds = ids,
        )
    }

    fun buyJoker(playerId: Long): JokerShopResponse = Database.use { conn ->
        conn.prepareCall("{CALL sp_buy_joker(?, ?, ?, ?)}").use { st ->
            st.setLong(1, playerId)
            st.registerOutParameter(2, Types.TINYINT)
            st.registerOutParameter(3, Types.INTEGER)
            st.registerOutParameter(4, Types.TINYINT)
            st.execute()
            JokerShopResponse(
                coins = st.getInt(3),
                jokers = st.getInt(4),
                price = JOKER_PRICE,
                purchased = st.getInt(2) == 1,
            )
        }
    }

    fun useJoker(playerId: Long): JokerShopResponse = Database.use { conn ->
        val (ok, jokers) = chargeJoker(conn, playerId)
        JokerShopResponse(
            coins = conn.selectList("SELECT coins FROM player WHERE id = ?", listOf(playerId)) {
                it.getInt(1)
            }.firstOrNull() ?: 0,
            jokers = jokers,
            price = JOKER_PRICE,
            purchased = ok,
        )
    }

    /** Неверные варианты выбирает сервер: клиент не знает, какой ответ правильный. */
    fun fiftyFifty(playerId: Long, questionId: Int): FiftyFiftyDto = Database.use { conn ->
        // Сначала выбираем неверные варианты: если вопрос числовой или
        // вариантов мало, джокер не тратим.
        val hidden = conn.selectList(
            """
            SELECT id FROM answer_option
             WHERE question_id = ? AND is_correct = 0
             ORDER BY RAND()
             LIMIT 2
            """.trimIndent(),
            listOf<Any?>(questionId),
        ) { it.getLong(1) }

        if (hidden.isEmpty()) {
            val jokers = conn.selectList(
                "SELECT jokers FROM player WHERE id = ?",
                listOf(playerId),
            ) { it.getInt(1) }.firstOrNull() ?: 0
            return@use FiftyFiftyDto(jokers = jokers, used = false)
        }

        val (ok, jokers) = chargeJoker(conn, playerId)
        FiftyFiftyDto(
            hiddenOptionIds = if (ok) hidden else emptyList(),
            jokers = jokers,
            used = ok,
        )
    }

    private fun chargeJoker(conn: java.sql.Connection, playerId: Long): Pair<Boolean, Int> {
        conn.prepareCall("{CALL sp_use_joker(?, ?, ?)}").use { st ->
            st.setLong(1, playerId)
            st.registerOutParameter(2, Types.TINYINT)
            st.registerOutParameter(3, Types.TINYINT)
            st.execute()
            return (st.getInt(2) == 1) to st.getInt(3)
        }
    }
}
