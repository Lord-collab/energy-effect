package com.energyeffect.server.security

import com.auth0.jwt.JWT
import com.auth0.jwt.JWTVerifier
import com.auth0.jwt.algorithms.Algorithm
import com.energyeffect.server.config.JwtConfig
import java.util.Date

/** HMAC-SHA256; `sub` — id игрока, `role` — код роли из таблицы `role`. */
class JwtService(private val config: JwtConfig) {

    private val algorithm: Algorithm = Algorithm.HMAC256(config.secret)

    val verifier: JWTVerifier = JWT.require(algorithm)
        .withIssuer(config.issuer)
        .build()

    val realm: String get() = config.realm

    val ttlSeconds: Long get() = config.ttlSeconds

    fun issue(playerId: Long, username: String, role: String = ROLE_PLAYER): String = JWT.create()
        .withIssuer(config.issuer)
        .withSubject(playerId.toString())
        .withClaim("username", username)
        .withClaim("role", role)
        .withIssuedAt(Date())
        .withExpiresAt(Date(System.currentTimeMillis() + config.ttlSeconds * 1000))
        .sign(algorithm)

    companion object {
        const val ROLE_PLAYER = "PLAYER"
        const val ROLE_TEACHER = "TEACHER"
        const val ROLE_ADMIN = "ADMIN"
    }
}
