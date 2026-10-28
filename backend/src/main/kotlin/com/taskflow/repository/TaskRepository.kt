package com.taskflow.repository

import com.taskflow.domain.Task
import com.taskflow.domain.TaskStatus
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.domain.Specification
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.JpaSpecificationExecutor
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.LocalDate

interface StatusCount {
    val status: TaskStatus
    val count: Long
}

interface TaskRepository : JpaRepository<Task, Long>, JpaSpecificationExecutor<Task> {
    /** Loads the assignee eagerly to avoid N+1 queries when mapping a page of tasks to DTOs. */
    @EntityGraph(attributePaths = ["assignee"])
    override fun findAll(spec: Specification<Task>?, pageable: Pageable): Page<Task>

    @Query("select t.status as status, count(t) as count from Task t where t.project.id = :projectId group by t.status")
    fun countByStatus(@Param("projectId") projectId: Long): List<StatusCount>

    fun countByProjectIdAndDueDateBeforeAndStatusNot(projectId: Long, date: LocalDate, status: TaskStatus): Long

}
