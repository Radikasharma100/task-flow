package com.taskflow.integration

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import org.hamcrest.Matchers.containsInAnyOrder
import org.hamcrest.Matchers.hasItem
import org.hamcrest.Matchers.hasSize
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.time.LocalDate
import java.util.UUID

/**
 * End-to-end tests through the full Spring context (security filter chain, controllers, services,
 * JPA repositories and the in-memory H2 database).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TaskFlowApiIntegrationTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var objectMapper: ObjectMapper

    private val today: LocalDate = LocalDate.now()

    // ---------- helpers ----------

    private fun uniqueEmail(prefix: String = "user") = "$prefix-${UUID.randomUUID()}@example.com"

    private fun json(body: Any): String = objectMapper.writeValueAsString(body)

    private fun MockHttpServletRequestBuilder.auth(token: String) =
        header(HttpHeaders.AUTHORIZATION, "Bearer $token")

    private fun MockHttpServletRequestBuilder.jsonBody(body: Any) =
        contentType(MediaType.APPLICATION_JSON).content(json(body))

    private fun ResultActions.body(): JsonNode = objectMapper.readTree(andReturn().response.contentAsString)

    private fun register(email: String, password: String = "password123", name: String = "Tester") =
        mockMvc.perform(post("/api/auth/register").jsonBody(mapOf("name" to name, "email" to email, "password" to password)))

    private fun login(email: String, password: String = "password123") =
        mockMvc.perform(post("/api/auth/login").jsonBody(mapOf("email" to email, "password" to password)))

    private fun newUserToken(email: String = uniqueEmail()): String {
        register(email).andExpect(status().isCreated)
        return login(email).andExpect(status().isOk).body()["token"].asText()
    }

    private fun createProject(token: String, name: String = "Project"): Long =
        mockMvc.perform(post("/api/projects").auth(token).jsonBody(mapOf("name" to name, "description" to "d")))
            .andExpect(status().isCreated)
            .body()["id"].asLong()

    private fun createTask(token: String, projectId: Long, body: Map<String, Any?>): JsonNode =
        mockMvc.perform(post("/api/projects/$projectId/tasks").auth(token).jsonBody(body))
            .andExpect(status().isCreated)
            .body()

    // ---------- auth ----------

    @Test
    fun `register and login issue a working JWT`() {
        val email = uniqueEmail()
        register(email)
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.email").value(email))
            .andExpect(jsonPath("$.password").doesNotExist())

        val token = login(email)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.tokenType").value("Bearer"))
            .andExpect(jsonPath("$.user.email").value(email))
            .body()["token"].asText()

        mockMvc.perform(get("/api/projects").auth(token)).andExpect(status().isOk)
    }

    @Test
    fun `duplicate registration returns 409 with a field error`() {
        val email = uniqueEmail()
        register(email).andExpect(status().isCreated)
        register(email.uppercase())
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.fieldErrors[0].field").value("email"))
    }

    @Test
    fun `invalid registration returns 400 with field-level messages`() {
        mockMvc.perform(post("/api/auth/register").jsonBody(mapOf("name" to "", "email" to "not-an-email", "password" to "short")))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.message").value("Validation failed"))
            .andExpect(jsonPath("$.fieldErrors[*].field", containsInAnyOrder("name", "email", "password")))
    }

    @Test
    fun `wrong password returns 401 in the standard error shape`() {
        val email = uniqueEmail()
        register(email)
        login(email, "wrong-password")
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.message").value("Invalid email or password"))
            .andExpect(jsonPath("$.path").value("/api/auth/login"))
            .andExpect(jsonPath("$.timestamp").exists())
    }

    @Test
    fun `protected endpoints require a valid JWT`() {
        mockMvc.perform(get("/api/projects"))
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.message").value("Authentication is required"))

        mockMvc.perform(get("/api/projects").auth("garbage.token.value"))
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.message").value("Token is invalid"))
    }

    // ---------- projects ----------

    @Test
    fun `users only see and change their own projects`() {
        val alice = newUserToken()
        val bob = newUserToken()
        val aliceProject = createProject(alice, "Alice's project")
        createProject(bob, "Bob's project")

        mockMvc.perform(get("/api/projects").auth(alice))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$", hasSize<Any>(1)))
            .andExpect(jsonPath("$[0].name").value("Alice's project"))

        mockMvc.perform(get("/api/projects/$aliceProject/tasks").auth(bob)).andExpect(status().isForbidden)
        mockMvc.perform(get("/api/projects/$aliceProject/summary").auth(bob)).andExpect(status().isForbidden)
        mockMvc.perform(post("/api/projects/$aliceProject/tasks").auth(bob).jsonBody(mapOf("title" to "x")))
            .andExpect(status().isForbidden)

        val taskId = createTask(alice, aliceProject, mapOf("title" to "Secret"))["id"].asLong()
        mockMvc.perform(patch("/api/tasks/$taskId/status").auth(bob).jsonBody(mapOf("status" to "DONE")))
            .andExpect(status().isForbidden)
        mockMvc.perform(delete("/api/tasks/$taskId").auth(bob)).andExpect(status().isForbidden)

        mockMvc.perform(get("/api/projects/999999/tasks").auth(alice)).andExpect(status().isNotFound)
    }

    @Test
    fun `project name is validated`() {
        val token = newUserToken()
        mockMvc.perform(post("/api/projects").auth(token).jsonBody(mapOf("name" to " ")))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.fieldErrors[0].field").value("name"))
    }

    // ---------- tasks ----------

    @Test
    fun `task validation rejects missing or long titles and past due dates`() {
        val token = newUserToken()
        val projectId = createProject(token)

        mockMvc.perform(
            post("/api/projects/$projectId/tasks").auth(token)
                .jsonBody(mapOf("title" to "x".repeat(121), "dueDate" to today.minusDays(1).toString())),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.fieldErrors[*].field", containsInAnyOrder("title", "dueDate")))
            .andExpect(jsonPath("$.fieldErrors[*].message", hasItem("Title must be at most 120 characters")))
            .andExpect(jsonPath("$.fieldErrors[*].message", hasItem("Due date must not be in the past")))

        mockMvc.perform(post("/api/projects/$projectId/tasks").auth(token).jsonBody(mapOf("description" to "no title")))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.fieldErrors[0].field").value("title"))
            .andExpect(jsonPath("$.fieldErrors[0].message").value("Title is required"))

        mockMvc.perform(post("/api/projects/$projectId/tasks").auth(token).jsonBody(mapOf("title" to "x", "priority" to "URGENT")))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.fieldErrors[0].field").value("priority"))
    }

    @Test
    fun `full task lifecycle - create, update, change status, summary and delete`() {
        val assigneeEmail = uniqueEmail("assignee")
        register(assigneeEmail, name = "Assignee").andExpect(status().isCreated)
        val token = newUserToken()
        val projectId = createProject(token)

        val created = createTask(
            token,
            projectId,
            mapOf("title" to "Ship it", "priority" to "HIGH", "dueDate" to today.toString(), "assigneeEmail" to assigneeEmail),
        )
        assertEquals("TODO", created["status"].asText())
        assertEquals(assigneeEmail, created["assignee"]["email"].asText())
        val taskId = created["id"].asLong()

        mockMvc.perform(
            put("/api/tasks/$taskId").auth(token).jsonBody(
                mapOf(
                    "title" to "Ship it now",
                    "description" to "asap",
                    "status" to "IN_PROGRESS",
                    "priority" to "LOW",
                    "dueDate" to today.minusDays(2).toString(),
                    "assigneeEmail" to null,
                ),
            ),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.title").value("Ship it now"))
            .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
            .andExpect(jsonPath("$.priority").value("LOW"))
            .andExpect(jsonPath("$.assignee").doesNotExist())
            .andExpect(jsonPath("$.overdue").value(true))

        mockMvc.perform(get("/api/projects/$projectId/summary").auth(token))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.total").value(1))
            .andExpect(jsonPath("$.byStatus.IN_PROGRESS").value(1))
            .andExpect(jsonPath("$.byStatus.TODO").value(0))
            .andExpect(jsonPath("$.overdue").value(1))

        mockMvc.perform(patch("/api/tasks/$taskId/status").auth(token).jsonBody(mapOf("status" to "DONE")))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.status").value("DONE"))
            .andExpect(jsonPath("$.title").value("Ship it now"))
            .andExpect(jsonPath("$.overdue").value(false))

        mockMvc.perform(get("/api/projects/$projectId/summary").auth(token))
            .andExpect(jsonPath("$.byStatus.DONE").value(1))
            .andExpect(jsonPath("$.overdue").value(0))

        mockMvc.perform(patch("/api/tasks/$taskId/status").auth(token).jsonBody(mapOf<String, Any>()))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.fieldErrors[0].field").value("status"))

        mockMvc.perform(delete("/api/tasks/$taskId").auth(token)).andExpect(status().isNoContent)
        mockMvc.perform(delete("/api/tasks/$taskId").auth(token)).andExpect(status().isNotFound)
    }

    @Test
    fun `task list supports filters, sorting and pagination`() {
        val assigneeEmail = uniqueEmail("dev")
        val assigneeId = register(assigneeEmail).andExpect(status().isCreated).body()["id"].asLong()
        val token = newUserToken()
        val projectId = createProject(token)

        createTask(token, projectId, mapOf("title" to "A", "priority" to "LOW", "dueDate" to today.plusDays(3).toString()))
        createTask(token, projectId, mapOf("title" to "B", "priority" to "HIGH", "dueDate" to today.plusDays(1).toString(), "assigneeEmail" to assigneeEmail))
        createTask(token, projectId, mapOf("title" to "C", "priority" to "MEDIUM"))
        createTask(token, projectId, mapOf("title" to "D", "priority" to "HIGH", "dueDate" to today.plusDays(2).toString(), "status" to "DONE"))

        // Sort by due date ascending (tasks without a due date last)
        mockMvc.perform(get("/api/projects/$projectId/tasks?sort=dueDate&direction=asc").auth(token))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.content[*].title").value(listOf("B", "D", "A", "C")))
            .andExpect(jsonPath("$.totalElements").value(4))

        // Sort by priority descending: HIGH, HIGH, MEDIUM, LOW (ties broken by id)
        mockMvc.perform(get("/api/projects/$projectId/tasks?sort=priority&direction=desc").auth(token))
            .andExpect(jsonPath("$.content[*].title").value(listOf("B", "D", "C", "A")))

        // Filters
        mockMvc.perform(get("/api/projects/$projectId/tasks?priority=HIGH&status=TODO").auth(token))
            .andExpect(jsonPath("$.content[*].title").value(listOf("B")))
        mockMvc.perform(get("/api/projects/$projectId/tasks?assigneeId=$assigneeId").auth(token))
            .andExpect(jsonPath("$.content[*].title").value(listOf("B")))

        // Pagination
        mockMvc.perform(get("/api/projects/$projectId/tasks?sort=dueDate&page=1&size=3").auth(token))
            .andExpect(jsonPath("$.content[*].title").value(listOf("C")))
            .andExpect(jsonPath("$.page").value(1))
            .andExpect(jsonPath("$.size").value(3))
            .andExpect(jsonPath("$.totalPages").value(2))

        // Invalid parameters
        mockMvc.perform(get("/api/projects/$projectId/tasks?status=BLOCKED").auth(token))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.fieldErrors[0].field").value("status"))
        mockMvc.perform(get("/api/projects/$projectId/tasks?sort=title").auth(token))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.fieldErrors[0].field").value("sort"))
        mockMvc.perform(get("/api/projects/$projectId/tasks?size=0").auth(token))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.fieldErrors[0].field").value("size"))
    }
}
