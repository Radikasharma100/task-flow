package com.taskflow.query

import com.taskflow.domain.Task
import com.taskflow.domain.TaskPriority
import jakarta.persistence.criteria.CriteriaBuilder
import jakarta.persistence.criteria.Order
import jakarta.persistence.criteria.Root
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Component

/**
 * Strategy pattern: each implementation knows how to order tasks by one field.
 * New sort options are added by registering another bean — no `when`/`if` chains in the service.
 */
interface TaskSortStrategy {
    /** The value accepted in the `sort` query parameter. */
    val key: String

    fun orders(root: Root<Task>, cb: CriteriaBuilder, direction: Sort.Direction): List<Order>
}

/** Orders by due date; tasks without a due date always come last. */
@Component
class DueDateSortStrategy : TaskSortStrategy {
    override val key = "dueDate"

    override fun orders(root: Root<Task>, cb: CriteriaBuilder, direction: Sort.Direction): List<Order> {
        val dueDate = root.get<java.time.LocalDate>("dueDate")
        val nullsLast = cb.selectCase<Int>().`when`(cb.isNull(dueDate), cb.literal(1)).otherwise(cb.literal(0))
        return listOf(cb.asc(nullsLast), direction.toOrder(cb, dueDate))
    }
}

/** Orders by business priority (LOW < MEDIUM < HIGH) rather than alphabetically. */
@Component
class PrioritySortStrategy : TaskSortStrategy {
    override val key = "priority"

    override fun orders(root: Root<Task>, cb: CriteriaBuilder, direction: Sort.Direction): List<Order> {
        val priority = root.get<TaskPriority>("priority")
        var rank = cb.selectCase<Int>()
        TaskPriority.entries.forEach { rank = rank.`when`(cb.equal(priority, it), cb.literal(it.rank)) }
        return listOf(direction.toOrder(cb, rank.otherwise(cb.literal(0))))
    }
}

private fun Sort.Direction.toOrder(cb: CriteriaBuilder, expression: jakarta.persistence.criteria.Expression<*>): Order =
    if (isAscending) cb.asc(expression) else cb.desc(expression)
