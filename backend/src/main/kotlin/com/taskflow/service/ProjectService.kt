package com.taskflow.service

import com.taskflow.domain.Project
import com.taskflow.domain.TaskStatus
import com.taskflow.dto.ProjectRequest
import com.taskflow.dto.ProjectResponse
import com.taskflow.dto.ProjectSummaryResponse
import com.taskflow.exception.ForbiddenException
import com.taskflow.exception.ResourceNotFoundException
import com.taskflow.mapper.DtoFactory
import com.taskflow.repository.ProjectRepository
import com.taskflow.repository.TaskRepository
import com.taskflow.repository.UserRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.LocalDate

@Service
class ProjectService(
    private val projectRepository: ProjectRepository,
    private val userRepository: UserRepository,
    private val taskRepository: TaskRepository,
    private val dtoFactory: DtoFactory,
    private val clock: Clock,
) {

    @Transactional(readOnly = true)
    fun listProjects(userId: Long): List<ProjectResponse> =
        projectRepository.findAllByOwnerIdOrderByCreatedAtDesc(userId).map(dtoFactory::projectResponse)

    @Transactional
    fun createProject(userId: Long, request: ProjectRequest): ProjectResponse {
        val owner = userRepository.findById(userId)
            .orElseThrow { ResourceNotFoundException("User not found") }
        val project = projectRepository.save(
            Project(
                name = request.name!!.trim(),
                description = request.description?.trim()?.ifEmpty { null },
                owner = owner,
                createdAt = clock.instant(),
            ),
        )
        return dtoFactory.projectResponse(project)
    }

    @Transactional(readOnly = true)
    fun getSummary(userId: Long, projectId: Long): ProjectSummaryResponse {
        requireOwnedProject(userId, projectId)
        val counts = taskRepository.countByStatus(projectId).associate { it.status to it.total }
        val byStatus = TaskStatus.entries.associateWith { counts[it] ?: 0L }
        val overdue = taskRepository.countByProjectIdAndDueDateBeforeAndStatusNot(
            projectId,
            LocalDate.now(clock),
            TaskStatus.DONE,
        )
        return ProjectSummaryResponse(
            projectId = projectId,
            total = byStatus.values.sum(),
            byStatus = byStatus,
            overdue = overdue,
        )
    }

    /** Loads a project and enforces that only its owner can see or change it. */
    @Transactional(readOnly = true)
    fun requireOwnedProject(userId: Long, projectId: Long): Project {
        val project = projectRepository.findById(projectId)
            .orElseThrow { ResourceNotFoundException("Project $projectId not found") }
        if (project.owner.id != userId) {
            throw ForbiddenException("You do not have access to project $projectId")
        }
        return project
    }
}
