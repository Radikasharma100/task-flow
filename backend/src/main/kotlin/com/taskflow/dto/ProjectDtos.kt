package com.taskflow.dto

import com.taskflow.domain.TaskStatus
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.time.Instant

data class ProjectRequest(
    @field:NotBlank(message = "Name is required")
    @field:Size(max = 100, message = "Name must be at most 100 characters")
    val name: String?,

    @field:Size(max = 1000, message = "Description must be at most 1000 characters")
    val description: String?,
)

data class ProjectResponse(
    val id: Long,
    val name: String,
    val description: String?,
    val owner: UserSummary,
    val createdAt: Instant,
)

data class ProjectSummaryResponse(
    val projectId: Long,
    val total: Long,
    val byStatus: Map<TaskStatus, Long>,
    val overdue: Long,
)
