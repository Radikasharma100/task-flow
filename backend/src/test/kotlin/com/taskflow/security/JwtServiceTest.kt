package com.taskflow.security

import com.taskflow.TestFixtures
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Clock
import java.time.ZoneOffset

class JwtServiceTest {
    private val secret = "dGVzdC1vbmx5LXNlY3JldC1rZXktZm9yLXRhc2tmbG93LWludGVncmF0aW9uLXRlc3Rz"
    private val properties = JwtProperties(secret = secret, expirationMinutes = 30)

    @Test
    fun `issued tokens validate back to the same user`() {
        val service = JwtService(properties, TestFixtures.clock)
        val token = service.issue(42L, "jane@example.com")

        assertEquals(TestFixtures.NOW.plusSeconds(1800), token.expiresAt)
        assertEquals(TokenValidation.Valid(AuthenticatedUser(42L, "jane@example.com")), service.validate(token.value))
    }

    @Test
    fun `tokens are reported as expired after their lifetime`() {
        val token = JwtService(properties, TestFixtures.clock).issue(42L, "jane@example.com").value
        val later = Clock.fixed(TestFixtures.NOW.plusSeconds(31 * 60), ZoneOffset.UTC)

        assertEquals(TokenValidation.Expired, JwtService(properties, later).validate(token))
    }

    @Test
    fun `tampered or foreign tokens are invalid`() {
        val service = JwtService(properties, TestFixtures.clock)
        val token = service.issue(42L, "jane@example.com").value

        assertEquals(TokenValidation.Invalid, service.validate(token.dropLast(2) + "xx"))
        assertEquals(TokenValidation.Invalid, service.validate("not-a-jwt"))
    }

    @Test
    fun `short secrets are rejected at startup`() {
        assertThrows<IllegalArgumentException> { JwtService(JwtProperties(secret = "c2hvcnQ=", expirationMinutes = 5), TestFixtures.clock) }
    }
}
