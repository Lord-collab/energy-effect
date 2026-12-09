package com.energyeffect.shared.dto

import kotlinx.serialization.Serializable

/** LEVEL_UP и ACHIEVEMENT приходят от триггеров, REVIEW_DUE — от сервера. */
@Serializable
data class NotificationDto(
    val id: Long,
    val kind: String,
    val title: String,
    val body: String? = null,
    val relatedId: Long? = null,
    val isRead: Boolean = false,
    val createdAt: String? = null,
    val ageDays: Int = 0,
)

@Serializable
data class NotificationsResponse(
    val notifications: List<NotificationDto> = emptyList(),
    val unreadCount: Int = 0,
)

@Serializable
data class UnreadCountDto(
    val unreadCount: Int = 0,
)
