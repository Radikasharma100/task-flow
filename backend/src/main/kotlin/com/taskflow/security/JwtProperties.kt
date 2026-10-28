package com.taskflow.security

import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.validation.annotation.Validated

@Validated
@ConfigurationProperties(prefix = "taskflow.jwt")
data class JwtProperties(
    @field:NotBlank(message = "taskflow.jwt.secret must be set (environment variable JWT_SECRET)")
    val secret: String,

    @field:Min(1)
    val expirationMinutes: Long = 60,
)
