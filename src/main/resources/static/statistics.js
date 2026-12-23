const bannerEl = document.getElementById("banner");
const refreshBtn = document.getElementById("refreshStatsBtn");

function showBanner(message, type = "success", sticky = false) {
    bannerEl.textContent = message;
    bannerEl.className = `banner show ${type}`;
    if (!sticky) {
        setTimeout(() => {
            bannerEl.className = "banner";
        }, 3500);
    }
}

function escapeHtml(text) {
    const div = document.createElement("div");
    div.textContent = String(text ?? "");
    return div.innerHTML;
}

function renderPriorityBreakdown(tasksByPriority, totalTasks) {
    const container = document.getElementById("priorityBreakdown");
    const priorities = ["HIGH", "MEDIUM", "LOW"];
    const counts = tasksByPriority || {};

    container.innerHTML = priorities
        .map(level => {
            const count = Number(counts[level] || 0);
            const pct = totalTasks > 0 ? ((count / totalTasks) * 100).toFixed(1) : "0.0";
            return `
                <div class="priority-bar-row">
                    <div class="priority-bar-label">
                        <span class="priority-badge ${level}">${level}</span>
                        <span><strong>${count}</strong> (${pct}%)</span>
                    </div>
                    <div class="progress-track">
                        <div class="progress-fill ${level}" style="width: ${pct}%;"></div>
                    </div>
                </div>
            `;
        })
        .join("");
}

function renderOverdueTasks(overdueTaskList) {
    const container = document.getElementById("overdueTasksContainer");
    if (!overdueTaskList || overdueTaskList.length === 0) {
        container.innerHTML = `<div class="empty-state">No overdue tasks!</div>`;
        return;
    }

    const rows = overdueTaskList
        .map(task => {
            const priority = task.priority || "MEDIUM";
            return `
                <tr>
                    <td><strong>${escapeHtml(task.title)}</strong></td>
                    <td><span class="category-pill">${escapeHtml(task.categoryName || "Uncategorized")}</span></td>
                    <td><span class="priority-badge ${escapeHtml(priority)}">${escapeHtml(priority)}</span></td>
                    <td><span class="overdue-badge">${escapeHtml(task.dueDate)}</span></td>
                </tr>
            `;
        })
        .join("");

    container.innerHTML = `
        <table class="category-stats-table">
            <thead>
                <tr>
                    <th>Title</th>
                    <th>Category</th>
                    <th>Priority</th>
                    <th>Due Date</th>
                </tr>
            </thead>
            <tbody>${rows}</tbody>
        </table>
    `;
}

async function loadStatistics(showSuccessToast = false) {
    try {
        refreshBtn.disabled = true;
        refreshBtn.textContent = "Refreshing...";

        const res = await fetch("/api/statistics", { cache: "no-store" });
        if (!res.ok) {
            throw new Error(`Failed to load statistics (HTTP ${res.status})`);
        }
        const stats = await res.json();

        document.getElementById("totalTasks").textContent = stats.totalTasks;
        document.getElementById("completedTasks").textContent = stats.completedTasks;
        document.getElementById("incompleteTasks").textContent = stats.incompleteTasks;
        document.getElementById("completionRate").textContent = `${Number(stats.completionPercentage).toFixed(1)}%`;

        const overdueCount = Number(stats.overdueTasks || 0);
        const overdueEl = document.getElementById("overdueTasks");
        const overdueCard = document.getElementById("overdueTasksCard");
        overdueEl.textContent = overdueCount;
        if (overdueCount > 0) {
            overdueCard.classList.add("overdue-alert");
        } else {
            overdueCard.classList.remove("overdue-alert");
        }

        renderPriorityBreakdown(stats.tasksByPriority, Number(stats.totalTasks || 0));
        renderOverdueTasks(stats.overdueTaskList);

        const tbody = document.getElementById("categoryStatsBody");
        if (!stats.tasksPerCategory || stats.tasksPerCategory.length === 0) {
            tbody.innerHTML = `<tr><td colspan="4" style="color:var(--muted);">No categories found.</td></tr>`;
        } else {
            tbody.innerHTML = stats.tasksPerCategory
                .map(entry => {
                    const remaining = entry.taskCount - entry.completedCount;
                    return `
                        <tr>
                            <td><span class="category-pill">${escapeHtml(entry.categoryName)}</span></td>
                            <td><strong>${entry.taskCount}</strong></td>
                            <td>${entry.completedCount}</td>
                            <td>${remaining}</td>
                        </tr>
                    `;
                })
                .join("");
        }

        if (showSuccessToast) {
            showBanner("Statistics refreshed from Java backend.", "success");
        }
    } catch (err) {
        showBanner(err.message, "error", true);
    } finally {
        refreshBtn.disabled = false;
        refreshBtn.textContent = "Refresh Statistics";
    }
}

refreshBtn.addEventListener("click", () => loadStatistics(true));
loadStatistics(false);