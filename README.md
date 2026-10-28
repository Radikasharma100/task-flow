# TaskFlow

A small team task tracker: a **Spring Boot 3 + Kotlin** REST API (`backend/`) and a **React 18 + TypeScript** frontend (`frontend/`) that work together end to end.

---

## Tech stack

| Layer     | Choice                                                                    |
|-----------|---------------------------------------------------------------------------|
| Backend   | Spring Boot 3.3, Kotlin 2.0, Gradle (Kotlin DSL, wrapper included), Java 17+ |
| Security  | Spring Security, stateless JWT (jjwt), BCrypt password hashing            |
| Database  | H2 in-memory (Spring Data JPA / Hibernate)                                |
| Frontend  | React 18, TypeScript, Vite, React Router, axios, TanStack React Query      |
| Tests     | JUnit 5 + MockK, `@SpringBootTest` + MockMvc, Jest + React Testing Library |

---

## Setup

### Prerequisites

- JDK 17 or newer
- Node.js 18 or newer (with npm)

### 1. Run the backend

The JWT signing key is **not** stored in code; it is read from the `JWT_SECRET` environment variable
(a Base64-encoded key of at least 256 bits). The app refuses to start without it.

macOS / Linux:

```bash
cd backend
export JWT_SECRET=$(openssl rand -base64 48)
./gradlew bootRun
```

Windows (PowerShell):

```powershell
cd backend
$env:JWT_SECRET = [Convert]::ToBase64String((1..48 | ForEach-Object { Get-Random -Maximum 256 }))
.\gradlew.bat bootRun
```

The API starts on <http://localhost:8080>.

All settings live in `backend/src/main/resources/application.yml` and can be overridden with environment variables:

| Variable                  | Default                                   | Purpose                                  |
|---------------------------|-------------------------------------------|------------------------------------------|
| `JWT_SECRET`              | — (required)                              | Base64 HMAC key for signing JWTs         |
| `JWT_EXPIRATION_MINUTES`  | `60`                                      | Token lifetime                           |
| `PORT`                    | `8080`                                    | HTTP port                                |
| `DB_URL` / `DB_USERNAME` / `DB_PASSWORD` | `jdbc:h2:mem:taskflow` / `sa` / empty | Datasource                         |
| `DDL_AUTO`                | `create-drop`                             | Hibernate schema handling                |
| `SEED_ENABLED`            | `true`                                    | Create the sample user and data on start |
| `SEED_USER_EMAIL` / `SEED_USER_PASSWORD` | `demo@taskflow.dev` / `Password123!` | Sample user credentials           |

### 2. Run the frontend

```bash
cd frontend
npm install
npm run dev
```

Open <http://localhost:5173>. The Vite dev server proxies `/api/*` to the backend
(`VITE_API_PROXY_TARGET`, default `http://localhost:8080`; see `frontend/.env.example`).

### Sample user (seed data)

On start-up the backend seeds:

| Email                | Password       | Notes                                   |
|----------------------|----------------|-----------------------------------------|
| `demo@taskflow.dev`  | `Password123!` | Owns "Website Relaunch" and "Mobile App" |
| `alex@taskflow.dev`  | `Password123!` | Teammate used as an assignee            |

"Website Relaunch" contains tasks in every status, with a mix of priorities, assignees and some overdue items.

---

## Running the tests

```bash
# Backend: service unit tests (JUnit 5 + MockK) and the @SpringBootTest integration test
cd backend
./gradlew test

# Frontend: component tests (Jest + React Testing Library)
cd frontend
npm test
```

The backend test profile (`src/test/resources/application-test.yml`) supplies its own throwaway JWT key,
so no environment variables are needed to run the tests.

---

## API

All endpoints except register and login require `Authorization: Bearer <jwt>`.

| Method | Endpoint                       | Purpose |
|--------|--------------------------------|---------|
| POST   | `/api/auth/register`           | Create a user → `201` with the user (no password) |
| POST   | `/api/auth/login`              | Returns `{ token, tokenType, expiresAt, user }` |
| GET    | `/api/projects`                | List the current user's projects |
| POST   | `/api/projects`                | Create a project (`name`, `description`) |
| GET    | `/api/projects/{id}/tasks`     | List tasks (filters, sorting, pagination — see below) |
| POST   | `/api/projects/{id}/tasks`     | Create a task |
| PUT    | `/api/tasks/{id}`              | Update a task (all editable fields) |
| PATCH  | `/api/tasks/{id}/status`       | Change only the status (`{ "status": "DONE" }`) |
| DELETE | `/api/tasks/{id}`              | Delete a task → `204` |
| GET    | `/api/projects/{id}/summary`   | `{ total, byStatus: { TODO, IN_PROGRESS, DONE }, overdue }` |

**Task list query parameters**

| Param        | Values                         | Default   |
|--------------|--------------------------------|-----------|
| `status`     | `TODO`, `IN_PROGRESS`, `DONE`  | all       |
| `priority`   | `LOW`, `MEDIUM`, `HIGH`        | all       |
| `assigneeId` | user id                        | all       |
| `sort`       | `dueDate`, `priority`          | `dueDate` |
| `direction`  | `asc`, `desc`                  | `asc`     |
| `page`       | 0-based page number            | `0`       |
| `size`       | 1–100                          | `20`      |

Response: `{ content: [...], page, size, totalElements, totalPages }`.

**Task body** (create / update):

```json
{
  "title": "Design homepage",
  "description": "Desktop and mobile",
  "status": "TODO",
  "priority": "HIGH",
  "dueDate": "2026-12-01",
  "assigneeEmail": "alex@taskflow.dev"
}
```

On create, `status` defaults to `TODO` and `priority` to `MEDIUM`. On update (`PUT`) `title`, `status` and `priority` are required.

**Error shape** — every error (validation, auth, ownership, not found, unexpected) uses the same body:

```json
{
  "timestamp": "2026-10-28T20:00:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "path": "/api/projects/1/tasks",
  "fieldErrors": [
    { "field": "title", "message": "Title must be at most 120 characters" },
    { "field": "dueDate", "message": "Due date must not be in the past" }
  ]
}
```

Status codes used: `400` validation / bad parameters, `401` missing, invalid or expired token and bad credentials,
`403` resource owned by someone else, `404` not found, `409` email already registered.

---

## Architecture overview

### Backend (`backend/src/main/kotlin/com/taskflow`)

Layered: **controller → service → repository**, with DTOs at the boundary.

```
controller/   REST controllers – HTTP mapping and @Valid only, no business logic
service/      AuthService, ProjectService, TaskService – business rules, ownership checks, transactions
repository/   Spring Data JPA repositories
domain/       JPA entities (User, Project, Task) and enums (TaskStatus, TaskPriority)
dto/          Request/response DTOs and the ErrorResponse shape (entities are never serialized)
mapper/       DtoFactory – entity → DTO mapping
query/        Task sort strategies, filter specifications and the strategy resolver
security/     JwtService, JwtAuthenticationFilter, JSON 401/403 handlers, JwtProperties
config/       SecurityConfig, Clock bean
exception/    ApiException hierarchy + @RestControllerAdvice GlobalExceptionHandler
seed/         SeedDataLoader (sample user and data)
```

Request flow: `JwtAuthenticationFilter` validates the bearer token and puts an `AuthenticatedUser` (id, email)
into the security context → the controller receives it via `@AuthenticationPrincipal` → the service loads the
project/task and checks `project.owner.id == user.id` before reading or changing anything → entities are mapped
to DTOs by `DtoFactory` inside the transaction.

### Frontend (`frontend/src`)

```
api/         axios instance (client.ts) + one module per resource (authApi, projectsApi, tasksApi), types, error normalisation
auth/        AuthContext (token, user, login/register/logout, expiry timer), ProtectedRoute, token storage, JWT expiry helper
hooks/       React Query hooks (useProjects, useTasks, mutations with cache invalidation)
components/  Reusable UI: Button, Modal, FormField, TaskCard, TaskForm, ProjectForm, SummaryBar, TaskFilters, Pagination, state views
pages/       LoginPage, RegisterPage, ProjectsPage, ProjectBoardPage
utils/       Labels, date helpers, validation helpers
__tests__/   Jest + React Testing Library tests
```

- Components never call axios directly — they use hooks, which use the API modules.
- The axios interceptor attaches the JWT and, on any `401`, calls back into `AuthContext`, which clears the
  session; `ProtectedRoute` then redirects to `/login`, where the reason ("Your session has expired…") is shown.
  The auth context also logs out automatically at the token's `exp` time and discards an already-expired token on page load.
- Moving a task between columns uses the status dropdown on each card (`PATCH /api/tasks/{id}/status`); the task list and summary are then refetched.
- Filters (priority, assignee) and due-date sort order are sent to the API as query parameters.
- Every API call has a loading, empty (where applicable) and error state; form errors from the API are shown next to the matching field.
- Layout uses CSS grid with a breakpoint at 768px: on mobile the three columns stack and the summary becomes a 2×2 grid.

### State management choice

**TanStack React Query** for server state plus a small **React Context** for auth.

Almost all state in TaskFlow is server state (projects, tasks, summary). React Query gives caching, loading/error
flags, refetch/retry and cache invalidation after mutations out of the box, so there is no hand-written
reducer/store to keep in sync with the backend. The only true client state that is global is the session
(token + user), which is small and rarely changes — a Context is enough for that; Redux would add boilerplate without benefit.

---

## Design patterns used

1. **Strategy** — `query/TaskSortStrategy.kt`. `DueDateSortStrategy` and `PrioritySortStrategy` each know how to
   order tasks (due date with nulls last; priority by business rank LOW < MEDIUM < HIGH rather than alphabetically).
   `TaskSortStrategyResolver` picks one from the `sort` parameter. Adding a sort option means adding a bean, not editing the service.
2. **Specification** (used with the Strategy) — `query/TaskSpecifications.kt` builds composable JPA `Specification`s
   for the optional status/priority/assignee filters and applies the selected sort strategy.
3. **Factory** — `mapper/DtoFactory.kt` is the single place where entities become DTOs (`userResponse`,
   `projectResponse`, `taskResponse`), including derived fields such as `overdue`. Entities never leave the service layer.
4. **Repository** — Spring Data JPA repositories (`repository/`) isolate persistence from business logic, which is
   also what makes the services easy to unit test with MockK.

On the frontend, the **API layer** (`api/`) acts as a gateway/adapter around axios, and `ApiError` normalises every failure into one type.

---

## Assumptions and trade-offs

- **Assignee is set by email.** The spec has no endpoint for listing users, so the task form takes the assignee's
  email (with suggestions from people already assigned in the project). The backend resolves it to a registered user
  and returns `400` on `assigneeEmail` if no such user exists. Any registered user can be an assignee; only the
  project owner can see the project.
- **The assignee filter** offers the users already assigned to tasks in the project, and filters by `assigneeId`.
- **Ownership violations return 403** (resource exists but belongs to someone else); unknown ids return 404.
- **"Due date not in the past" is enforced on create only**, as the spec says; editing an existing (possibly overdue) task keeps its date valid.
  "Today" is the server's date for the API and the browser's date in the form.
- **Overdue** = due date before today and status is not `DONE`. It is computed by the backend (`overdue` flag and summary count).
- **Register** returns the created user (`201`) and does not log in; the frontend logs in right after a successful registration.
- **Board pagination**: the board requests 50 tasks per page sorted by due date and shows Previous/Next when there are more.
- **Status changes use a dropdown** on each card rather than drag-and-drop (the spec allows either); it also works well on touch screens.
- **H2 in-memory database**: data resets on every restart; the seed loader recreates the sample data. Schema is generated by Hibernate.
- **JWT in `localStorage`**: simple and adequate here; an httpOnly cookie would be safer against XSS in production.
- **No refresh tokens**: when the token expires the user is logged out and asked to log in again.

---

## What I would do next

The optional bonus items were not implemented:

- Docker Compose to start backend, frontend and PostgreSQL with one command
- OpenAPI/Swagger documentation
- Database migrations with Flyway or Liquibase (instead of Hibernate schema generation)
- A GitHub Actions workflow that builds and runs the tests
- An activity log on tasks (who changed the status and when)

Other improvements: drag-and-drop between columns, a user-directory endpoint for picking assignees, refresh tokens,
and end-to-end browser tests (e.g. Playwright).
