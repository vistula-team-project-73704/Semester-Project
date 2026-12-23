# Architecture Documentation — Vistula Task Manager (Semester Project)

## 1. Architectural Overview

The application follows a **layered monolithic web architecture** built with **Java 21** and **Spring Boot 3**, serving both the REST API (`/api/*`) and the static HTML/CSS/JavaScript frontend from a single deployable artifact.

```mermaid
flowchart LR
    subgraph Client["Web Browser (HTML5 / CSS3 / Vanilla JS)"]
        UI["Tasks Dashboard (index.html + app.js)"]
        StatsUI["Statistics Page (statistics.html + statistics.js)"]
    end

    subgraph Backend["Java 21 Spring Boot Application"]
        Ctrl["REST Controllers\n(TaskController, CategoryAndSystemController)"]
        Val["Jakarta Bean Validation &\nGlobalExceptionHandler"]
        Svc["Service Layer\n(TaskService, CategoryService, StatisticsService)"]
        Repo["DataStore Interface\n(JsonFileDataStore)"]
        Cache["In-Memory Cache\n(LinkedHashMap + ReentrantReadWriteLock)"]
    end

    subgraph Persistence["Local Persistent Storage"]
        File["JSON Data File\n(data/task-manager-data.json)"]
    end

    UI -- "HTTP JSON (GET/POST/PUT/PATCH/DELETE)" --> Ctrl
    StatsUI -- "HTTP GET /api/statistics" --> Ctrl
    Ctrl --> Val
    Val --> Svc
    Svc --> Repo
    Repo <--> Cache
    Cache -- "Atomic temp-file write + move" --> File
```

## 2. Layer Responsibilities

| Layer | Package | Responsibility |
| :--- | :--- | :--- |
| **Presentation (Frontend)** | `src/main/resources/static/` | Responsive UI for task/category CRUD, filtering, modal editing, and live statistics. Communicates exclusively with `/api/*` via `fetch()`. |
| **API / Controller Layer** | `pl.vistula.taskmanager.controller` | Exposes RESTful HTTP endpoints, parses path/query parameters, triggers `@Valid` request validation, and returns proper HTTP status codes (`200`, `201`, `204`, `400`, `404`, `409`). |
| **DTO & Exception Layer** | `pl.vistula.taskmanager.dto`, `exception` | Java 21 `record` request/response contracts decouple internal models from API payloads. `GlobalExceptionHandler` normalizes all error responses into a consistent JSON `ErrorResponse`. |
| **Business Logic (Service)** | `pl.vistula.taskmanager.service` | Enforces domain rules: case-insensitive category uniqueness, referential integrity (preventing deletion of categories that still have tasks), multi-criteria task filtering, and statistics aggregation. |
| **Persistence Layer** | `pl.vistula.taskmanager.repository` | `DataStore` interface decouples services from storage mechanics. `JsonFileDataStore` serves reads from an in-memory cache and persists every write atomically to a JSON file on disk. |

## 3. Data Model & Relationships

The domain models a **one-to-many (1:N)** relationship between `Category` and `Task`:
- Each `Category` (`id`, `name`) has a unique name and can own `0..N` tasks.
- Each `Task` (`id`, `title`, `description`, `completed`, `priority`, `dueDate`, `categoryId`, `createdAt`, `updatedAt`) references a valid `Category` via `categoryId`.
- Referential integrity is enforced at the Service layer: creating/updating a task validates that `categoryId` exists (`404 Not Found` otherwise), and deleting a category rejects the request (`409 Conflict`) if any tasks still reference it.

## 4. In-Memory Cache + JSON File Persistence

Instead of relying on an external third-party database service, the backend uses a self-contained **write-through cache** backed by a local JSON file (`data/task-manager-data.json`, configurable via `DATA_FILE_PATH`):

1. **Startup:** On application boot (`@PostConstruct`), `JsonFileDataStore` reads `DataSnapshot` from disk into `categoryCache` and `taskCache`. If the file does not exist yet, it automatically seeds starter categories and tasks and writes the initial file.
2. **Reads:** Served directly from memory under a `ReentrantReadWriteLock` read lock, providing sub-millisecond latency and returning defensive copies to prevent accidental external mutation.
3. **Writes:** Acquire the write lock, update the in-memory cache, serialize the full `DataSnapshot` to a sibling `.tmp` file, and atomically rename/replace the target JSON file (`Files.move` with `ATOMIC_MOVE` / `REPLACE_EXISTING`). This protects against partial or corrupted writes if the process crashes mid-save.
4. **Extensibility:** Because services depend only on the `DataStore` interface, swapping JSON storage for PostgreSQL/JDBC or JPA requires adding a new `DataStore` implementation without changing any controller or service logic.

## 5. Error Handling Strategy

All API errors return a structured `ErrorResponse` JSON body:

```json
{
  "timestamp": "2026-12-23T10:45:00Z",
  "status": 400,
  "error": "Validation Failed",
  "message": "One or more fields are invalid",
  "fieldErrors": {
    "title": "Task title is required"
  }
}
```

- `400 Bad Request` — Validation errors (`@Valid`) or malformed JSON / invalid enum values.
- `404 Not Found` — Requesting, updating, or deleting a non-existent task or category.
- `409 Conflict` — Duplicate category name or deleting a category that still has tasks assigned.
- `500 Internal Server Error` — Safe fallback without leaking internal stack traces.
