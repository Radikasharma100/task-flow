package com.taskflow.security

import com.fasterxml.jackson.databind.ObjectMapper
import com.taskflow.dto.ErrorResponse
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.core.AuthenticationException
import org.springframework.security.web.AuthenticationEntryPoint
import org.springframework.security.web.access.AccessDeniedHandler
import org.springframework.stereotype.Component
import java.time.Instant

/** Writes Spring Security failures using the same [ErrorResponse] shape as the rest of the API. */
@Component
class JsonSecurityErrorHandlers(private val objectMapper: ObjectMapper) : AuthenticationEntryPoint, AccessDeniedHandler {

    override fun commence(request: HttpServletRequest, response: HttpServletResponse, ex: AuthenticationException) {
        val message = request.getAttribute(JwtAuthenticationFilter.AUTH_ERROR_ATTRIBUTE) as? String
            ?: "Authentication is required"
        write(response, request, HttpStatus.UNAUTHORIZED, message)
    }

    override fun handle(request: HttpServletRequest, response: HttpServletResponse, ex: AccessDeniedException) {
        write(response, request, HttpStatus.FORBIDDEN, "Access denied")
    }

    private fun write(response: HttpServletResponse, request: HttpServletRequest, status: HttpStatus, message: String) {
        response.status = status.value()
        response.contentType = MediaType.APPLICATION_JSON_VALUE
        val body = ErrorResponse(
            timestamp = Instant.now(),
            status = status.value(),
            error = status.reasonPhrase,
            message = message,
            path = request.requestURI,
        )
        objectMapper.writeValue(response.outputStream, body)
    }
}
