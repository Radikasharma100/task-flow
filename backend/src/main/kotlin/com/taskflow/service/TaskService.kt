package com.taskflow.service

import com.taskflow.domain.Task
import com.taskflow.domain.TaskPriority
import com.taskflow.domain.TaskStatus
import com.taskflow.domain.User
import com.taskflow.dto.PageResponse
import com.taskflow.dto.TaskCreateRequest
import com.taskflow.dto.TaskResponse
import com.taskflow.dto.TaskStatusRequest
import com.taskflow.dto.TaskUpdateRequest
import com.taskflow.exception.BadRequestException
import com.taskflow.exception.ForbiddenException
import com.taskflow.exception.ResourceNotFoundException
import com.taskflow.mapper.DtoFactory
import com.taskflow.query.TaskFilter
import com.taskflow.query.TaskSortStrategyResolver
import com.taskflow.query.TaskSpecifications
import com.taskflow.repository.TaskRepository
import com.taskflow.repository.UserRepository
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

@Service
class TaskService(
    private val taskRepository: TaskRepository,
    private val userRepository: UserRepository,
    private val projectService: ProjectService,
    private val sortStrategyResolver: TaskSortStrategyResolver,
    private val dtoFactory: DtoFactory,
    private val clock: Clock,
) {

    @Transactional(readOnly = true)
    fun listTasks(
        userId: Long,
        projectId: Long,
        filter: TaskFilter,
        sort: String?,
        direction: String?,
        page: Int,
        size: Int,
    ): PageResponse<TaskResponse> {
        if (page < 0) throw BadRequestException("page", "Page must be 0 or greater")
        if (size !in 1..MAX_PAGE_SIZE) throw BadRequestException("size", "Size must be between 1 and $MAX_PAGE_SIZE")
        projectService.requireOwnedProject(userId, projectId)

        val strategy = sortStrategyResolver.resolve(sort)
        val sortDirection = parseDirection(direction)
        val spec = TaskSpecifications.matching(projectId, filter, strategy, sortDirection)
        val result = taskRepository.findAll(spec, PageRequest.of(page, size))
        return PageResponse.of(result, dtoFactory::taskResponse)
    }

    @Transactional
    fun createTask(userId: Long, projectId: Long, request: TaskCreateRequest): TaskResponse {
        val project = projectService.requireOwnedProject(userId, projectId)
        val now = clock.instant()
        val task = taskRepository.save(
            Task(
                title = request.title!!.trim(),
                description = request.description?.trim()?.ifEmpty { null },
                status = request.status ?: TaskStatus.TODO,
                priority = request.priority ?: TaskPriority.MEDIUM,
                dueDate = request.dueDate,
                assignee = resolveAssignee(request.assigneeEmail),
                project = project,
                createdAt = now,
                updatedAt = now,
            ),
        )
        return dtoFactory.taskResponse(task)
    }

    @Transactional
    fun updateTask(userId: Long, taskId: Long, request: TaskUpdateRequest): TaskResponse {
        val task = requireOwnedTask(userId, taskId)
        task.title = request.title!!.trim()
        task.description = request.description?.trim()?.ifEmpty { null }
        task.status = request.status!!
        task.priority = request.priority!!
        task.dueDate = request.dueDate
        task.assignee = resolveAssignee(request.assigneeEmail)
        task.updatedAt = clock.instant()
        return dtoFactory.taskResponse(taskRepository.save(task))
    }

    @Transactional
    fun updateStatus(userId: Long, taskId: Long, request: TaskStatusRequest): TaskResponse {
        val task = requireOwnedTask(userId, taskId)
        task.status = request.status!!
        task.updatedAt = clock.instant()
        return dtoFactory.taskResponse(taskRepository.save(task))
    }

    @Transactional
    fun deleteTask(userId: Long, taskId: Long) {
        val task = requireOwnedTask(userId, taskId)
        taskRepository.delete(task)
    }

    private fun requireOwnedTask(userId: Long, taskId: Long): Task {
        val task = taskRepository.findById(taskId)
            .orElseThrow { ResourceNotFoundException("Task $taskId not found") }
        if (task.project.owner.id != userId) {
            throw ForbiddenException("You do not have access to task $taskId")
        }
        return task
    }

    private fun resolveAssignee(email: String?): User? {
        val normalized = email?.let(AuthService::normalizeEmail)?.ifEmpty { null } ?: return null
        return userRepository.findByEmail(normalized)
            ?: throw BadRequestException("assigneeEmail", "No registered user with email '$normalized'")
    }

    private fun parseDirection(direction: String?): Sort.Direction {
        if (direction.isNullOrBlank()) return Sort.Direction.ASC
        return Sort.Direction.fromOptionalString(direction).orElseThrow {
            BadRequestException("direction", "Invalid direction '$direction'. Allowed values: asc, desc")
        }
    }

    companion object {
        const val MAX_PAGE_SIZE = 100
    }
}
