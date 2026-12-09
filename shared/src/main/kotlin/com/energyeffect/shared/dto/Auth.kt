package com.energyeffect.shared.dto

import kotlinx.serialization.Serializable

@Serializable
data class PlayerDto(
    val id: Long,
    val username: String,
    val displayName: String,
    val email: String? = null,
    val isGuest: Boolean = false,
    val xp: Int = 0,
    val coins: Int = 0,
    val jokers: Int = 0,
    val levelNo: Int = 1,
    val role: String = "PLAYER",
)

@Serializable
data class RegisterRequest(
    val username: String,
    val displayName: String,
    val password: String,
    val email: String? = null,
)

@Serializable
data class LoginRequest(
    val username: String,
    val password: String,
)

@Serializable
data class AuthResponse(
    val token: String,
    val expiresInSeconds: Long,
    val player: PlayerDto,
)

@Serializable
data class ErrorResponse(
    val error: String,
    val details: String? = null,
)
