package com.taskflow.repository

import com.taskflow.domain.Project
import org.springframework.data.jpa.repository.JpaRepository

interface ProjectRepository : JpaRepository<Project, Long> {
    fun findAllByOwnerIdOrderByCreatedAtDesc(ownerId: Long): List<Project>
}
