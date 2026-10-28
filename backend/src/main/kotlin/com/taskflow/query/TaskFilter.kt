package com.taskflow.query

import com.taskflow.domain.TaskPriority
import com.taskflow.domain.TaskStatus

/** Optional filters accepted by GET /api/projects/{id}/tasks. */
data class TaskFilter(
    val status: TaskStatus? = null,
    val priority: TaskPriority? = null,
    val assigneeId: Long? = null,
)
