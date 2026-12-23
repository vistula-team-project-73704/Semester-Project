# Collaborator Pull Request Instructions (Student ID: 73206)

**Collaborator:** Lwandile Nonhle Sibanda (`73206`)  
**Repository Owner:** Ndayishimiye Birezi Prince (`73704`)  
**Course:** Team Project – IT (Vistula University)

To complete balanced team collaboration for the Semester Project, implement the following **two independent Pull Requests** on separate feature branches against `main`. Each PR touches the **Java 21 backend**, **frontend UI**, and **JUnit 5 automated tests**.

---

## Pull Request 1 — Keyword Search & CSV Export

- **Branch Name:** `feature/task-search-and-csv-export`
- **Goal:** Allow users to search tasks by keyword (matching title or description) via the REST API and download the current task list as a CSV file.

### Backend Tasks (Java 21)
1. **Update `TaskService.java`** (`src/main/java/pl/vistula/taskmanager/service/TaskService.java`):
   - Extend `getTasks(Long categoryId, Boolean completed, Priority priority, String search)` to accept an optional `search` parameter.
   - When `search` is non-blank, filter tasks case-insensitively where `title` or `description` contains `search.trim()`.
   - Add a method `exportTasksAsCsv(Long categoryId, Boolean completed, Priority priority, String search)` that formats tasks into valid CSV with header:
     `id,title,description,category,priority,completed,dueDate`
     (properly escaping commas and double quotes).
2. **Update `TaskController.java`** (`src/main/java/pl/vistula/taskmanager/controller/TaskController.java`):
   - Add `@RequestParam(required = false) String search` to `GET /api/tasks`.
   - Add a new endpoint:
     ```java
     @GetMapping(value = "/export/csv", produces = "text/csv")
     public ResponseEntity<String> exportCsv(
             @RequestParam(required = false) Long categoryId,
             @RequestParam(required = false) Boolean completed,
             @RequestParam(required = false) Priority priority,
             @RequestParam(required = false) String search
     )
     ```
     Include header `Content-Disposition: attachment; filename="tasks-export.csv"`.

### Frontend Tasks (HTML / JS)
3. **Update `index.html`** (`src/main/resources/static/index.html`):
   - Add a search `<input type="text" id="filterSearch" placeholder="Search title or description...">` above or inside the `.filters-bar` section.
   - Add an `"Export CSV"` button (`id="exportCsvBtn"`) next to the `"Reset"` button.
4. **Update `app.js`** (`src/main/resources/static/app.js`):
   - Pass `search` query parameter to `GET /api/tasks` whenever `#filterSearch` changes (clear it on `"Reset"`).
   - Wire `#exportCsvBtn` to open/download `/api/tasks/export/csv` using the currently active filter query parameters.

### Automated Tests & Verification
5. **Update `TaskManagerApiIntegrationTest.java`** (`src/test/java/pl/vistula/taskmanager/controller/TaskManagerApiIntegrationTest.java`):
   - Add a test verifying `GET /api/tasks?search=...` returns only matching tasks (case-insensitive).
   - Add a test verifying `GET /api/tasks/export/csv` returns `200 OK`, `Content-Type: text/csv`, `Content-Disposition` header, and valid CSV rows.
6. Run `mvn test` and confirm all tests pass.

### Git & PR Commands
```bash
git checkout main
git pull origin main
git checkout -b feature/task-search-and-csv-export
# ... implement changes and run mvn test ...
git add .
git commit -m "Add keyword search filter and CSV export endpoint (73206)"
git push -u origin feature/task-search-and-csv-export
```
Then open a Pull Request to `main`, describe the new endpoints/UI controls, and request review from `73704`.

---

## Pull Request 2 — Priority Analytics & Overdue Task Alerts

- **Branch Name:** `feature/priority-analytics-and-overdue-alerts`
- **Goal:** Enrich `/api/statistics` and `statistics.html` with a breakdown of tasks by priority (`HIGH`, `MEDIUM`, `LOW`), overdue task tracking based on `dueDate`, and updated documentation/screenshots.

### Backend Tasks (Java 21)
1. **Update `StatisticsResponse.java`** (`src/main/java/pl/vistula/taskmanager/dto/StatisticsResponse.java`):
   - Add fields:
     - `long overdueTasks` (count of incomplete tasks whose `dueDate` is strictly before `LocalDate.now()`)
     - `Map<Priority, Long> tasksByPriority` (guaranteed keys for `HIGH`, `MEDIUM`, and `LOW`, defaulting to `0`)
     - `List<TaskResponse> overdueTaskList` (optional or lightweight DTO list of overdue tasks with id, title, dueDate, priority, categoryName)
2. **Update `StatisticsService.java`** (`src/main/java/pl/vistula/taskmanager/service/StatisticsService.java`):
   - Compute `tasksByPriority` using an `EnumMap<>(Priority.class)` initialized with `0L` for each priority level.
   - Compute `overdueTasks` and `overdueTaskList` for incomplete tasks where `dueDate != null && dueDate.isBefore(LocalDate.now())`.

### Frontend Tasks (HTML / CSS / JS)
3. **Update `statistics.html` & `statistics.js`** (`src/main/resources/static/`):
   - Add a 5th KPI card displaying **Overdue Tasks** (styled in red when `> 0`).
   - Add a **"Tasks by Priority"** panel showing counts and horizontal percentage progress bars for `HIGH`, `MEDIUM`, and `LOW`.
   - Add an **"Overdue Tasks"** alert table (or friendly `"No overdue tasks!"` empty state).
4. **Update `styles.css`**:
   - Add clean styles for the priority progress bars and overdue highlight badge.

### Automated Tests & Documentation
5. **Add/Update JUnit tests** in `TaskManagerApiIntegrationTest.java`:
   - Create one incomplete task with a past `dueDate` (e.g., `2025-01-01`, `priority: HIGH`) and one completed task with a past `dueDate`.
   - Assert `GET /api/statistics` counts only the **incomplete** past-due task in `overdueTasks` and accurately increments `tasksByPriority.HIGH`.
6. **Update `README.md`**:
   - Document the expanded `GET /api/statistics` JSON response fields.
   - Replace `docs/screenshots/statistics-page.png` with an updated screenshot showing the new priority chart and overdue card.
   - Add links to both merged Pull Requests under the **Team Collaboration** section.

### Git & PR Commands
```bash
git checkout main
git pull origin main
git checkout -b feature/priority-analytics-and-overdue-alerts
# ... implement changes and run mvn test ...
git add .
git commit -m "Add priority breakdown and overdue alerts to statistics (73206)"
git push -u origin feature/priority-analytics-and-overdue-alerts
```
Then open Pull Request #2 to `main` and request review from `73704`.
