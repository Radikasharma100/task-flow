package com.taskflow.domain

/** [rank] gives the natural ordering used when sorting by priority (LOW < MEDIUM < HIGH). */
enum class TaskPriority(val rank: Int) {
    LOW(1),
    MEDIUM(2),
    HIGH(3),
}
