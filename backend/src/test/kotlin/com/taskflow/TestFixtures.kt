package com.taskflow

import com.taskflow.domain.Project
import com.taskflow.domain.Task
import com.taskflow.domain.TaskPriority
import com.taskflow.domain.TaskStatus
import com.taskflow.domain.User
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

object TestFixtures {
    val NOW: Instant = Instant.parse("2026-03-10T12:00:00Z")
    val TODAY: LocalDate = LocalDate.of(2026, 3, 10)
    val clock: Clock = Clock.fixed(NOW, ZoneOffset.UTC)

    fun user(id: Long = 1L, email: String = "owner@example.com", name: String = "Owner") =
        User(name = name, email = email, password = "hashed", createdAt = NOW, id = id)

    fun project(id: Long = 10L, owner: User = user()) =
        Project(name = "Project", description = "Desc", owner = owner, createdAt = NOW, id = id)

    fun task(
        id: Long = 100L,
        project: Project = project(),
        status: TaskStatus = TaskStatus.TODO,
        priority: TaskPriority = TaskPriority.MEDIUM,
        dueDate: LocalDate? = null,
        assignee: User? = null,
    ) = Task(
        title = "Task $id",
        description = null,
        status = status,
        priority = priority,
        dueDate = dueDate,
        assignee = assignee,
        project = project,
        createdAt = NOW,
        updatedAt = NOW,
        id = id,
    )
}
