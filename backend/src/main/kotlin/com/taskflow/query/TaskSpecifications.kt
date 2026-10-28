package com.taskflow.query

import com.taskflow.domain.Task
import com.taskflow.domain.TaskPriority
import com.taskflow.domain.TaskStatus
import org.springframework.data.domain.Sort
import org.springframework.data.jpa.domain.Specification

/**
 * Composable JPA Specifications for task filtering. Each filter is applied only when its value is present,
 * and [orderedBy] applies the chosen sort [TaskSortStrategy] (skipped for the pagination count query).
 */
object TaskSpecifications {

    fun inProject(projectId: Long): Specification<Task> =
        Specification { root, _, cb -> cb.equal(root.get<Any>("project").get<Long>("id"), projectId) }

    fun hasStatus(status: TaskStatus?): Specification<Task>? =
        status?.let { Specification { root, _, cb -> cb.equal(root.get<TaskStatus>("status"), it) } }

    fun hasPriority(priority: TaskPriority?): Specification<Task>? =
        priority?.let { Specification { root, _, cb -> cb.equal(root.get<TaskPriority>("priority"), it) } }

    fun hasAssignee(assigneeId: Long?): Specification<Task>? =
        assigneeId?.let { Specification { root, _, cb -> cb.equal(root.get<Any>("assignee").get<Long>("id"), it) } }

    fun orderedBy(strategy: TaskSortStrategy, direction: Sort.Direction): Specification<Task> =
        Specification { root, query, cb ->
            val isCountQuery = query?.resultType == java.lang.Long::class.java || query?.resultType == Long::class.javaPrimitiveType
            if (query != null && !isCountQuery) {
                query.orderBy(strategy.orders(root, cb, direction) + cb.asc(root.get<Long>("id")))
            }
            null
        }

    fun matching(projectId: Long, filter: TaskFilter, strategy: TaskSortStrategy, direction: Sort.Direction): Specification<Task> =
        listOfNotNull(
            inProject(projectId),
            hasStatus(filter.status),
            hasPriority(filter.priority),
            hasAssignee(filter.assigneeId),
            orderedBy(strategy, direction),
        ).reduce { acc, spec -> acc.and(spec) }
}
