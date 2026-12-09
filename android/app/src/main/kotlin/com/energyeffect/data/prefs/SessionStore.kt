package com.energyeffect.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.energyeffect.shared.dto.PlayerDto
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import javax.inject.Inject
import javax.inject.Singleton

private val Context.sessionDataStore: DataStore<Preferences> by preferencesDataStore("energy_session")

data class PlayerSession(
    val token: String,
    val playerId: Long,
    val username: String,
    val displayName: String,
    val role: String,
    val isGuest: Boolean = false,
) {
    val isStaff: Boolean get() = role == "TEACHER" || role == "ADMIN"
    val isAdmin: Boolean get() = role == "ADMIN"
}

/** Сессия переживает перезапуск; токен дополнительно кэшируется в памяти. */
@Singleton
class SessionStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var cachedToken: String? = null

    @Volatile
    private var cachedRole: String = "PLAYER"

    @Volatile
    private var cachedIsGuest: Boolean = false

    val session: Flow<PlayerSession?> = context.sessionDataStore.data.map { prefs ->
        val token = prefs[TOKEN] ?: return@map null
        PlayerSession(
            token = token,
            playerId = prefs[PLAYER_ID] ?: 0L,
            username = prefs[USERNAME].orEmpty(),
            displayName = prefs[DISPLAY_NAME].orEmpty(),
            role = prefs[ROLE] ?: "PLAYER",
            isGuest = prefs[IS_GUEST] ?: false,
        )
    }

    init {
        // Поднимаем кэш в памяти, чтобы проверять права без чтения диска.
        scope.launch {
            val prefs = context.sessionDataStore.data.first()
            cachedToken = prefs[TOKEN]
            cachedRole = prefs[ROLE] ?: "PLAYER"
            cachedIsGuest = prefs[IS_GUEST] ?: false
        }
    }

    fun token(): String? {
        cachedToken?.let { return it }
        // Фоллбэк: синхронное чтение из DataStore, если кэш ещё не загружен
        // (например, при создании HttpClient до завершения асинхронного init).
        return runBlocking<String?>(Dispatchers.IO) {
            context.sessionDataStore.data.first()[TOKEN]
        }.also { cachedToken = it }
    }

    fun role(): String = cachedRole

    fun isGuest(): Boolean = cachedIsGuest

    suspend fun save(token: String, player: PlayerDto) {
        cachedToken = token
        cachedRole = player.role
        cachedIsGuest = player.isGuest
        context.sessionDataStore.edit { prefs ->
            prefs[TOKEN] = token
            prefs[PLAYER_ID] = player.id
            prefs[USERNAME] = player.username
            prefs[DISPLAY_NAME] = player.displayName
            prefs[ROLE] = player.role
            prefs[IS_GUEST] = player.isGuest
        }
    }

    suspend fun clear() {
        cachedToken = null
        cachedRole = "PLAYER"
        cachedIsGuest = false
        context.sessionDataStore.edit { it.clear() }
    }

    private companion object {
        val TOKEN = stringPreferencesKey("token")
        val PLAYER_ID = longPreferencesKey("player_id")
        val USERNAME = stringPreferencesKey("username")
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val ROLE = stringPreferencesKey("role")
        val IS_GUEST = booleanPreferencesKey("is_guest")
    }
}
