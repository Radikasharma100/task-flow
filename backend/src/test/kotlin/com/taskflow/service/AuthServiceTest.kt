package com.taskflow.service

import com.taskflow.TestFixtures
import com.taskflow.domain.User
import com.taskflow.dto.LoginRequest
import com.taskflow.dto.RegisterRequest
import com.taskflow.exception.ConflictException
import com.taskflow.exception.InvalidCredentialsException
import com.taskflow.mapper.DtoFactory
import com.taskflow.repository.UserRepository
import com.taskflow.security.IssuedToken
import com.taskflow.security.JwtService
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.security.crypto.password.PasswordEncoder

class AuthServiceTest {
    private val userRepository = mockk<UserRepository>()
    private val passwordEncoder = mockk<PasswordEncoder>()
    private val jwtService = mockk<JwtService>()
    private lateinit var service: AuthService

    @BeforeEach
    fun setUp() {
        service = AuthService(userRepository, passwordEncoder, jwtService, DtoFactory(TestFixtures.clock), TestFixtures.clock)
    }

    @Test
    fun `register normalizes email, hashes password and returns the user`() {
        val saved = slot<User>()
        every { userRepository.existsByEmail("jane@example.com") } returns false
        every { passwordEncoder.encode("secret123") } returns "hashed-secret"
        every { userRepository.save(capture(saved)) } answers { saved.captured.apply { id = 7L } }

        val response = service.register(RegisterRequest(" Jane ", "  Jane@Example.com ", "secret123"))

        assertEquals(7L, response.id)
        assertEquals("Jane", response.name)
        assertEquals("jane@example.com", response.email)
        assertEquals("hashed-secret", saved.captured.password)
        assertNotEquals("secret123", saved.captured.password)
    }

    @Test
    fun `register rejects a duplicate email with a field error`() {
        every { userRepository.existsByEmail("jane@example.com") } returns true

        val ex = assertThrows<ConflictException> {
            service.register(RegisterRequest("Jane", "jane@example.com", "secret123"))
        }

        assertEquals("email", ex.fieldErrors.single().field)
        verify(exactly = 0) { userRepository.save(any()) }
    }

    @Test
    fun `login returns a bearer token for valid credentials`() {
        val user = TestFixtures.user(id = 3L, email = "jane@example.com")
        val expiresAt = TestFixtures.NOW.plusSeconds(3600)
        every { userRepository.findByEmail("jane@example.com") } returns user
        every { passwordEncoder.matches("secret123", "hashed") } returns true
        every { jwtService.issue(3L, "jane@example.com") } returns IssuedToken("jwt-token", expiresAt)

        val response = service.login(LoginRequest("JANE@example.com", "secret123"))

        assertEquals("jwt-token", response.token)
        assertEquals("Bearer", response.tokenType)
        assertEquals(expiresAt, response.expiresAt)
        assertEquals(3L, response.user.id)
    }

    @Test
    fun `login fails for an unknown email`() {
        every { userRepository.findByEmail(any()) } returns null

        assertThrows<InvalidCredentialsException> { service.login(LoginRequest("nobody@example.com", "x")) }
    }

    @Test
    fun `login fails for a wrong password`() {
        every { userRepository.findByEmail(any()) } returns TestFixtures.user()
        every { passwordEncoder.matches(any(), any()) } returns false

        assertThrows<InvalidCredentialsException> { service.login(LoginRequest("owner@example.com", "wrong")) }
        verify(exactly = 0) { jwtService.issue(any(), any()) }
    }
}
