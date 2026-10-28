package com.taskflow.security

import io.jsonwebtoken.ExpiredJwtException
import io.jsonwebtoken.JwtException
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.io.Decoders
import io.jsonwebtoken.security.Keys
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.Date
import javax.crypto.SecretKey

data class IssuedToken(val value: String, val expiresAt: Instant)

sealed interface TokenValidation {
    data class Valid(val user: AuthenticatedUser) : TokenValidation
    data object Expired : TokenValidation
    data object Invalid : TokenValidation
}

@Service
class JwtService(
    private val properties: JwtProperties,
    private val clock: Clock,
) {
    private val key: SecretKey = buildKey(properties.secret)

    fun issue(userId: Long, email: String): IssuedToken {
        val now = clock.instant()
        val expiresAt = now.plus(Duration.ofMinutes(properties.expirationMinutes))
        val token = Jwts.builder()
            .subject(userId.toString())
            .claim(EMAIL_CLAIM, email)
            .issuedAt(Date.from(now))
            .expiration(Date.from(expiresAt))
            .signWith(key)
            .compact()
        return IssuedToken(token, expiresAt)
    }

    fun validate(token: String): TokenValidation =
        try {
            val claims = Jwts.parser()
                .verifyWith(key)
                .clock { Date.from(clock.instant()) }
                .build()
                .parseSignedClaims(token)
                .payload
            val id = claims.subject?.toLongOrNull()
            val email = claims.get(EMAIL_CLAIM, String::class.java)
            if (id == null || email == null) TokenValidation.Invalid else TokenValidation.Valid(AuthenticatedUser(id, email))
        } catch (ex: ExpiredJwtException) {
            TokenValidation.Expired
        } catch (ex: JwtException) {
            TokenValidation.Invalid
        } catch (ex: IllegalArgumentException) {
            TokenValidation.Invalid
        }

    private fun buildKey(secret: String): SecretKey {
        val bytes = try {
            Decoders.BASE64.decode(secret)
        } catch (ex: RuntimeException) {
            secret.toByteArray()
        }
        require(bytes.size >= 32) { "taskflow.jwt.secret (JWT_SECRET) must be at least 256 bits (32 bytes)" }
        return Keys.hmacShaKeyFor(bytes)
    }

    companion object {
        private const val EMAIL_CLAIM = "email"
    }
}
