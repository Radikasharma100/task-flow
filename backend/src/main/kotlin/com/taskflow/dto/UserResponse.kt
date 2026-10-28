package com.taskflow.dto

import java.time.Instant

data class UserResponse(
    val id: Long,
    val name: String,
    val email: String,
    val createdAt: Instant,
)

/** Compact user view embedded in other responses (e.g. a task's assignee). */
data class UserSummary(
    val id: Long,
    val name: String,
    val email: String,
)
