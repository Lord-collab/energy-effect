package com.energyeffect.data.repository

import com.energyeffect.data.local.NotificationDao
import com.energyeffect.data.local.NotificationEntity
import com.energyeffect.data.prefs.SessionStore
import com.energyeffect.data.remote.EnergyApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapConcat
import javax.inject.Inject
import javax.inject.Singleton

/** Кэш уведомлений разграничен по playerId: при смене аккаунта список не смешивается. */
@Singleton
class NotificationRepository @Inject constructor(
    private val api: EnergyApi,
    private val dao: NotificationDao,
    private val sessionStore: SessionStore,
) {

    val notifications: Flow<List<NotificationEntity>> =
        sessionStore.session.flatMapConcat { session ->
            val playerId = session?.playerId ?: 0L
            dao.observeNotifications(playerId)
        }

    val unreadCount: Flow<Int> =
        sessionStore.session.flatMapConcat { session ->
            val playerId = session?.playerId ?: 0L
            dao.observeUnreadCount(playerId)
        }

    suspend fun refresh() {
        val playerId = sessionStore.session.first()?.playerId
            ?: return
        // Удаляем кэш прошлого пользователя перед загрузкой нового.
        dao.clear(playerId)
        val items = api.notifications().map {
            NotificationEntity(
                id = it.id,
                playerId = playerId,
                kind = it.kind,
                title = it.title,
                body = it.body,
                relatedId = it.relatedId,
                isRead = it.isRead,
                createdAt = it.createdAt,
                ageDays = it.ageDays,
            )
        }
        dao.insertNotifications(items)
    }

    suspend fun markRead(id: Long) {
        val playerId = sessionStore.session.first()?.playerId
            ?: return
        dao.markRead(id, playerId)
        runCatching { api.markNotificationRead(id) }
    }

    suspend fun markAllRead() {
        val playerId = sessionStore.session.first()?.playerId
            ?: return
        dao.markAllRead(playerId)
        runCatching { api.markAllNotificationsRead() }
    }

    suspend fun clearCurrentPlayer() {
        val playerId = sessionStore.session.first()?.playerId
            ?: return
        dao.clear(playerId)
    }
}
