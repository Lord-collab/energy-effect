package com.energyeffect.server.db

import com.energyeffect.shared.dto.NotificationDto

/** LEVEL_UP и ACHIEVEMENT создают триггеры, REVIEW_DUE — сервер из `v_due_for_review`. */
object NotificationRepository {

    fun list(playerId: Long, limit: Int = 50, unreadOnly: Boolean = false): List<NotificationDto> =
        Database.use { conn ->
            val sql = """
                SELECT id, kind, title, body, related_id, is_read, created_at,
                       DATEDIFF(CURDATE(), DATE(created_at)) AS age_days
                  FROM notification
                 WHERE player_id = ?
                   ${if (unreadOnly) "AND is_read = 0" else ""}
                 ORDER BY is_read, created_at DESC, id DESC
                 LIMIT ?
            """.trimIndent()
            conn.selectList(sql, listOf<Any?>(playerId, limit)) { rs ->
                NotificationDto(
                    id = rs.getLong("id"),
                    kind = rs.getString("kind"),
                    title = rs.getString("title"),
                    body = rs.getString("body"),
                    relatedId = rs.getLong("related_id").takeIf { !rs.wasNull() },
                    isRead = rs.getBoolean("is_read"),
                    createdAt = rs.getString("created_at"),
                    ageDays = rs.getInt("age_days"),
                )
            }
        }

    fun unreadCount(playerId: Long): Int = Database.use { conn ->
        conn.selectList(
            "SELECT COUNT(*) FROM v_unread_notifications WHERE player_id = ?",
            listOf<Any?>(playerId),
        ) { it.getInt(1) }.firstOrNull() ?: 0
    }

    fun markRead(playerId: Long, notificationId: Long): Boolean = Database.use { conn ->
        conn.update(
            "UPDATE notification SET is_read = 1, read_at = NOW() WHERE id = ? AND player_id = ? AND is_read = 0",
            listOf<Any?>(notificationId, playerId),
        ) > 0
    }

    fun markAllRead(playerId: Long): Int = Database.use { conn ->
        conn.update(
            "UPDATE notification SET is_read = 1, read_at = NOW() WHERE player_id = ? AND is_read = 0",
            listOf<Any?>(playerId),
        )
    }

    fun ensureReviewReminder(playerId: Long): Int = Database.use { conn ->
        val due = conn.selectList(
            "SELECT COUNT(*) FROM v_due_for_review WHERE player_id = ?",
            listOf<Any?>(playerId),
        ) { it.getInt(1) }.firstOrNull() ?: 0

        if (due == 0) return@use 0

        val exists = conn.selectList(
            """
            SELECT COUNT(*) FROM notification
             WHERE player_id = ? AND kind = 'REVIEW_DUE' AND is_read = 0
            """.trimIndent(),
            listOf<Any?>(playerId),
        ) { it.getInt(1) }.firstOrNull() ?: 0

        if (exists > 0) return@use 0

        conn.update(
            """
            INSERT INTO notification (player_id, kind, title, body, related_id)
            VALUES (?, 'REVIEW_DUE', ?, ?, ?)
            """.trimIndent(),
            listOf<Any?>(
                playerId,
                "Пора повторить материал",
                "Вам доступно к повторению вопросов: $due. Повторение закрепит тему по алгоритму SM-2.",
                due.toLong(),
            ),
        )
        1
    }
}
