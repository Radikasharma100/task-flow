package com.taskflow.controller

import com.taskflow.domain.TaskPriority
import com.taskflow.domain.TaskStatus
import com.taskflow.dto.PageResponse
import com.taskflow.dto.ProjectRequest
import com.taskflow.dto.ProjectResponse
import com.taskflow.dto.ProjectSummaryResponse
import com.taskflow.dto.TaskCreateRequest
import com.taskflow.dto.TaskResponse
import com.taskflow.query.TaskFilter
import com.taskflow.security.AuthenticatedUser
import com.taskflow.service.ProjectService
import com.taskflow.service.TaskService
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/projects")
class ProjectController(
    private val projectService: ProjectService,
    private val taskService: TaskService,
) {

    @GetMapping
    fun list(@AuthenticationPrincipal user: AuthenticatedUser): List<ProjectResponse> =
        projectService.listProjects(user.id)

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @Valid @RequestBody request: ProjectRequest,
    ): ProjectResponse = projectService.createProject(user.id, request)

    /**
     * Lists a project's tasks.
     * Filters: `status`, `priority`, `assigneeId`. Sorting: `sort` = dueDate | priority, `direction` = asc | desc.
     * Pagination: `page` (0-based), `size` (1..100).
     */
    @GetMapping("/{id}/tasks")
    fun listTasks(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @PathVariable id: Long,
        @RequestParam(required = false) status: TaskStatus?,
        @RequestParam(required = false) priority: TaskPriority?,
        @RequestParam(required = false) assigneeId: Long?,
        @RequestParam(required = false) sort: String?,
        @RequestParam(required = false) direction: String?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int,
    ): PageResponse<TaskResponse> =
        taskService.listTasks(user.id, id, TaskFilter(status, priority, assigneeId), sort, direction, page, size)

    @PostMapping("/{id}/tasks")
    @ResponseStatus(HttpStatus.CREATED)
    fun createTask(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @PathVariable id: Long,
        @Valid @RequestBody request: TaskCreateRequest,
    ): TaskResponse = taskService.createTask(user.id, id, request)

    @GetMapping("/{id}/summary")
    fun summary(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @PathVariable id: Long,
    ): ProjectSummaryResponse = projectService.getSummary(user.id, id)
}
