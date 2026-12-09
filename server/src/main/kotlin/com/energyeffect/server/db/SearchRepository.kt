package com.energyeffect.server.db

import com.energyeffect.shared.dto.ApplianceRefDto
import com.energyeffect.shared.dto.DifficultyRefDto
import com.energyeffect.shared.dto.SearchFacetsDto
import com.energyeffect.shared.dto.SearchFiltersDto
import com.energyeffect.shared.dto.SearchResponseDto
import com.energyeffect.shared.dto.SearchResultDto
import com.energyeffect.shared.dto.SavingActionRefDto
import com.energyeffect.shared.dto.TagRefDto

/** Полнотекстовый индекс по `question.search_vector`, фильтры — поверх `v_question_full`. */
object SearchRepository {

    private const val MIN_TOKEN_LENGTH = 3

    fun search(
        query: String?,
        topicId: Int?,
        categoryId: Int?,
        questionType: String?,
        difficultyId: Int?,
        applianceId: Int?,
        savingActionId: Int?,
        tagCode: String?,
        limit: Int = 50,
        offset: Int = 0,
        naturalLanguage: Boolean = false,
        anyWord: Boolean = false,
    ): SearchResponseDto = Database.use { conn ->

        val matchQuery = if (naturalLanguage) {
            query?.takeIf { it.isNotBlank() }
        } else {
            buildBooleanQuery(query, anyWord)
        }
        val matchMode = if (naturalLanguage) "NATURAL LANGUAGE MODE" else "BOOLEAN MODE"

        val where = StringBuilder("WHERE vqf.is_published = 1")
        val params = ArrayList<Any?>()

        // Релевантность считается по полнотекстовому индексу
        val relevanceExpr = if (matchQuery != null) {
            "MATCH(q.search_vector) AGAINST(? IN $matchMode)"
        } else {
            "0"
        }
        if (matchQuery != null) params += matchQuery

        topicId?.let { where.append(" AND vqf.topic_id = ?"); params += it }
        categoryId?.let { where.append(" AND vqf.topic_category_id = ?"); params += it }
        questionType?.let { where.append(" AND vqf.question_type = ?"); params += it }
        difficultyId?.let { where.append(" AND vqf.difficulty_id = ?"); params += it }

        if (applianceId != null) {
            where.append(
                " AND EXISTS (SELECT 1 FROM question_appliance qa" +
                    " WHERE qa.question_id = vqf.question_id AND qa.appliance_id = ?)",
            )
            params += applianceId
        }

        if (savingActionId != null) {
            where.append(
                " AND EXISTS (SELECT 1 FROM question_saving_action qsa" +
                    " WHERE qsa.question_id = vqf.question_id AND qsa.saving_action_id = ?)",
            )
            params += savingActionId
        }

        tagCode?.let {
            where.append(
                " AND EXISTS (SELECT 1 FROM question_tag qt" +
                    " JOIN tag tg ON tg.id = qt.tag_id" +
                    " WHERE qt.question_id = vqf.question_id AND tg.code = ?)",
            )
            params += it
        }

        if (matchQuery != null) {
            where.append(" AND MATCH(q.search_vector) AGAINST(? IN $matchMode)")
            params += matchQuery
        }

        val sql = "SELECT vqf.question_id, vqf.question_type, vqf.question_text, vqf.explanation," +
            " vqf.topic_category_id, vqf.topic_category_title," +
            " vqf.topic_id, vqf.topic_title," +
            " vqf.difficulty_id, vqf.difficulty_no, vqf.difficulty_title," +
            " vqf.base_points, vqf.time_limit_sec, vqf.tag_codes," +
            " $relevanceExpr AS relevance," +
            " COUNT(*) OVER () AS total_count" +
            " FROM question q" +
            " JOIN v_question_full vqf ON vqf.question_id = q.id" +
            " $where" +
            " ORDER BY relevance DESC, vqf.question_id" +
            " LIMIT ? OFFSET ?"

        val rows = conn.selectList(sql, params + listOf<Any?>(limit, offset)) { rs ->            SearchResultDto(
                questionId = rs.getInt("question_id"),
                questionType = rs.getString("question_type"),
                text = rs.getString("question_text"),
                explanation = rs.getString("explanation"),
                categoryId = rs.getInt("topic_category_id"),
                categoryTitle = rs.getString("topic_category_title"),
                topicId = rs.getInt("topic_id"),
                topicTitle = rs.getString("topic_title"),
                difficultyId = rs.getInt("difficulty_id"),
                difficultyLevel = rs.getInt("difficulty_no"),
                difficultyTitle = rs.getString("difficulty_title"),
                basePoints = rs.getInt("base_points"),
                timeLimitSec = rs.getInt("time_limit_sec"),
                tagCodes = rs.getString("tag_codes"),
                relevance = rs.getDouble("relevance"),
            ) to rs.getInt("total_count")
        }

        SearchResponseDto(
            total = rows.firstOrNull()?.second ?: 0,
            items = rows.map { it.first },
            filters = SearchFiltersDto(
                query = query?.takeIf { it.isNotBlank() },
                topicId = topicId,
                categoryId = categoryId,
                questionType = questionType,
                difficultyId = difficultyId,
                applianceId = applianceId,
                savingActionId = savingActionId,
                tagCode = tagCode,
            ),
        )
    }

    fun facets(): SearchFacetsDto = Database.use { conn ->
        val categories = conn.selectList(
            "SELECT id, code, title, icon FROM topic_category ORDER BY sort_order, id",
        ) { rs ->
            com.energyeffect.shared.dto.TopicCategoryDto(
                id = rs.getInt("id"),
                code = rs.getString("code"),
                title = rs.getString("title"),
                icon = rs.getString("icon"),
            )
        }

        val topics = conn.selectList(
            "SELECT id, topic_category_id, code, title FROM topic ORDER BY title",
        ) { rs ->
            com.energyeffect.shared.dto.TopicDto(
                id = rs.getInt("id"),
                categoryId = rs.getInt("topic_category_id"),
                code = rs.getString("code"),
                title = rs.getString("title"),
            )
        }

        val difficulties = conn.selectList(
            "SELECT id, level_no, title, base_points FROM difficulty_level ORDER BY level_no",
        ) { rs ->
            DifficultyRefDto(
                id = rs.getInt("id"),
                levelNo = rs.getInt("level_no"),
                title = rs.getString("title"),
                basePoints = rs.getInt("base_points"),
            )
        }

        val appliances = conn.selectList(
            """
            SELECT a.id, a.code, a.title, ac.title AS category_title
              FROM appliance a
              JOIN appliance_category ac ON ac.id = a.category_id
             ORDER BY ac.title, a.title
            """.trimIndent(),
        ) { rs ->
            ApplianceRefDto(
                id = rs.getInt("id"),
                code = rs.getString("code"),
                title = rs.getString("title"),
                categoryTitle = rs.getString("category_title"),
            )
        }

        val actions = conn.selectList(
            "SELECT id, code, title, action_kind FROM saving_action ORDER BY title",
        ) { rs ->
            SavingActionRefDto(
                id = rs.getInt("id"),
                code = rs.getString("code"),
                title = rs.getString("title"),
                actionKind = rs.getString("action_kind"),
            )
        }

        val tags = conn.selectList(
            """
            SELECT tg.id, tg.code, tg.title
              FROM tag tg
             WHERE EXISTS (SELECT 1 FROM question_tag qt WHERE qt.tag_id = tg.id)
             ORDER BY tg.title
            """.trimIndent(),
        ) { rs ->
            TagRefDto(
                id = rs.getInt("id"),
                code = rs.getString("code"),
                title = rs.getString("title"),
            )
        }

        SearchFacetsDto(
            categories = categories,
            topics = topics,
            questionTypes = listOf("ONE_CHOICE", "MULTI_CHOICE", "TRUE_FALSE", "NUMERIC"),
            difficulties = difficulties,
            appliances = appliances,
            actions = actions,
            tags = tags,
        )
    }

    /** Каждое слово — обязательный префикс: InnoDB не склоняет, иначе «лампа» не найдёт «лампочки». */
    private fun buildBooleanQuery(query: String?, anyWord: Boolean = false): String? {
        if (query.isNullOrBlank()) return null
        val terms = query
            .split(Regex("[^\\p{L}\\p{N}]+"))
            .map { it.trim() }
            .filter { it.length >= MIN_TOKEN_LENGTH }
        if (terms.isEmpty()) return null
        return terms.joinToString(" ") { if (anyWord) "$it*" else "+$it*" }
    }
}
