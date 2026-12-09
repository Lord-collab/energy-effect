package com.energyeffect.server.db

import com.energyeffect.shared.dto.AnswerOptionDto
import com.energyeffect.shared.dto.QuestionDto
import com.energyeffect.shared.dto.TopicCategoryDto
import com.energyeffect.shared.dto.TopicDto
import java.sql.ResultSet

/** Клиенту `isCorrect` всегда false — ответ проверяется на сервере. */
object ContentRepository {

    fun categories(): List<TopicCategoryDto> = Database.use { conn ->
        conn.selectList(
            """
            SELECT tc.id, tc.code, tc.title, tc.icon,
                   COUNT(q.id) AS question_count
              FROM topic_category tc
              LEFT JOIN topic t   ON t.topic_category_id = tc.id
              LEFT JOIN question q ON q.topic_id = t.id AND q.is_published = 1
             GROUP BY tc.id, tc.code, tc.title, tc.icon, tc.sort_order
             ORDER BY tc.sort_order, tc.id
            """.trimIndent(),
        ) { rs ->
            TopicCategoryDto(
                id = rs.getInt("id"),
                code = rs.getString("code"),
                title = rs.getString("title"),
                icon = rs.getString("icon"),
                questionCount = rs.getInt("question_count"),
            )
        }
    }

    fun topics(categoryId: Int?): List<TopicDto> = Database.use { conn ->
        val sql = buildString {
            append("SELECT id, topic_category_id, code, title FROM topic")
            if (categoryId != null) append(" WHERE topic_category_id = ?")
            append(" ORDER BY title")
        }
        conn.selectList(sql, if (categoryId != null) listOf<Any?>(categoryId) else emptyList()) { rs ->
            TopicDto(
                id = rs.getInt("id"),
                categoryId = rs.getInt("topic_category_id"),
                code = rs.getString("code"),
                title = rs.getString("title"),
            )
        }
    }

    /** В режиме REVIEW берём только вопросы, у которых наступил срок повторения. */
    fun pickQuestionIds(
        playerId: Long,
        categoryId: Int?,
        difficultyId: Int?,
        count: Int,
        reviewOnly: Boolean,
    ): List<Int> = Database.use { conn ->
        if (reviewOnly) {
            conn.selectList(
                """
                SELECT question_id
                  FROM question_progress
                 WHERE player_id = ? AND next_review_at IS NOT NULL AND next_review_at <= NOW()
                 ORDER BY next_review_at
                 LIMIT ?
                """.trimIndent(),
                listOf<Any?>(playerId, count),
            ) { it.getInt("question_id") }
        } else {
            val sql = StringBuilder(
                """
                SELECT DISTINCT vqf.question_id
                  FROM v_question_full vqf
                  LEFT JOIN question_progress qp
                         ON qp.question_id = vqf.question_id AND qp.player_id = ?
                 WHERE vqf.is_published = 1
                """.trimIndent(),
            )
            val params = ArrayList<Any?>(listOf(playerId))
            if (categoryId != null) {
                sql.append(" AND vqf.topic_category_id = ?")
                params += categoryId
            }
            if (difficultyId != null) {
                sql.append(" AND vqf.difficulty_id = ?")
                params += difficultyId
            }
            // Сначала то, что пора повторить, затем — просто случайный порядок.
            sql.append(" ORDER BY COALESCE(qp.next_review_at <= NOW(), 0) DESC, RAND() LIMIT ?")
            params += count
            conn.selectList(sql.toString(), params) { it.getInt("question_id") }
        }
    }

    fun publishedIds(ids: List<Int>): List<Int> {
        if (ids.isEmpty()) return emptyList()
        val placeholders = ids.joinToString(",") { "?" }
        val found = Database.use { conn ->
            conn.selectList(
                "SELECT id FROM question WHERE is_published = 1 AND id IN ($placeholders)",
                ids,
            ) { it.getInt(1) }.toSet()
        }
        return ids.filter { it in found }.distinct()
    }

    fun questions(ids: List<Int>): Map<Int, QuestionDto> {
        if (ids.isEmpty()) return emptyMap()
        val placeholders = ids.joinToString(",") { "?" }
        return Database.use { conn ->
            val rows = conn.selectList(
                """
                SELECT question_id, question_text, explanation, question_type,
                       numeric_tolerance, topic_title, topic_category_title,
                       difficulty_no, base_points, time_limit_sec
                  FROM v_question_full
                 WHERE question_id IN ($placeholders)
                """.trimIndent(),
                ids.map { it as Any? },
            ) { rs -> rs.toQuestionRow() }

            val options = conn.selectList(
                "SELECT id, question_id, position, option_text FROM answer_option " +
                    "WHERE question_id IN ($placeholders) ORDER BY question_id, position",
                ids.map { it as Any? },
            ) { rs ->
                Triple(
                    rs.getInt("question_id"),
                    rs.getLong("id"),
                    AnswerOptionDto(
                        id = rs.getLong("id"),
                        position = rs.getInt("position"),
                        text = rs.getString("option_text"),
                        isCorrect = false,
                    ),
                )
            }.groupBy({ it.first }, { it.third })

            rows.associate { row ->
                row.id to row.toDto(options[row.id].orEmpty())
            }
        }
    }

    fun question(id: Int): QuestionDto? = questions(listOf(id))[id]

    /** Возвращает вердикт и правильные варианты для разбора. */
    fun checkAnswer(
        questionId: Int,
        selectedOptionIds: List<Long>,
        numericGiven: Double?,
    ): AnswerCheck = Database.use { conn ->
        val correctOptionIds = conn.selectList(
            "SELECT id FROM answer_option WHERE question_id = ? AND is_correct = 1 ORDER BY id",
            listOf<Any?>(questionId),
        ) { it.getLong("id") }

        val key = conn.selectList(
            "SELECT question_type, numeric_answer, numeric_tolerance FROM question WHERE id = ?",
            listOf<Any?>(questionId),
        ) { rs ->
            QuestionKey(
                type = rs.getString("question_type"),
                numericAnswer = rs.getDouble("numeric_answer").takeIf { !rs.wasNull() },
                numericTolerance = rs.getDouble("numeric_tolerance").takeIf { !rs.wasNull() },
            )
        }.firstOrNull() ?: return@use AnswerCheck(false, correctOptionIds, null)

        val isCorrect = when (key.type) {
            "NUMERIC" -> {
                val target = key.numericAnswer
                numericGiven != null && target != null &&
                    kotlin.math.abs(numericGiven - target) <= (key.numericTolerance ?: DEFAULT_TOLERANCE)
            }
            "MULTI_CHOICE" -> selectedOptionIds.isNotEmpty() &&
                selectedOptionIds.toSet() == correctOptionIds.toSet()
            else -> selectedOptionIds.size == 1 &&
                selectedOptionIds.toSet() == correctOptionIds.toSet()
        }
        AnswerCheck(isCorrect, correctOptionIds, key.numericAnswer)
    }

    private const val DEFAULT_TOLERANCE = 0.01
}

private class QuestionKey(
    val type: String,
    val numericAnswer: Double?,
    val numericTolerance: Double?,
)

data class AnswerCheck(
    val isCorrect: Boolean,
    val correctOptionIds: List<Long>,
    val numericAnswerCorrect: Double?,
)

private class QuestionRow(
    val id: Int,
    val text: String,
    val explanation: String?,
    val type: String,
    val numericTolerance: Double?,
    val topicTitle: String,
    val categoryTitle: String,
    val difficultyNo: Int,
    val basePoints: Int,
    val timeLimitSec: Int,
)

private fun ResultSet.toQuestionRow() = QuestionRow(
    id = getInt("question_id"),
    text = getString("question_text"),
    explanation = getString("explanation"),
    type = getString("question_type"),
    numericTolerance = getDouble("numeric_tolerance").takeIf { !wasNull() },
    topicTitle = getString("topic_title"),
    categoryTitle = getString("topic_category_title"),
    difficultyNo = getInt("difficulty_no"),
    basePoints = getInt("base_points"),
    timeLimitSec = getInt("time_limit_sec"),
)

private fun QuestionRow.toDto(options: List<AnswerOptionDto>) = QuestionDto(
    id = id,
    questionType = type,
    text = text,
    explanation = explanation,
    categoryTitle = categoryTitle,
    topicTitle = topicTitle,
    difficultyLevel = difficultyNo,
    basePoints = basePoints,
    timeLimitSec = timeLimitSec,
    numericTolerance = numericTolerance,
    options = options,
)
