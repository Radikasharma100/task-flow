package com.taskflow.query

import com.taskflow.exception.BadRequestException
import org.springframework.stereotype.Component

/** Picks the [TaskSortStrategy] matching the `sort` query parameter. */
@Component
class TaskSortStrategyResolver(strategies: List<TaskSortStrategy>) {
    private val byKey: Map<String, TaskSortStrategy> = strategies.associateBy { it.key }

    val defaultKey: String = "dueDate"

    fun resolve(key: String?): TaskSortStrategy {
        val effective = key?.takeIf { it.isNotBlank() } ?: defaultKey
        return byKey[effective]
            ?: throw BadRequestException("sort", "Invalid sort '$effective'. Allowed values: ${byKey.keys.sorted().joinToString(", ")}")
    }
}
