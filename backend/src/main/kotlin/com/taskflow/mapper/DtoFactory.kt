package com.taskflow.mapper

import com.taskflow.domain.Project
import com.taskflow.domain.Task
import com.taskflow.domain.User
import com.taskflow.dto.ProjectResponse
import com.taskflow.dto.TaskResponse
import com.taskflow.dto.UserResponse
import com.taskflow.dto.UserSummary
import org.springframework.stereotype.Component
import java.time.Clock
import java.time.LocalDate

/**
 * Factory pattern: the one place that knows how to turn JPA entities into API DTOs,
 * so entities never leak out of the service layer and mapping rules (e.g. the derived
 * `overdue` flag) live in a single spot.
 */
@Component
class DtoFactory(private val clock: Clock) {

    fun userResponse(user: User): UserResponse =
        UserResponse(
            id = requireNotNull(user.id),
            name = user.name,
            email = user.email,
            createdAt = user.createdAt,
        )

    fun userSummary(user: User): UserSummary =
        UserSummary(id = requireNotNull(user.id), name = user.name, email = user.email)

    fun projectResponse(project: Project): ProjectResponse =
        ProjectResponse(
            id = requireNotNull(project.id),
            name = project.name,
            description = project.description,
            owner = userSummary(project.owner),
            createdAt = project.createdAt,
        )

    fun taskResponse(task: Task): TaskResponse =
        TaskResponse(
            id = requireNotNull(task.id),
            title = task.title,
            description = task.description,
            status = task.status,
            priority = task.priority,
            dueDate = task.dueDate,
            overdue = task.isOverdue(LocalDate.now(clock)),
            assignee = task.assignee?.let(::userSummary),
            projectId = requireNotNull(task.project.id),
            createdAt = task.createdAt,
            updatedAt = task.updatedAt,
        )
}
