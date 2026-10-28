package com.taskflow.security

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpHeaders
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter

/**
 * Reads `Authorization: Bearer <jwt>`, validates it and populates the SecurityContext.
 * Invalid/expired tokens leave the request unauthenticated; the entry point then answers 401
 * with the reason recorded here.
 */
@Component
class JwtAuthenticationFilter(private val jwtService: JwtService) : OncePerRequestFilter() {

    override fun doFilterInternal(request: HttpServletRequest, response: HttpServletResponse, chain: FilterChain) {
        val header = request.getHeader(HttpHeaders.AUTHORIZATION)
        if (header != null && header.startsWith(BEARER_PREFIX)) {
            when (val result = jwtService.validate(header.removePrefix(BEARER_PREFIX).trim())) {
                is TokenValidation.Valid -> {
                    val authentication = UsernamePasswordAuthenticationToken(result.user, null, emptyList())
                    authentication.details = WebAuthenticationDetailsSource().buildDetails(request)
                    SecurityContextHolder.getContext().authentication = authentication
                }
                TokenValidation.Expired -> request.setAttribute(AUTH_ERROR_ATTRIBUTE, "Token has expired")
                TokenValidation.Invalid -> request.setAttribute(AUTH_ERROR_ATTRIBUTE, "Token is invalid")
            }
        }
        chain.doFilter(request, response)
    }

    companion object {
        const val BEARER_PREFIX = "Bearer "
        const val AUTH_ERROR_ATTRIBUTE = "taskflow.authError"
    }
}
