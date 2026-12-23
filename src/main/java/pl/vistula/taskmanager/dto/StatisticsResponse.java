package pl.vistula.taskmanager.dto;

import pl.vistula.taskmanager.model.Priority;

import java.util.List;
import java.util.Map;

public record StatisticsResponse(
        long totalTasks,
        long completedTasks,
        long incompleteTasks,
        double completionPercentage,
        List<CategoryStatDto> tasksPerCategory,
        long overdueTasks,
        Map<Priority, Long> tasksByPriority,
        List<TaskResponse> overdueTaskList
) {
}