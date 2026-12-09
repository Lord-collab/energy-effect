package com.energyeffect.server.db

import com.energyeffect.shared.dto.AchievementDto
import com.energyeffect.shared.dto.CategoryMasteryDto
import com.energyeffect.shared.dto.DueReviewDto
import com.energyeffect.shared.dto.LeaderboardEntryDto
import com.energyeffect.shared.dto.ProgressDayDto

object StatsRepository {

    fun mastery(playerId: Long): List<CategoryMasteryDto> = Database.use { conn ->
        conn.selectList(
            """
            SELECT topic_category_id, category_code, category_title,
                   answers_total, answers_correct, mastery_pct, category_rank, mastery_grade
              FROM v_category_mastery
             WHERE player_id = ?
             ORDER BY category_rank, topic_category_id
            """.trimIndent(),
            listOf<Any?>(playerId),
        ) { rs ->
            CategoryMasteryDto(
                topicCategoryId = rs.getInt("topic_category_id"),
                categoryCode = rs.getString("category_code"),
                categoryTitle = rs.getString("category_title"),
                answersTotal = rs.getInt("answers_total"),
                answersCorrect = rs.getInt("answers_correct"),
                masteryPct = rs.getDouble("mastery_pct"),
                categoryRank = rs.getInt("category_rank"),
                masteryGrade = rs.getString("mastery_grade"),
            )
        }
    }

    fun leaderboard(limit: Int = 50): List<LeaderboardEntryDto> = Database.use { conn ->
        conn.selectList(
            """
            SELECT rank_no, player_id, username, display_name, level_no, xp, coins,
                   correct_answers, total_answers, sessions_finished, kwh_saved
              FROM v_leaderboard
             ORDER BY rank_no
             LIMIT ?
            """.trimIndent(),
            listOf<Any?>(limit),
        ) { rs ->
            LeaderboardEntryDto(
                rank = rs.getInt("rank_no"),
                playerId = rs.getLong("player_id"),
                username = rs.getString("username"),
                displayName = rs.getString("display_name"),
                levelNo = rs.getInt("level_no"),
                xp = rs.getInt("xp"),
                coins = rs.getInt("coins"),
                correctAnswers = rs.getInt("correct_answers"),
                totalAnswers = rs.getInt("total_answers"),
                sessionsFinished = rs.getInt("sessions_finished"),
                kwhSaved = rs.getDouble("kwh_saved"),
            )
        }
    }

    fun dueForReview(playerId: Long, limit: Int = 20): List<DueReviewDto> = Database.use { conn ->
        conn.selectList(
            """
            SELECT question_id, question_text, category_title, repetitions,
                   wrong_count, ease_factor, next_review_at, days_overdue
              FROM v_due_for_review
             WHERE player_id = ?
             ORDER BY days_overdue DESC, next_review_at
             LIMIT ?
            """.trimIndent(),
            listOf<Any?>(playerId, limit),
        ) { rs ->
            DueReviewDto(
                questionId = rs.getInt("question_id"),
                questionText = rs.getString("question_text"),
                categoryTitle = rs.getString("category_title"),
                repetitions = rs.getInt("repetitions"),
                wrongCount = rs.getInt("wrong_count"),
                easeFactor = rs.getDouble("ease_factor"),
                nextReviewAt = rs.getString("next_review_at"),
                overdueDays = rs.getInt("days_overdue"),
            )
        }
    }

    fun dueCount(playerId: Long): Int = Database.use { conn ->
        conn.selectList(
            "SELECT COUNT(*) FROM v_due_for_review WHERE player_id = ?",
            listOf<Any?>(playerId),
        ) { it.getInt(1) }.firstOrNull() ?: 0
    }

    fun achievements(playerId: Long): List<AchievementDto> = Database.use { conn ->
        conn.selectList(
            """
            SELECT a.id, a.code, a.title, a.description, a.criterion, a.threshold,
                   a.icon, a.reward_coins, a.reward_xp,
                   pa.progress_value, pa.unlocked_at
              FROM achievement a
              LEFT JOIN player_achievement pa
                     ON pa.achievement_id = a.id AND pa.player_id = ?
             ORDER BY a.sort_order, a.id
            """.trimIndent(),
            listOf<Any?>(playerId),
        ) { rs ->
            val unlockedAt = rs.getTimestamp("unlocked_at")
            AchievementDto(
                id = rs.getInt("id"),
                code = rs.getString("code"),
                title = rs.getString("title"),
                description = rs.getString("description"),
                criterion = rs.getString("criterion"),
                threshold = rs.getDouble("threshold").toInt(),
                icon = rs.getString("icon"),
                rewardCoins = rs.getInt("reward_coins"),
                rewardXp = rs.getInt("reward_xp"),
                unlocked = unlockedAt != null,
                progressValue = rs.getDouble("progress_value").toInt(),
                unlockedAt = unlockedAt?.toString(),
            )
        }
    }

    /** Рекурсивный CTE даёт непрерывную шкалу дней — на графике нет разрывов. */
    fun progressDays(playerId: Long, daysBack: Int = 30): List<ProgressDayDto> = Database.use { conn ->
        conn.selectList(
            """
            WITH RECURSIVE days AS (
                SELECT DATE_SUB(CURDATE(), INTERVAL ? DAY) AS day
                UNION ALL
                SELECT DATE_ADD(day, INTERVAL 1 DAY) FROM days WHERE day < CURDATE()
            ),
            answers AS (
                SELECT DATE(pa.answered_at) AS day,
                       COUNT(*)           AS answers,
                       SUM(pa.is_correct) AS correct
                  FROM player_answer pa
                  JOIN game_session gs ON gs.id = pa.session_id
                 WHERE gs.player_id = ?
                 GROUP BY DATE(pa.answered_at)
            ),
            sessions AS (
                SELECT DATE(finished_at) AS day,
                       SUM(xp_earned)    AS xp_earned,
                       COUNT(*)          AS sessions
                  FROM game_session
                 WHERE player_id = ?
                   AND status = 'FINISHED'
                   AND finished_at IS NOT NULL
                 GROUP BY DATE(finished_at)
            )
            SELECT d.day AS day,
                   COALESCE(a.answers, 0)  AS answers,
                   COALESCE(a.correct, 0)  AS correct,
                   COALESCE(s.xp_earned, 0) AS xp_earned,
                   COALESCE(s.sessions, 0)  AS sessions
              FROM days d
              LEFT JOIN answers  a ON a.day = d.day
              LEFT JOIN sessions s ON s.day = d.day
             ORDER BY d.day
            """.trimIndent(),
            listOf<Any?>(daysBack, playerId, playerId),
        ) { rs ->
            val answers = rs.getInt("answers")
            val correct = rs.getInt("correct")
            ProgressDayDto(
                day = rs.getString("day"),
                answers = answers,
                correct = correct,
                xpEarned = rs.getInt("xp_earned"),
                accuracyPct = if (answers == 0) 0.0
                else Math.round(correct * 10000.0 / answers) / 100.0,
                sessions = rs.getInt("sessions"),
            )
        }
    }
}
