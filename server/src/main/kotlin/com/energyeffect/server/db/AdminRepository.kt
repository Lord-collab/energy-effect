package com.energyeffect.server.db

import com.energyeffect.shared.dto.AdminOptionDto
import com.energyeffect.shared.dto.AdminQuestionDto
import com.energyeffect.shared.dto.AchievementDto
import com.energyeffect.shared.dto.ApplianceRefDto
import com.energyeffect.shared.dto.ExportOptionDto
import com.energyeffect.shared.dto.ExportPlayerDto
import com.energyeffect.shared.dto.ExportQuestionDto
import com.energyeffect.shared.dto.ImportQuestionDto
import com.energyeffect.shared.dto.ImportQuestionsRequest
import com.energyeffect.shared.dto.ImportResultDto
import com.energyeffect.shared.dto.SavingActionRefDto
import com.energyeffect.shared.dto.SavingActionUpsertRequest
import com.energyeffect.shared.dto.TeacherStudentDto
import com.energyeffect.shared.dto.TopicDto
import com.energyeffect.shared.dto.TopicUpsertRequest
import java.sql.Connection
import java.math.BigDecimal
import java.sql.ResultSet
import kotlinx.serialization.Serializable

/** Изменения вопросов пишутся в `question_audit` триггерами. */
object AdminRepository {

    fun students(): List<TeacherStudentDto> = Database.use { conn ->
        conn.selectList(
            """
            SELECT v.player_id, v.username, v.display_name, v.role_code, v.level_no, v.xp, v.coins,
                   v.total_answers, v.correct_answers, v.accuracy_pct, v.finished_sessions,
                   v.questions_in_review, v.achievements_unlocked, v.kwh_saved,
                   v.avg_response_ms, v.active_days, v.last_activity,
                   v.weakest_category, v.weakest_category_pct, v.recommended_topic
              FROM v_teacher_overview v
              JOIN player p ON p.id = v.player_id
             WHERE p.is_guest = 0
             ORDER BY v.accuracy_pct ASC, v.username
            """.trimIndent(),
        ) { rs ->
            TeacherStudentDto(
                playerId = rs.getLong("player_id"),
                username = rs.getString("username"),
                displayName = rs.getString("display_name"),
                roleCode = rs.getString("role_code"),
                levelNo = rs.getInt("level_no"),
                xp = rs.getInt("xp"),
                coins = rs.getInt("coins"),
                totalAnswers = rs.getInt("total_answers"),
                correctAnswers = rs.getInt("correct_answers"),
                accuracyPct = rs.getDouble("accuracy_pct"),
                finishedSessions = rs.getInt("finished_sessions"),
                questionsInReview = rs.getInt("questions_in_review"),
                achievementsUnlocked = rs.getInt("achievements_unlocked"),
                kwhSaved = rs.getDouble("kwh_saved"),
                avgResponseMs = rs.getInt("avg_response_ms"),
                activeDays = rs.getInt("active_days"),
                lastActivity = rs.getString("last_activity"),
                weakestCategory = rs.getString("weakest_category"),
                weakestCategoryPct = rs.getDouble("weakest_category_pct").takeIf { !rs.wasNull() },
                recommendedTopic = rs.getString("recommended_topic"),
            )
        }
    }

    fun teacherReport(): TeacherReportDto = Database.use { conn ->
        val rows = conn.selectList(
            """
            SELECT COUNT(*) AS total_students,
                   SUM(total_answers) AS total_answers,
                   SUM(correct_answers) AS total_correct,
                   ROUND(100.0 * SUM(correct_answers) / NULLIF(SUM(total_answers), 0), 2) AS avg_accuracy_pct,
                   SUM(finished_sessions) AS total_sessions,
                   SUM(kwh_saved) AS total_kwh_saved,
                   COUNT(CASE WHEN accuracy_pct < 50 AND total_answers >= 3 THEN 1 END) AS weak_students
              FROM v_teacher_overview v
              JOIN player p ON p.id = v.player_id
             WHERE p.is_guest = 0
            """.trimIndent(),
        ) { rs ->
            TeacherReportDto(
                totalStudents = rs.getInt("total_students"),
                totalAnswers = rs.getInt("total_answers"),
                totalCorrect = rs.getInt("total_correct"),
                avgAccuracyPct = rs.getDouble("avg_accuracy_pct"),
                totalSessions = rs.getInt("total_sessions"),
                totalKwhSaved = rs.getDouble("total_kwh_saved"),
                weakStudents = rs.getInt("weak_students"),
            )
        }
        rows.first()
    }

    fun listTopics(): List<TopicDto> = Database.use { conn ->
        conn.selectList(
            "SELECT id, topic_category_id, code, title FROM topic ORDER BY topic_category_id, title",
        ) { rs ->
            TopicDto(
                id = rs.getInt("id"),
                categoryId = rs.getInt("topic_category_id"),
                code = rs.getString("code"),
                title = rs.getString("title"),
            )
        }
    }

    fun createTopic(request: TopicUpsertRequest): Int = Database.use { conn ->
        conn.insertReturningId(
            """
            INSERT INTO topic (topic_category_id, code, title, summary)
            VALUES (?, ?, ?, ?)
            """.trimIndent(),
            listOf<Any?>(request.categoryId, request.code, request.title, request.summary),
        ).toInt()
    }

    fun updateTopic(id: Int, request: TopicUpsertRequest): Boolean = Database.use { conn ->
        conn.update(
            """
            UPDATE topic
               SET topic_category_id = ?, code = ?, title = ?, summary = ?
             WHERE id = ?
            """.trimIndent(),
            listOf<Any?>(request.categoryId, request.code, request.title, request.summary, id),
        ) > 0
    }

    fun deleteTopic(id: Int): Boolean = Database.use { conn ->
        conn.update("DELETE FROM topic WHERE id = ?", listOf<Any?>(id)) > 0
    }

    fun listQuestions(limit: Int = 100, offset: Int = 0): List<AdminQuestionDto> = Database.use { conn ->
        val ids = conn.selectList(
            """
            SELECT q.id
              FROM question q
              JOIN v_question_full vqf ON vqf.question_id = q.id
             ORDER BY q.id
             LIMIT ? OFFSET ?
            """.trimIndent(),
            listOf<Any?>(limit, offset),
        ) { it.getInt("id") }

        if (ids.isEmpty()) return@use emptyList()

        val placeholders = ids.joinToString(",") { "?" }
        val rows = conn.selectList(
            """
            SELECT vqf.question_id, vqf.question_text, vqf.explanation, vqf.question_type,
                   vqf.source_ref, vqf.numeric_answer, vqf.numeric_tolerance, vqf.is_published,
                   vqf.topic_id, vqf.topic_title, vqf.topic_category_title,
                   vqf.difficulty_id, vqf.difficulty_no, vqf.tag_codes
              FROM v_question_full vqf
             WHERE vqf.question_id IN ($placeholders)
             ORDER BY vqf.question_id
            """.trimIndent(),
            ids.map { it as Any? },
        ) { rs -> rs.toAdminQuestion(emptyList()) }

        val options = conn.selectList(
            "SELECT id, question_id, position, option_text, is_correct FROM answer_option " +
                "WHERE question_id IN ($placeholders) ORDER BY question_id, position",
            ids.map { it as Any? },
        ) { rs ->
            rs.getInt("question_id") to AdminOptionDto(
                id = rs.getLong("id"),
                position = rs.getInt("position"),
                optionText = rs.getString("option_text"),
                isCorrect = rs.getBoolean("is_correct"),
            )
        }.groupBy({ it.first }, { it.second })

        rows.map { it.copy(options = options[it.id].orEmpty()) }
    }

    fun createQuestion(
        request: com.energyeffect.shared.dto.QuestionUpsertRequest,
        changedBy: String,
    ): Int =
        Database.use { conn ->
            conn.setAuditUser(changedBy)
            conn.autoCommit = false
            try {
                val id = conn.insertReturningId(
                    """
                    INSERT INTO question (topic_id, difficulty_level_id, question_type,
                                          question_text, explanation, source_ref,
                                          numeric_answer, numeric_tolerance, is_published)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """.trimIndent(),
                    listOf<Any?>(
                        request.topicId,
                        request.difficultyLevelId,
                        request.questionType,
                        request.questionText,
                        request.explanation,
                        request.sourceRef,
                        request.numericAnswer,
                        request.numericTolerance,
                        if (request.isPublished) 1 else 0,
                    ),
                ).toInt()
                replaceOptions(conn, id, request.options)
                conn.commit()
                id
            } catch (e: Exception) {
                conn.rollback()
                throw e
            } finally {
                conn.autoCommit = true
            }
        }

    fun updateQuestion(
        id: Int,
        request: com.energyeffect.shared.dto.QuestionUpsertRequest,
        changedBy: String,
    ): Boolean =
        Database.use { conn ->
            conn.setAuditUser(changedBy)
            conn.autoCommit = false
            try {
                val updated = conn.update(
                    """
                    UPDATE question
                       SET topic_id = ?, difficulty_level_id = ?, question_type = ?,
                           question_text = ?, explanation = ?, source_ref = ?,
                           numeric_answer = ?, numeric_tolerance = ?, is_published = ?
                     WHERE id = ?
                    """.trimIndent(),
                    listOf<Any?>(
                        request.topicId,
                        request.difficultyLevelId,
                        request.questionType,
                        request.questionText,
                        request.explanation,
                        request.sourceRef,
                        request.numericAnswer,
                        request.numericTolerance,
                        if (request.isPublished) 1 else 0,
                        id,
                    ),
                ) > 0
                if (updated) replaceOptions(conn, id, request.options)
                conn.commit()
                updated
            } catch (e: Exception) {
                conn.rollback()
                throw e
            } finally {
                conn.autoCommit = true
            }
        }

    fun deleteQuestion(id: Int, changedBy: String): Boolean = Database.use { conn ->
        conn.setAuditUser(changedBy)
        conn.update("DELETE FROM question WHERE id = ?", listOf<Any?>(id)) > 0
    }

    /** Порядок важен для триггеров: снять флаг правильного, удалить, вставить заново. */
    private fun replaceOptions(
        conn: Connection,
        questionId: Int,
        options: List<com.energyeffect.shared.dto.AnswerOptionUpsertRequest>,
    ) {
        conn.update(
            "UPDATE answer_option SET is_correct = 0 WHERE question_id = ?",
            listOf<Any?>(questionId),
        )
        conn.update("DELETE FROM answer_option WHERE question_id = ?", listOf<Any?>(questionId))
        options.forEach { option ->
            conn.update(
                """
                INSERT INTO answer_option (question_id, position, option_text, is_correct)
                VALUES (?, ?, ?, ?)
                """.trimIndent(),
                listOf<Any?>(questionId, option.position, option.optionText, if (option.isCorrect) 1 else 0),
            )
        }
    }

    fun listAppliances(): List<ApplianceRefDto> = Database.use { conn ->
        conn.selectList(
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
    }

    fun createAppliance(request: com.energyeffect.shared.dto.ApplianceUpsertRequest): Int =
        Database.use { conn ->
            conn.insertReturningId(
                """
                INSERT INTO appliance (category_id, energy_class_id, code, title, power_watts,
                                       daily_hours, standby_watts, price_rub, lifespan_years,
                                       description)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(),
                listOf<Any?>(
                    request.categoryId,
                    request.energyClassId,
                    request.code,
                    request.title,
                    request.powerWatts,
                    request.dailyHours,
                    request.standbyWatts,
                    request.priceRub,
                    request.lifespanYears,
                    request.description,
                ),
            ).toInt()
        }

    fun updateAppliance(id: Int, request: com.energyeffect.shared.dto.ApplianceUpsertRequest): Boolean =
        Database.use { conn ->
            conn.update(
                """
                UPDATE appliance
                   SET category_id = ?, energy_class_id = ?, code = ?, title = ?,
                       power_watts = ?, daily_hours = ?, standby_watts = ?,
                       price_rub = ?, lifespan_years = ?, description = ?
                 WHERE id = ?
                """.trimIndent(),
                listOf<Any?>(
                    request.categoryId,
                    request.energyClassId,
                    request.code,
                    request.title,
                    request.powerWatts,
                    request.dailyHours,
                    request.standbyWatts,
                    request.priceRub,
                    request.lifespanYears,
                    request.description,
                    id,
                ),
            ) > 0
        }

    fun deleteAppliance(id: Int): Boolean = Database.use { conn ->
        conn.update("DELETE FROM appliance WHERE id = ?", listOf<Any?>(id)) > 0
    }

    fun listActions(): List<SavingActionRefDto> = Database.use { conn ->
        conn.selectList(
            "SELECT id, code, title, action_kind FROM saving_action ORDER BY title",
        ) { rs ->
            SavingActionRefDto(
                id = rs.getInt("id"),
                code = rs.getString("code"),
                title = rs.getString("title"),
                actionKind = rs.getString("action_kind"),
            )
        }
    }

    fun createAction(request: SavingActionUpsertRequest): Int = Database.use { conn ->
        conn.insertReturningId(
            """
            INSERT INTO saving_action (code, action_kind, title, description,
                                       comfort_cost, cost_rub, payback_note)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """.trimIndent(),
            listOf<Any?>(
                request.code,
                request.actionKind,
                request.title,
                request.description,
                request.comfortCost,
                request.costRub,
                request.paybackNote,
            ),
        ).toInt()
    }

    fun updateAction(id: Int, request: SavingActionUpsertRequest): Boolean = Database.use { conn ->
        conn.update(
            """
            UPDATE saving_action
               SET code = ?, action_kind = ?, title = ?, description = ?,
                   comfort_cost = ?, cost_rub = ?, payback_note = ?
             WHERE id = ?
            """.trimIndent(),
            listOf<Any?>(
                request.code,
                request.actionKind,
                request.title,
                request.description,
                request.comfortCost,
                request.costRub,
                request.paybackNote,
                id,
            ),
        ) > 0
    }

    fun deleteAction(id: Int): Boolean = Database.use { conn ->
        conn.update("DELETE FROM saving_action WHERE id = ?", listOf<Any?>(id)) > 0
    }

    fun listAchievements(): List<AchievementDto> = StatsRepository.achievements(0)

    fun createAchievement(request: com.energyeffect.shared.dto.AchievementUpsertRequest): Int =
        Database.use { conn ->
            conn.insertReturningId(
                """
                INSERT INTO achievement (code, title, description, icon, criterion,
                                         threshold, reward_coins, reward_xp, sort_order)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(),
                listOf<Any?>(
                    request.code,
                    request.title,
                    request.description,
                    request.icon,
                    request.criterion,
                    request.threshold,
                    request.rewardCoins,
                    request.rewardXp,
                    request.sortOrder,
                ),
            ).toInt()
        }

    fun updateAchievement(
        id: Int,
        request: com.energyeffect.shared.dto.AchievementUpsertRequest,
    ): Boolean = Database.use { conn ->
        conn.update(
            """
            UPDATE achievement
               SET code = ?, title = ?, description = ?, icon = ?, criterion = ?,
                   threshold = ?, reward_coins = ?, reward_xp = ?, sort_order = ?
             WHERE id = ?
            """.trimIndent(),
            listOf<Any?>(
                request.code,
                request.title,
                request.description,
                request.icon,
                request.criterion,
                request.threshold,
                request.rewardCoins,
                request.rewardXp,
                request.sortOrder,
                id,
            ),
        ) > 0
    }

    fun deleteAchievement(id: Int): Boolean = Database.use { conn ->
        conn.update("DELETE FROM achievement WHERE id = ?", listOf<Any?>(id)) > 0
    }

    /** Вопросы со всеми вариантами — источник для импорта. */
    fun exportQuestions(): List<ExportQuestionDto> = Database.use { conn ->
        val questions = conn.selectList(
            """
            SELECT q.id, q.question_text, q.question_type, q.explanation, q.source_ref,
                   q.numeric_answer, q.numeric_tolerance, q.is_published,
                   t.code AS topic_code, t.title AS topic_title, tc.title AS category_title,
                   d.level_no, d.title AS difficulty_title
              FROM question q
              JOIN topic t            ON t.id  = q.topic_id
              JOIN topic_category tc  ON tc.id = t.topic_category_id
              JOIN difficulty_level d ON d.id  = q.difficulty_level_id
             ORDER BY q.id
            """.trimIndent(),
        ) { rs ->
            ExportQuestionDto(
                id = rs.getInt("id"),
                topicCode = rs.getString("topic_code"),
                topicTitle = rs.getString("topic_title"),
                categoryTitle = rs.getString("category_title"),
                difficultyLevelNo = rs.getInt("level_no"),
                difficultyTitle = rs.getString("difficulty_title"),
                questionType = rs.getString("question_type"),
                questionText = rs.getString("question_text"),
                explanation = rs.getString("explanation"),
                sourceRef = rs.getString("source_ref"),
                numericAnswer = rs.getDouble("numeric_answer").takeIf { !rs.wasNull() },
                numericTolerance = rs.getDouble("numeric_tolerance").takeIf { !rs.wasNull() },
                isPublished = rs.getBoolean("is_published"),
                options = emptyList(),
            )
        }

        val options = conn.selectList(
            "SELECT question_id, position, option_text, is_correct FROM answer_option ORDER BY question_id, position",
        ) { rs ->
            rs.getInt("question_id") to ExportOptionDto(
                position = rs.getInt("position"),
                optionText = rs.getString("option_text"),
                isCorrect = rs.getBoolean("is_correct"),
            )
        }.groupBy({ it.first }, { it.second })

        questions.map { it.copy(options = options[it.id].orEmpty()) }
    }

    fun exportPlayers(): List<ExportPlayerDto> = Database.use { conn ->
        conn.selectList(
            """
            SELECT p.id, p.username, p.display_name, r.code AS role_code,
                   p.level_no, p.xp, p.coins, p.created_at, p.last_seen_at,
                   COALESCE(ps.total_answers, 0)        AS total_answers,
                   COALESCE(ps.correct_answers, 0)      AS correct_answers,
                   COALESCE(ps.accuracy_pct, 0)         AS accuracy_pct,
                   COALESCE(ps.finished_sessions, 0)    AS finished_sessions,
                   COALESCE(ps.achievements_unlocked, 0) AS achievements_unlocked,
                   COALESCE(ps.kwh_saved, 0)            AS kwh_saved
              FROM player p
              JOIN role r ON r.id = p.role_id
              LEFT JOIN v_player_stats ps ON ps.player_id = p.id
             ORDER BY p.id
            """.trimIndent(),
        ) { rs ->
            ExportPlayerDto(
                id = rs.getLong("id"),
                username = rs.getString("username"),
                displayName = rs.getString("display_name"),
                roleCode = rs.getString("role_code"),
                levelNo = rs.getInt("level_no"),
                xp = rs.getInt("xp"),
                coins = rs.getInt("coins"),
                totalAnswers = rs.getInt("total_answers"),
                correctAnswers = rs.getInt("correct_answers"),
                accuracyPct = rs.getDouble("accuracy_pct"),
                finishedSessions = rs.getInt("finished_sessions"),
                achievementsUnlocked = rs.getInt("achievements_unlocked"),
                kwhSaved = rs.getDouble("kwh_saved"),
                createdAt = rs.getString("created_at"),
                lastSeenAt = rs.getString("last_seen_at"),
            )
        }
    }

    /** Тема и сложность задаются кодами: id на другой базе не совпадут. */
    fun importQuestions(
        request: ImportQuestionsRequest,
        changedBy: String,
    ): ImportResultDto = Database.use { conn ->
        conn.setAuditUser(changedBy)
        conn.autoCommit = false
        val errors = ArrayList<String>()
        var questions = 0
        var options = 0
        try {
            request.questions.forEachIndexed { index, item ->
                try {
                    val topicId = resolveTopicId(conn, item)
                    val difficultyId = resolveDifficultyId(conn, item.difficultyLevelNo)
                    val questionId = conn.insertReturningId(
                        """
                        INSERT INTO question (topic_id, difficulty_level_id, question_type,
                                              question_text, explanation, source_ref,
                                              numeric_answer, numeric_tolerance, is_published)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """.trimIndent(),
                        listOf<Any?>(
                            topicId,
                            difficultyId,
                            item.questionType,
                            item.questionText,
                            item.explanation,
                            item.sourceRef,
                            item.numericAnswer,
                            item.numericTolerance,
                            if (item.isPublished) 1 else 0,
                        ),
                    ).toInt()

                    replaceOptions(
                        conn,
                        questionId,
                        item.options.map {
                            com.energyeffect.shared.dto.AnswerOptionUpsertRequest(
                                position = it.position,
                                optionText = it.optionText,
                                isCorrect = it.isCorrect,
                            )
                        },
                    )
                    questions++
                    options += item.options.size
                } catch (e: Exception) {
                    errors += "Вопрос №${index + 1}: ${e.message}"
                }
            }
            conn.commit()
        } catch (e: Exception) {
            conn.rollback()
            throw e
        } finally {
            conn.autoCommit = true
        }
        ImportResultDto(questions = questions, options = options, errors = errors)
    }

    private fun resolveTopicId(conn: Connection, item: ImportQuestionDto): Int {
        val id = conn.selectList(
            "SELECT id FROM topic WHERE code = ?",
            listOf<Any?>(item.topicCode),
        ) { it.getInt("id") }.firstOrNull()
        return id ?: error("тема с кодом '${item.topicCode}' не найдена")
    }

    private fun resolveDifficultyId(conn: Connection, levelNo: Int): Int {
        val id = conn.selectList(
            "SELECT id FROM difficulty_level WHERE level_no = ?",
            listOf<Any?>(levelNo),
        ) { it.getInt("id") }.firstOrNull()
        return id ?: error("уровень сложности $levelNo не найден")
    }

    /** CSV: code,title,category_code,power_watts,daily_hours,standby_watts,price_byn,lifespan_years. */
    fun importAppliancesCsv(csvText: String, changedBy: String): ImportResultDto =
        Database.use { conn ->
            conn.setAuditUser(changedBy)
            conn.autoCommit = false
            val errors = ArrayList<String>()
            var imported = 0
            try {
                csvText.lines().drop(1).forEachIndexed { index, line ->
                    if (line.isBlank()) return@forEachIndexed
                    try {
                        val cols = line.split(',').map { it.trim() }
                        if (cols.size < 6) {
                            errors += "Строка ${index + 2}: слишком мало колонок"
                            return@forEachIndexed
                        }
                        val code = cols[0]
                        val title = cols[1]
                        val categoryCode = cols[2]
                        val powerWatts = cols[3].toDouble()
                        val dailyHours = cols[4].toDouble()
                        val standbyWatts = if (cols.size > 5 && cols[5].isNotBlank()) cols[5].toDouble() else 0.0
                        val priceByn = if (cols.size > 6 && cols[6].isNotBlank()) cols[6].toDouble().let { BigDecimal(it) } else null
                        val lifespanYears = if (cols.size > 7 && cols[7].isNotBlank()) cols[7].toInt() else null

                        val categoryId = conn.selectList(
                            "SELECT id FROM appliance_category WHERE code = ?",
                            listOf<Any?>(categoryCode),
                        ) { it.getInt("id") }.firstOrNull()
                            ?: error("категория с кодом '$categoryCode' не найдена")

                        conn.insertReturningId(
                            """
                            INSERT INTO appliance (category_id, code, title, power_watts,
                                                   daily_hours, standby_watts, price_rub, lifespan_years)
                            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                            """.trimIndent(),
                            listOf<Any?>(categoryId, code, title, powerWatts, dailyHours,
                                standbyWatts, priceByn, lifespanYears),
                        )
                        imported++
                    } catch (e: Exception) {
                        errors += "Строка ${index + 2}: ${e.message}"
                    }
                }
                conn.commit()
                ImportResultDto(appliances = imported, errors = errors)
            } catch (e: Exception) {
                conn.rollback()
                throw e
            } finally {
                conn.autoCommit = true
            }
        }
}

@Serializable
data class TeacherReportDto(
    val totalStudents: Int = 0,
    val totalAnswers: Int = 0,
    val totalCorrect: Int = 0,
    val avgAccuracyPct: Double = 0.0,
    val totalSessions: Int = 0,
    val totalKwhSaved: Double = 0.0,
    val weakStudents: Int = 0,
)

private fun ResultSet.toAdminQuestion(options: List<AdminOptionDto>) = AdminQuestionDto(
    id = getInt("question_id"),
    topicId = getInt("topic_id"),
    topicTitle = getString("topic_title"),
    categoryTitle = getString("topic_category_title"),
    difficultyId = getInt("difficulty_id"),
    difficultyLevel = getInt("difficulty_no"),
    questionType = getString("question_type"),
    questionText = getString("question_text"),
    explanation = getString("explanation"),
    sourceRef = getString("source_ref"),
    numericAnswer = getDouble("numeric_answer").takeIf { !wasNull() },
    numericTolerance = getDouble("numeric_tolerance").takeIf { !wasNull() },
    isPublished = getBoolean("is_published"),
    tagCodes = getString("tag_codes"),
    options = options,
)
