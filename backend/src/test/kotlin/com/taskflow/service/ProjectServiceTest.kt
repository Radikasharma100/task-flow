package com.taskflow.service

import com.taskflow.TestFixtures
import com.taskflow.domain.Project
import com.taskflow.domain.TaskStatus
import com.taskflow.dto.ProjectRequest
import com.taskflow.exception.ForbiddenException
import com.taskflow.exception.ResourceNotFoundException
import com.taskflow.mapper.DtoFactory
import com.taskflow.repository.ProjectRepository
import com.taskflow.repository.StatusCount
import com.taskflow.repository.TaskRepository
import com.taskflow.repository.UserRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.util.Optional

class ProjectServiceTest {
    private val projectRepository = mockk<ProjectRepository>()
    private val userRepository = mockk<UserRepository>()
    private val taskRepository = mockk<TaskRepository>()
    private lateinit var service: ProjectService

    private val owner = TestFixtures.user(id = 1L)
    private val stranger = TestFixtures.user(id = 2L, email = "stranger@example.com")

    @BeforeEach
    fun setUp() {
        service = ProjectService(projectRepository, userRepository, taskRepository, DtoFactory(TestFixtures.clock), TestFixtures.clock)
    }

    @Test
    fun `listProjects returns only the caller's projects`() {
        every { projectRepository.findAllByOwnerIdOrderByCreatedAtDesc(1L) } returns
            listOf(TestFixtures.project(id = 11L, owner = owner), TestFixtures.project(id = 12L, owner = owner))

        val result = service.listProjects(1L)

        assertEquals(listOf(11L, 12L), result.map { it.id })
        assertEquals(1L, result.first().owner.id)
    }

    @Test
    fun `createProject trims input and sets the caller as owner`() {
        val saved = slot<Project>()
        every { userRepository.findById(1L) } returns Optional.of(owner)
        every { projectRepository.save(capture(saved)) } answers { saved.captured.apply { id = 20L } }

        val result = service.createProject(1L, ProjectRequest("  Launch  ", "   "))

        assertEquals(20L, result.id)
        assertEquals("Launch", result.name)
        assertNull(result.description)
        assertEquals(owner, saved.captured.owner)
    }

    @Test
    fun `requireOwnedProject rejects another user's project`() {
        every { projectRepository.findById(10L) } returns Optional.of(TestFixtures.project(id = 10L, owner = stranger))

        assertThrows<ForbiddenException> { service.requireOwnedProject(1L, 10L) }
    }

    @Test
    fun `requireOwnedProject reports a missing project`() {
        every { projectRepository.findById(99L) } returns Optional.empty()

        assertThrows<ResourceNotFoundException> { service.requireOwnedProject(1L, 99L) }
    }

    @Test
    fun `getSummary counts tasks per status, fills missing statuses with zero and counts overdue`() {
        every { projectRepository.findById(10L) } returns Optional.of(TestFixtures.project(id = 10L, owner = owner))
        every { taskRepository.countByStatus(10L) } returns listOf(statusCount(TaskStatus.TODO, 3), statusCount(TaskStatus.DONE, 2))
        every { taskRepository.countByProjectIdAndDueDateBeforeAndStatusNot(10L, TestFixtures.TODAY, TaskStatus.DONE) } returns 1

        val summary = service.getSummary(1L, 10L)

        assertEquals(mapOf(TaskStatus.TODO to 3L, TaskStatus.IN_PROGRESS to 0L, TaskStatus.DONE to 2L), summary.byStatus)
        assertEquals(5L, summary.total)
        assertEquals(1L, summary.overdue)
    }

    private fun statusCount(taskStatus: TaskStatus, total: Long) = object : StatusCount {
        override val status = taskStatus
        override val total = total
    }
}
