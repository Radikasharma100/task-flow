package com.taskflow.dto

import com.taskflow.domain.TaskPriority
import com.taskflow.domain.TaskStatus
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.FutureOrPresent
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.time.Instant
import java.time.LocalDate

/** Payload for POST /api/projects/{id}/tasks. */
data class TaskCreateRequest(
    @field:NotBlank(message = "Title is required")
    @field:Size(max = 120, message = "Title must be at most 120 characters")
    val title: String?,

    @field:Size(max = 2000, message = "Description must be at most 2000 characters")
    val description: String?,

    /** Defaults to TODO when omitted. */
    val status: TaskStatus?,

    /** Defaults to MEDIUM when omitted. */
    val priority: TaskPriority?,

    @field:FutureOrPresent(message = "Due date must not be in the past")
    val dueDate: LocalDate?,

    /** Optional; must be the email of a registered user. */
    @field:Email(message = "Assignee email must be a valid email address")
    val assigneeEmail: String?,
)

/** Payload for PUT /api/tasks/{id} — replaces all editable fields. */
data class TaskUpdateRequest(
    @field:NotBlank(message = "Title is required")
    @field:Size(max = 120, message = "Title must be at most 120 characters")
    val title: String?,

    @field:Size(max = 2000, message = "Description must be at most 2000 characters")
    val description: String?,

    @field:NotNull(message = "Status is required")
    val status: TaskStatus?,

    @field:NotNull(message = "Priority is required")
    val priority: TaskPriority?,

    val dueDate: LocalDate?,

    @field:Email(message = "Assignee email must be a valid email address")
    val assigneeEmail: String?,
)

/** Payload for PATCH /api/tasks/{id}/status. */
data class TaskStatusRequest(
    @field:NotNull(message = "Status is required")
    val status: TaskStatus?,
)

data class TaskResponse(
    val id: Long,
    val title: String,
    val description: String?,
    val status: TaskStatus,
    val priority: TaskPriority,
    val dueDate: LocalDate?,
    val overdue: Boolean,
    val assignee: UserSummary?,
    val projectId: Long,
    val createdAt: Instant,
    val updatedAt: Instant,
)
