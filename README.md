# Vistula Task Manager — Semester Project

**Course:** Team Project – IT (Vistula University)  
**Team Members:**
- **Ndayishimiye Birezi Prince** — Student ID: `73704` (Backend Architecture, Java 21 Spring Boot REST API, JSON Cache Storage, Frontend Dashboard, Docker/Deployment Setup, Core Integration Tests)
- **Lwandile Nonhle Sibanda** — Student ID: `73206` Keyword search filter & CSV export API/UI (`GET /api/tasks?search=...`, `GET /api/tasks/export/csv`), priority breakdown & overdue task analytics (`GET /api/statistics`), upgraded `statistics.html` dashboard, JUnit 5 integration tests, and documentation/screenshot updates.
--

## Deployed Application

- **Public Application URL:** `https://semester-project-qbv7.onrender.com/` * deployed via [`render.yaml`](./render.yaml) *
- **Health Endpoint:** `/api/health`
- **Metadata Endpoint:** `/info.json`
- **Statistics Page:** `/statistics.html`

> **Note on Hosting:** Because this project runs a live **Java 21** backend, it is packaged with a multi-stage [`Dockerfile`](./Dockerfile) and [`render.yaml`](./render.yaml) blueprint for one-click deployment to a free public subdomain (e.g., Render, Koyeb, or Railway) with zero external database dependencies.

---

## Overview & Key Features

A full-stack relational Task Manager web application built with **Java 21**, **Spring Boot 3**, **HTML/CSS/JavaScript**, and a self-contained **in-memory cache synchronized with local JSON file persistence** (no external Supabase or cloud database dependency).

### Implemented Functionality
- **Categories CRUD:** List, create (with duplicate check), and delete categories (enforcing relational integrity by blocking deletion of categories that still have tasks assigned).
- **Tasks CRUD:** Create, list, retrieve by ID, full edit (modal), quick status toggle (`PATCH`), and delete tasks with **Priority (`HIGH`, `MEDIUM`, `LOW`)** and **Due Date** support.
- **Multi-Criteria Filtering:** Server-side filtering by category, completion status, and priority (`GET /api/tasks?categoryId=...&completed=...&priority=...`).
- **Live Statistics Dashboard:** Real-time calculation of total, completed, incomplete tasks, overall completion percentage, and per-category breakdown (`GET /api/statistics`).
- **Validation & Standardized Error Handling:** Jakarta Bean Validation (`@Valid`) and `@RestControllerAdvice` returning consistent JSON error responses (`400`, `404`, `409`, `500`).
- **Thread-Safe JSON Cache Storage:** Reads are served directly from an in-memory `LinkedHashMap` cache protected by `ReentrantReadWriteLock`; writes persist atomically via temp-file write + move to `data/task-manager-data.json`.
- **Automated JUnit 5 Tests:** Storage reload persistence test and full Spring `MockMvc` REST API integration test suite.

---

## Architecture

See [docs/ARCHITECTURE.md](./docs/ARCHITECTURE.md) for full details on layer responsibilities, concurrency, error handling, and design tradeoffs.

```mermaid
flowchart LR
    Browser["Web Browser\n(index.html / statistics.html)"] -- "REST JSON (/api/*)" --> Controllers["Spring Boot REST Controllers\n(Java 21)"]
    Controllers --> Validation["Jakarta Validation &\nGlobalExceptionHandler"]
    Validation --> Services["Service Layer\n(Task / Category / Statistics)"]
    Services --> Store["DataStore Interface\n(JsonFileDataStore)"]
    Store <--> Cache["In-Memory Cache\n(ReentrantReadWriteLock)"]
    Cache -- "Atomic flush" --> JsonFile["Local JSON File\n(data/task-manager-data.json)"]
```

---

## Screenshots

### 1. Tasks Dashboard (Categories, Create Form, Filters & Task Cards)
![Tasks Dashboard](./docs/screenshots/tasks-dashboard.png)

### 2. Edit Task Modal (Pre-filled Form with Priority, Due Date & Completion Toggle)
![Edit Task Modal](./docs/screenshots/edit-task-modal.png)

### 3. Live Statistics Page (`/statistics.html`)
![Statistics Page](./docs/screenshots/statistics-page.png)

---

## REST API Documentation

### System & Metadata
| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `GET` | `/api/health` | Backend health status, storage mode, and live counts |
| `GET` | `/info.json` | Team student IDs, application name, version, and stack metadata |

### Categories
| Method | Endpoint | Status Codes | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/categories` | `200` | List all categories ordered by ID |
| `POST` | `/api/categories` | `201`, `400`, `409` | Create a new unique category |
| `DELETE` | `/api/categories/{id}` | `204`, `404`, `409` | Delete an empty category (`409` if tasks still use it) |

### Tasks & Statistics
| Method | Endpoint | Status Codes | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/tasks` | `200` | List tasks; supports `?categoryId=`, `?completed=`, `?priority=` |
| `GET` | `/api/tasks/{id}` | `200`, `404` | Retrieve a single task by ID |
| `POST` | `/api/tasks` | `201`, `400`, `404` | Create a validated task |
| `PUT` | `/api/tasks/{id}` | `200`, `400`, `404` | Update title, description, category, priority, dueDate, completed |
| `PATCH` | `/api/tasks/{id}/status` | `200`, `400`, `404` | Toggle `completed` status |
| `DELETE` | `/api/tasks/{id}` | `204`, `404` | Delete a task |
| `GET` | `/api/statistics` | `200` | Retrieve task totals, completion rate, and per-category counts |

### Example Requests & Responses

#### Create a Category (`POST /api/categories`)
```bash
curl -i -X POST http://localhost:8080/api/categories \
  -H "Content-Type: application/json" \
  -d '{"name":"Health"}'
```
Response (`201 Created`):
```json
{
  "id": 4,
  "name": "Health"
}
```

#### Create a Task (`POST /api/tasks`)
```bash
curl -i -X POST http://localhost:8080/api/tasks \
  -H "Content-Type: application/json" \
  -d '{
    "title": "Prepare Live Demo Presentation",
    "description": "Verify Java 21 endpoints and JSON cache persistence",
    "categoryId": 1,
    "priority": "HIGH",
    "dueDate": "2027-01-02"
  }'
```
Response (`201 Created`):
```json
{
  "id": 5,
  "title": "Prepare Live Demo Presentation",
  "description": "Verify Java 21 endpoints and JSON cache persistence",
  "completed": false,
  "priority": "HIGH",
  "dueDate": "2027-01-02",
  "categoryId": 1,
  "categoryName": "University",
  "createdAt": "2026-12-23T10:55:12Z",
  "updatedAt": "2026-12-23T10:55:12Z"
}
```

#### Filter Tasks (`GET /api/tasks?categoryId=1&priority=HIGH`)
```bash
curl -s "http://localhost:8080/api/tasks?categoryId=1&priority=HIGH"
```

#### Get Statistics (`GET /api/statistics`)
```bash
curl -s http://localhost:8080/api/statistics
```
Response (`200 OK`):
```json
{
  "totalTasks": 5,
  "completedTasks": 2,
  "incompleteTasks": 3,
  "completionPercentage": 40.0,
  "tasksPerCategory": [
    { "categoryId": 1, "categoryName": "University", "taskCount": 3, "completedCount": 1 },
    { "categoryId": 2, "categoryName": "Work", "taskCount": 1, "completedCount": 1 },
    { "categoryId": 3, "categoryName": "Personal", "taskCount": 1, "completedCount": 0 },
    { "categoryId": 4, "categoryName": "Health", "taskCount": 0, "completedCount": 0 }
  ]
}
```

---

## Setup & Running Locally

### Prerequisites
- **Java 21** (JDK 21)
- **Apache Maven 3.9+**

### Run the Application
```bash
git clone https://github.com/vistula-team-project-73704/Semester-Project.git
cd Semester-Project
mvn spring-boot:run
```
Then open:
- Tasks Dashboard: `http://localhost:8080/`
- Statistics Page: `http://localhost:8080/statistics.html`
- Health API: `http://localhost:8080/api/health`

On first start, the backend automatically creates and seeds `data/task-manager-data.json`. You can override the storage path or port with environment variables:
```bash
PORT=8080 DATA_FILE_PATH=./data/custom-tasks.json java -jar target/vistula-task-manager-semester-project-2.0.0.jar
```

### Run Automated Tests
```bash
mvn test
```
Tests verify:
- `JsonFileDataStoreTest`: automatic seeding, atomic JSON file write, and persistence across store reloads.
- `TaskManagerApiIntegrationTest`: full HTTP lifecycle for categories, tasks, filtering, statistics, `400` validation errors, `404` missing resources, and `409` conflict rules.

---

## Public Deployment (Docker / Render)

1. Push this repository to GitHub (`vistula-team-project-73704/Semester-Project`).
2. Create a free **Web Service** on [Render](https://render.com/) (or Koyeb / Railway) connected to the repository — Render detects [`render.yaml`](./render.yaml) and [`Dockerfile`](./Dockerfile) automatically.
3. Verify the deployed health check at `https://<your-subdomain>/api/health` and update the **Deployed Application** link at the top of this `README.md`.

> **Persistence Note on Free Ephemeral Containers:** While the container is running, all changes are cached in memory and persisted to `DATA_FILE_PATH`. On free-tier container restarts/redeploys without an attached volume, the app cleanly re-initializes the JSON store with seed data on boot.

---

## Team Collaboration & Pull Requests
Both collaborator Pull Requests (by Student ID 73206) are completed:

PR #1 (feature/task-search-and-csv-export): Added case-insensitive keyword search (GET /api/tasks?search=...), RFC-style CSV export (GET /api/tasks/export/csv), #filterSearch and #exportCsvBtn UI controls, and JUnit 5 integration tests.

https://github.com/vistula-team-project-73704/Semester-Project/pull/1

PR #2 (feature/priority-analytics-and-overdue-alerts): Added overdueTasks, tasksByPriority, and overdueTaskList to GET /api/statistics, upgraded statistics.html with an overdue KPI card, priority progress bars, and overdue task table, added JUnit 5 tests, and updated documentation/screenshots.

https://github.com/vistula-team-project-73704/Semester-Project/pull/2