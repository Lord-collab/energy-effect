package com.energyeffect.data.repository

import com.energyeffect.data.prefs.PlayerSession
import com.energyeffect.data.prefs.SessionStore
import com.energyeffect.data.remote.EnergyApi
import com.energyeffect.data.repository.NotificationRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepository @Inject constructor(
    private val api: EnergyApi,
    private val session: SessionStore,
    private val notifications: NotificationRepository,
) {

    val currentSession: Flow<PlayerSession?> = session.session

    suspend fun login(username: String, password: String): PlayerSession {
        val response = api.login(username.trim(), password)
        return persist(response.token, response.player.id, response.player.username,
            response.player.displayName, response.player.role, response.player.isGuest)
    }

    suspend fun register(
        username: String,
        displayName: String,
        password: String,
        email: String?,
    ): PlayerSession {
        val response = api.register(username.trim(), displayName.trim(), password, email)
        return persist(response.token, response.player.id, response.player.username,
            response.player.displayName, response.player.role, response.player.isGuest)
    }

    suspend fun guest(): PlayerSession {
        val response = api.guest()
        return persist(response.token, response.player.id, response.player.username,
            response.player.displayName, response.player.role, response.player.isGuest)
    }

    suspend fun logout() {
        // Сначала очищаем уведомления текущего игрока, потом сессию.
        runCatching { notifications.clearCurrentPlayer() }
        session.clear()
    }

    private suspend fun persist(
        token: String,
        playerId: Long,
        username: String,
        displayName: String,
        role: String,
        isGuest: Boolean,
    ): PlayerSession {
        session.save(
            token,
            com.energyeffect.shared.dto.PlayerDto(
                id = playerId,
                username = username,
                displayName = displayName,
                role = role,
                isGuest = isGuest,
            ),
        )
        return PlayerSession(token, playerId, username, displayName, role, isGuest)
    }
}
