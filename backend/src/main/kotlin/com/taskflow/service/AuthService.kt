package com.taskflow.service

import com.taskflow.domain.User
import com.taskflow.dto.AuthResponse
import com.taskflow.dto.FieldErrorDetail
import com.taskflow.dto.LoginRequest
import com.taskflow.dto.RegisterRequest
import com.taskflow.dto.UserResponse
import com.taskflow.exception.ConflictException
import com.taskflow.exception.InvalidCredentialsException
import com.taskflow.mapper.DtoFactory
import com.taskflow.repository.UserRepository
import com.taskflow.security.JwtService
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

@Service
class AuthService(
    private val userRepository: UserRepository,
    private val passwordEncoder: PasswordEncoder,
    private val jwtService: JwtService,
    private val dtoFactory: DtoFactory,
    private val clock: Clock,
) {

    @Transactional
    fun register(request: RegisterRequest): UserResponse {
        val email = normalizeEmail(request.email!!)
        if (userRepository.existsByEmail(email)) {
            throw ConflictException(
                "Email is already registered",
                listOf(FieldErrorDetail("email", "Email is already registered")),
            )
        }
        val user = userRepository.save(
            User(
                name = request.name!!.trim(),
                email = email,
                password = passwordEncoder.encode(request.password!!),
                createdAt = clock.instant(),
            ),
        )
        return dtoFactory.userResponse(user)
    }

    @Transactional(readOnly = true)
    fun login(request: LoginRequest): AuthResponse {
        val user = userRepository.findByEmail(normalizeEmail(request.email!!))
            ?: throw InvalidCredentialsException()
        if (!passwordEncoder.matches(request.password!!, user.password)) {
            throw InvalidCredentialsException()
        }
        val token = jwtService.issue(requireNotNull(user.id), user.email)
        return AuthResponse(
            token = token.value,
            tokenType = "Bearer",
            expiresAt = token.expiresAt,
            user = dtoFactory.userResponse(user),
        )
    }

    companion object {
        fun normalizeEmail(email: String): String = email.trim().lowercase()
    }
}
