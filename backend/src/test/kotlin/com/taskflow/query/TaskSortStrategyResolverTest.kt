package com.taskflow.query

import com.taskflow.exception.BadRequestException
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class TaskSortStrategyResolverTest {
    private val resolver = TaskSortStrategyResolver(listOf(DueDateSortStrategy(), PrioritySortStrategy()))

    @Test
    fun `resolves strategies by key and defaults to due date`() {
        assertInstanceOf(DueDateSortStrategy::class.java, resolver.resolve("dueDate"))
        assertInstanceOf(PrioritySortStrategy::class.java, resolver.resolve("priority"))
        assertInstanceOf(DueDateSortStrategy::class.java, resolver.resolve(null))
        assertInstanceOf(DueDateSortStrategy::class.java, resolver.resolve(" "))
    }

    @Test
    fun `rejects unknown keys`() {
        assertThrows<BadRequestException> { resolver.resolve("title") }
    }
}
