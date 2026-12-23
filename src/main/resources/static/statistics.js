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
