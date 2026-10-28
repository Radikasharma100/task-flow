package com.taskflow.security

/** The principal placed in the SecurityContext once a JWT has been validated. */
data class AuthenticatedUser(
    val id: Long,
    val email: String,
)
