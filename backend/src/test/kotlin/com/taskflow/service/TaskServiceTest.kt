package com.taskflow.service

import com.taskflow.TestFixtures
import com.taskflow.domain.Task
import com.taskflow.domain.TaskPriority
import com.taskflow.domain.TaskStatus
import com.taskflow.dto.TaskCreateRequest
import com.taskflow.dto.TaskStatusRequest
import com.taskflow.dto.TaskUpdateRequest
import com.taskflow.exception.BadRequestException
import com.taskflow.exception.ForbiddenException
import com.taskflow.exception.ResourceNotFoundException
import com.taskflow.mapper.DtoFactory
import com.taskflow.query.DueDateSortStrategy
import com.taskflow.query.PrioritySortStrategy
import com.taskflow.query.TaskFilter
import com.taskflow.query.TaskSortStrategyResolver
import com.taskflow.repository.TaskRepository
import com.taskflow.repository.UserRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.domain.Specification
import java.util.Optional

class TaskServiceTest {
    private val taskRepository = mockk<TaskRepository>()
    private val userRepository = mockk<UserRepository>()
    private val projectService = mockk<ProjectService>()
    private lateinit var service: TaskService

    private val owner = TestFixtures.user(id = 1L)
    private val assignee = TestFixtures.user(id = 5L, email = "dev@example.com", name = "Dev")
    private val project = TestFixtures.project(id = 10L, owner = owner)

    @BeforeEach
    fun setUp() {
        service = TaskService(
            taskRepository,
            userRepository,
            projectService,
            TaskSortStrategyResolver(listOf(DueDateSortStrategy(), PrioritySortStrategy())),
            DtoFactory(TestFixtures.clock),
            TestFixtures.clock,
        )
    }

    @Test
    fun `createTask applies defaults and resolves the assignee by email`() {
        val saved = slot<Task>()
        every { projectService.requireOwnedProject(1L, 10L) } returns project
        every { userRepository.findByEmail("dev@example.com") } returns assignee
        every { taskRepository.save(capture(saved)) } answers { saved.captured.apply { id = 101L } }

        val result = service.createTask(
            1L,
            10L,
            TaskCreateRequest(" Write docs ", "", null, null, TestFixtures.TODAY.plusDays(1), "DEV@example.com"),
        )

        assertEquals(101L, result.id)
        assertEquals("Write docs", result.title)
        assertNull(result.description)
        assertEquals(TaskStatus.TODO, result.status)
        assertEquals(TaskPriority.MEDIUM, result.priority)
        assertEquals(5L, result.assignee?.id)
        assertEquals(10L, result.projectId)
        assertFalse(result.overdue)
    }

    @Test
    fun `createTask rejects an unknown assignee email`() {
        every { projectService.requireOwnedProject(1L, 10L) } returns project
        every { userRepository.findByEmail("ghost@example.com") } returns null

        val ex = assertThrows<BadRequestException> {
            service.createTask(1L, 10L, TaskCreateRequest("T", null, null, null, null, "ghost@example.com"))
        }
        assertEquals("assigneeEmail", ex.fieldErrors.single().field)
        verify(exactly = 0) { taskRepository.save(any()) }
    }

    @Test
    fun `createTask is refused on a project the user does not own`() {
        every { projectService.requireOwnedProject(1L, 10L) } throws ForbiddenException("nope")

        assertThrows<ForbiddenException> {
            service.createTask(1L, 10L, TaskCreateRequest("T", null, null, null, null, null))
        }
    }

    @Test
    fun `updateTask replaces all editable fields and clears the assignee when blank`() {
        val task = TestFixtures.task(id = 100L, project = project, assignee = assignee)
        every { taskRepository.findById(100L) } returns Optional.of(task)
        every { taskRepository.save(task) } returns task

        val result = service.updateTask(
            1L,
            100L,
            TaskUpdateRequest("New title", "Details", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, TestFixtures.TODAY.minusDays(1), ""),
        )

        assertEquals("New title", result.title)
        assertEquals("Details", result.description)
        assertEquals(TaskStatus.IN_PROGRESS, result.status)
        assertEquals(TaskPriority.HIGH, result.priority)
        assertNull(result.assignee)
        assertTrue(result.overdue, "a past due date on an unfinished task is overdue")
    }

    @Test
    fun `updateStatus changes only the status`() {
        val task = TestFixtures.task(id = 100L, project = project, priority = TaskPriority.LOW)
        every { taskRepository.findById(100L) } returns Optional.of(task)
        every { taskRepository.save(task) } returns task

        val result = service.updateStatus(1L, 100L, TaskStatusRequest(TaskStatus.DONE))

        assertEquals(TaskStatus.DONE, result.status)
        assertEquals(TaskPriority.LOW, result.priority)
        assertEquals("Task 100", result.title)
    }

    @Test
    fun `done tasks are never overdue`() {
        val task = TestFixtures.task(project = project, status = TaskStatus.DONE, dueDate = TestFixtures.TODAY.minusDays(3))
        every { taskRepository.findById(100L) } returns Optional.of(task)
        every { taskRepository.save(task) } returns task

        assertFalse(service.updateStatus(1L, 100L, TaskStatusRequest(TaskStatus.DONE)).overdue)
    }

    @Test
    fun `changing another user's task is forbidden`() {
        val foreignProject = TestFixtures.project(id = 30L, owner = TestFixtures.user(id = 2L, email = "x@example.com"))
        every { taskRepository.findById(100L) } returns Optional.of(TestFixtures.task(project = foreignProject))

        assertThrows<ForbiddenException> { service.updateStatus(1L, 100L, TaskStatusRequest(TaskStatus.DONE)) }
        assertThrows<ForbiddenException> { service.deleteTask(1L, 100L) }
        verify(exactly = 0) { taskRepository.delete(any<Task>()) }
    }

    @Test
    fun `deleting a missing task reports not found`() {
        every { taskRepository.findById(404L) } returns Optional.empty()

        assertThrows<ResourceNotFoundException> { service.deleteTask(1L, 404L) }
    }

    @Test
    fun `deleteTask removes an owned task`() {
        val task = TestFixtures.task(project = project)
        every { taskRepository.findById(100L) } returns Optional.of(task)
        every { taskRepository.delete(task) } returns Unit

        service.deleteTask(1L, 100L)

        verify { taskRepository.delete(task) }
    }

    @Test
    fun `listTasks pages through the repository and maps to DTOs`() {
        val pageable = slot<Pageable>()
        every { projectService.requireOwnedProject(1L, 10L) } returns project
        every { taskRepository.findAll(any<Specification<Task>>(), capture(pageable)) } answers {
            PageImpl(listOf(TestFixtures.task(id = 1L, project = project)), pageable.captured, 41)
        }

        val result = service.listTasks(1L, 10L, TaskFilter(priority = TaskPriority.HIGH), "priority", "desc", 2, 20)

        assertEquals(2, pageable.captured.pageNumber)
        assertEquals(20, pageable.captured.pageSize)
        assertEquals(41L, result.totalElements)
        assertEquals(3, result.totalPages)
        assertEquals(listOf(1L), result.content.map { it.id })
    }

    @Test
    fun `listTasks validates sort, direction and paging parameters`() {
        every { projectService.requireOwnedProject(1L, 10L) } returns project

        assertEquals("sort", assertThrows<BadRequestException> { service.listTasks(1L, 10L, TaskFilter(), "title", null, 0, 20) }.fieldErrors.single().field)
        assertEquals("direction", assertThrows<BadRequestException> { service.listTasks(1L, 10L, TaskFilter(), null, "up", 0, 20) }.fieldErrors.single().field)
        assertEquals("page", assertThrows<BadRequestException> { service.listTasks(1L, 10L, TaskFilter(), null, null, -1, 20) }.fieldErrors.single().field)
        assertEquals("size", assertThrows<BadRequestException> { service.listTasks(1L, 10L, TaskFilter(), null, null, 0, 101) }.fieldErrors.single().field)
    }
}
