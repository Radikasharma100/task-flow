package com.taskflow.seed

import com.taskflow.domain.Project
import com.taskflow.domain.Task
import com.taskflow.domain.TaskPriority
import com.taskflow.domain.TaskStatus
import com.taskflow.domain.User
import com.taskflow.repository.ProjectRepository
import com.taskflow.repository.TaskRepository
import com.taskflow.repository.UserRepository
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.LocalDate

/** Creates a sample user with a project and tasks so the app can be explored right away. */
@Component
@ConditionalOnProperty(prefix = "taskflow.seed", name = ["enabled"], havingValue = "true")
class SeedDataLoader(
    private val userRepository: UserRepository,
    private val projectRepository: ProjectRepository,
    private val taskRepository: TaskRepository,
    private val passwordEncoder: PasswordEncoder,
    private val clock: Clock,
    @Value("\${taskflow.seed.email}") private val email: String,
    @Value("\${taskflow.seed.password}") private val password: String,
) : ApplicationRunner {
    private val log = LoggerFactory.getLogger(javaClass)

    @Transactional
    override fun run(args: ApplicationArguments) {
        if (userRepository.existsByEmail(email)) return

        val demo = userRepository.save(User(name = "Demo User", email = email, password = passwordEncoder.encode(password)))
        val teammate = userRepository.save(
            User(name = "Alex Teammate", email = "alex@taskflow.dev", password = passwordEncoder.encode(password)),
        )
        val project = projectRepository.save(
            Project(name = "Website Relaunch", description = "Redesign and relaunch the marketing website.", owner = demo),
        )
        projectRepository.save(Project(name = "Mobile App", description = "Planning for the first mobile release.", owner = demo))

        val today = LocalDate.now(clock)
        listOf(
            Task("Write project brief", "Goals, audience and scope.", TaskStatus.DONE, TaskPriority.HIGH, today.minusDays(5), demo, project),
            Task("Collect content from stakeholders", null, TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM, today.minusDays(1), teammate, project),
            Task("Design homepage mockups", "Desktop and mobile variants.", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, today.plusDays(3), demo, project),
            Task("Set up analytics", null, TaskStatus.TODO, TaskPriority.LOW, today.plusDays(10), null, project),
            Task("SEO audit", "Check meta tags and sitemap.", TaskStatus.TODO, TaskPriority.MEDIUM, today.minusDays(2), teammate, project),
            Task("Launch checklist", null, TaskStatus.TODO, TaskPriority.HIGH, null, null, project),
        ).forEach(taskRepository::save)

        log.info("Seeded sample data. Log in with {} / {}", email, password)
    }
}
