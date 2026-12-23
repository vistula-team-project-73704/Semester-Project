let categoriesCache = [];
let tasksCache = [];

const bannerEl = document.getElementById("banner");
const healthTextEl = document.getElementById("healthText");
const categoryListEl = document.getElementById("categoryList");
const taskCategorySelect = document.getElementById("taskCategory");
const editTaskCategorySelect = document.getElementById("editTaskCategory");
const filterSearchInput = document.getElementById("filterSearch");
const filterCategorySelect = document.getElementById("filterCategory");
const filterStatusSelect = document.getElementById("filterStatus");
const filterPrioritySelect = document.getElementById("filterPriority");
const exportCsvBtn = document.getElementById("exportCsvBtn");
const taskListEl = document.getElementById("taskList");
const editModalEl = document.getElementById("editModal");

function showBanner(message, type = "success", sticky = false) {
    bannerEl.textContent = message;
    bannerEl.className = `banner show ${type}`;
    if (!sticky) {
        setTimeout(() => {
            bannerEl.className = "banner";
        }, 4000);
    }
}

function escapeHtml(text) {
    if (text === null || text === undefined) return "";
    const div = document.createElement("div");
    div.textContent = String(text);
    return div.innerHTML;
}

async function parseErrorMessage(response, fallback) {
    try {
        const body = await response.json();
        if (body.fieldErrors) {
            return Object.values(body.fieldErrors).join("; ");
        }
        return body.message || fallback;
    } catch {
        return fallback;
    }
}

function buildFilterParams() {
    const params = new URLSearchParams();
    if (filterSearchInput && filterSearchInput.value.trim()) {
        params.append("search", filterSearchInput.value.trim());
    }
    if (filterCategorySelect.value !== "all") {
        params.append("categoryId", filterCategorySelect.value);
    }
    if (filterStatusSelect.value === "true" || filterStatusSelect.value === "false") {
        params.append("completed", filterStatusSelect.value);
    }
    if (filterPrioritySelect.value !== "all") {
        params.append("priority", filterPrioritySelect.value);
    }
    return params;
}

async function loadHealth() {
    try {
        const res = await fetch("/api/health");
        if (!res.ok) throw new Error();
        const data = await res.json();
        healthTextEl.textContent = `Java 21 API ${data.status} · JSON Cache (${data.tasksCount} tasks)`;
    } catch {
        healthTextEl.textContent = "Backend unreachable";
    }
}

async function loadCategories() {
    const res = await fetch("/api/categories");
    if (!res.ok) {
        throw new Error(await parseErrorMessage(res, `Failed to load categories (${res.status})`));
    }
    categoriesCache = await res.json();
    renderCategories();
}

function renderCategories() {
    if (categoriesCache.length === 0) {
        categoryListEl.innerHTML = `<span class="subtitle">No categories yet. Add one above.</span>`;
    } else {
        categoryListEl.innerHTML = categoriesCache
            .map(c => `
                <span class="category-pill">
                    ${escapeHtml(c.name)}
                    <button type="button" class="pill-remove" title="Delete category" onclick="deleteCategory(${c.id}, '${escapeHtml(c.name).replace(/'/g, "\\'")}')">&times;</button>
                </span>
            `)
            .join("");
    }

    const optionsHtml = categoriesCache
        .map(c => `<option value="${c.id}">${escapeHtml(c.name)}</option>`)
        .join("");

    taskCategorySelect.innerHTML = optionsHtml || `<option value="">No categories available</option>`;
    editTaskCategorySelect.innerHTML = optionsHtml;

    const currentFilter = filterCategorySelect.value;
    filterCategorySelect.innerHTML = `<option value="all">All Categories</option>` + optionsHtml;
    if ([...filterCategorySelect.options].some(o => o.value === currentFilter)) {
        filterCategorySelect.value = currentFilter;
    }
}

async function loadTasks() {
    const params = buildFilterParams();
    const query = params.toString() ? `?${params.toString()}` : "";
    const res = await fetch(`/api/tasks${query}`);
    if (!res.ok) {
        throw new Error(await parseErrorMessage(res, `Failed to load tasks (${res.status})`));
    }
    tasksCache = await res.json();
    renderTasks();
}

function renderTasks() {
    if (tasksCache.length === 0) {
        taskListEl.innerHTML = `<div class="empty-state">No tasks match the current filter.</div>`;
        return;
    }

    taskListEl.innerHTML = tasksCache
        .map(task => {
            const priority = task.priority || "MEDIUM";
            const dueMarkup = task.dueDate ? `<span>Due: <strong>${escapeHtml(task.dueDate)}</strong></span>` : "";
            return `
            <article class="task-card ${task.completed ? "completed" : ""}">
                <div class="task-main">
                    <div class="task-header">
                        <span class="task-title">${escapeHtml(task.title)}</span>
                        <span class="category-pill">${escapeHtml(task.categoryName || "Uncategorized")}</span>
                        <span class="priority-badge ${escapeHtml(priority)}">${escapeHtml(priority)}</span>
                        <span class="status-badge ${task.completed ? "done" : "open"}">
                            ${task.completed ? "Completed" : "Incomplete"}
                        </span>
                    </div>
                    ${task.description ? `<p class="task-desc">${escapeHtml(task.description)}</p>` : ""}
                    <div class="task-meta">
                        <span>ID #${task.id}</span>
                        ${dueMarkup}
                    </div>
                </div>
                <div class="task-actions">
                    <button type="button" class="small outline" onclick="toggleTaskCompleted(${task.id}, ${!task.completed})">
                        ${task.completed ? "Mark Incomplete" : "Complete"}
                    </button>
                    <button type="button" class="small outline" onclick="openEditModal(${task.id})">Edit</button>
                    <button type="button" class="small danger" onclick="deleteTask(${task.id})">Delete</button>
                </div>
            </article>`;
        })
        .join("");
}

document.getElementById("categoryForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    const input = document.getElementById("categoryNameInput");
    const name = input.value.trim();
    if (!name) return;

    try {
        const res = await fetch("/api/categories", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ name })
        });
        if (!res.ok) {
            throw new Error(await parseErrorMessage(res, `Failed to create category (${res.status})`));
        }
        input.value = "";
        showBanner(`Category "${name}" created.`, "success");
        await Promise.all([loadCategories(), loadHealth()]);
    } catch (err) {
        showBanner(err.message, "error");
    }
});

window.deleteCategory = async function (id, name) {
    if (!confirm(`Delete category "${name}"?`)) return;
    try {
        const res = await fetch(`/api/categories/${id}`, { method: "DELETE" });
        if (!res.ok) {
            throw new Error(await parseErrorMessage(res, `Failed to delete category (${res.status})`));
        }
        showBanner(`Category "${name}" deleted.`, "success");
        await Promise.all([loadCategories(), loadHealth()]);
    } catch (err) {
        showBanner(err.message, "error");
    }
};

document.getElementById("taskForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    const title = document.getElementById("taskTitle").value.trim();
    const description = document.getElementById("taskDescription").value.trim();
    const categoryId = Number(taskCategorySelect.value);
    const priority = document.getElementById("taskPriority").value;
    const dueDate = document.getElementById("taskDueDate").value || null;

    try {
        const res = await fetch("/api/tasks", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({
                title,
                description: description || null,
                categoryId,
                priority,
                dueDate
            })
        });
        if (!res.ok) {
            throw new Error(await parseErrorMessage(res, `Failed to create task (${res.status})`));
        }
        document.getElementById("taskTitle").value = "";
        document.getElementById("taskDescription").value = "";
        document.getElementById("taskDueDate").value = "";
        showBanner(`Task "${title}" created and persisted to JSON cache.`, "success");
        await Promise.all([loadTasks(), loadHealth()]);
    } catch (err) {
        showBanner(err.message, "error");
    }
});

window.toggleTaskCompleted = async function (id, completed) {
    try {
        const res = await fetch(`/api/tasks/${id}/status`, {
            method: "PATCH",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ completed })
        });
        if (!res.ok) {
            throw new Error(await parseErrorMessage(res, `Failed to update status (${res.status})`));
        }
        await Promise.all([loadTasks(), loadHealth()]);
    } catch (err) {
        showBanner(err.message, "error");
    }
};

window.openEditModal = function (id) {
    const task = tasksCache.find(t => t.id === id);
    if (!task) return;
    document.getElementById("editTaskId").value = task.id;
    document.getElementById("editTaskTitle").value = task.title;
    document.getElementById("editTaskDescription").value = task.description || "";
    editTaskCategorySelect.value = String(task.categoryId);
    document.getElementById("editTaskPriority").value = task.priority || "MEDIUM";
    document.getElementById("editTaskDueDate").value = task.dueDate || "";
    document.getElementById("editTaskCompleted").checked = Boolean(task.completed);
    editModalEl.classList.add("open");
};

document.getElementById("cancelEditBtn").addEventListener("click", () => {
    editModalEl.classList.remove("open");
});

document.getElementById("editTaskForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    const id = document.getElementById("editTaskId").value;
    const payload = {
        title: document.getElementById("editTaskTitle").value.trim(),
        description: document.getElementById("editTaskDescription").value.trim() || null,
        categoryId: Number(editTaskCategorySelect.value),
        priority: document.getElementById("editTaskPriority").value,
        dueDate: document.getElementById("editTaskDueDate").value || null,
        completed: document.getElementById("editTaskCompleted").checked
    };

    try {
        const res = await fetch(`/api/tasks/${id}`, {
            method: "PUT",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            throw new Error(await parseErrorMessage(res, `Failed to update task (${res.status})`));
        }
        editModalEl.classList.remove("open");
        showBanner("Task updated.", "success");
        await Promise.all([loadTasks(), loadHealth()]);
    } catch (err) {
        showBanner(err.message, "error");
    }
});

window.deleteTask = async function (id) {
    if (!confirm("Delete this task?")) return;
    try {
        const res = await fetch(`/api/tasks/${id}`, { method: "DELETE" });
        if (!res.ok) {
            throw new Error(await parseErrorMessage(res, `Failed to delete task (${res.status})`));
        }
        showBanner("Task deleted.", "success");
        await Promise.all([loadTasks(), loadHealth()]);
    } catch (err) {
        showBanner(err.message, "error");
    }
};

filterSearchInput?.addEventListener("input", () => loadTasks().catch(e => showBanner(e.message, "error")));
filterCategorySelect.addEventListener("change", () => loadTasks().catch(e => showBanner(e.message, "error")));
filterStatusSelect.addEventListener("change", () => loadTasks().catch(e => showBanner(e.message, "error")));
filterPrioritySelect.addEventListener("change", () => loadTasks().catch(e => showBanner(e.message, "error")));

document.getElementById("resetFiltersBtn").addEventListener("click", () => {
    if (filterSearchInput) filterSearchInput.value = "";
    filterCategorySelect.value = "all";
    filterStatusSelect.value = "all";
    filterPrioritySelect.value = "all";
    loadTasks().catch(e => showBanner(e.message, "error"));
});

exportCsvBtn?.addEventListener("click", () => {
    const params = buildFilterParams();
    const query = params.toString() ? `?${params.toString()}` : "";
    window.location.href = `/api/tasks/export/csv${query}`;
});

(async function init() {
    try {
        await loadCategories();
        await Promise.all([loadTasks(), loadHealth()]);
    } catch (err) {
        showBanner(err.message, "error", true);
    }
})();