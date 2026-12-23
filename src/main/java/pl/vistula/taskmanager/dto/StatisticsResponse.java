package pl.vistula.taskmanager.dto;

import java.util.List;

public record StatisticsResponse(
        long totalTasks,
        long completedTasks,
        long incompleteTasks,
        double completionPercentage,
        List<CategoryStatDto> tasksPerCategory
) {
}
