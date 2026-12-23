package pl.vistula.taskmanager.service;

import org.springframework.stereotype.Service;
import pl.vistula.taskmanager.dto.CategoryStatDto;
import pl.vistula.taskmanager.dto.StatisticsResponse;
import pl.vistula.taskmanager.dto.TaskResponse;
import pl.vistula.taskmanager.model.Category;
import pl.vistula.taskmanager.model.Priority;
import pl.vistula.taskmanager.model.Task;
import pl.vistula.taskmanager.repository.DataStore;

import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class StatisticsService {

    private final DataStore dataStore;

    public StatisticsService(DataStore dataStore) {
        this.dataStore = dataStore;
    }

    public StatisticsResponse getStatistics() {
        List<Category> categories = dataStore.findAllCategories();
        List<Task> tasks = dataStore.findAllTasks();

        Map<Long, String> categoryNames = categories.stream()
                .collect(Collectors.toMap(Category::getId, Category::getName));

        long totalTasks = tasks.size();
        long completedTasks = tasks.stream().filter(Task::isCompleted).count();
        long incompleteTasks = totalTasks - completedTasks;
        double completionPercentage = totalTasks == 0
                ? 0.0
                : Math.round(((double) completedTasks / totalTasks) * 1000.0) / 10.0;

        List<CategoryStatDto> categoryStats = categories.stream()
                .map(cat -> {
                    long count = tasks.stream()
                            .filter(t -> cat.getId().equals(t.getCategoryId()))
                            .count();
                    long completedCount = tasks.stream()
                            .filter(t -> cat.getId().equals(t.getCategoryId()) && t.isCompleted())
                            .count();
                    return new CategoryStatDto(cat.getId(), cat.getName(), count, completedCount);
                })
                .toList();

        // Guaranteed keys for HIGH, MEDIUM, LOW defaulting to 0
        Map<Priority, Long> tasksByPriority = new EnumMap<>(Priority.class);
        for (Priority p : Priority.values()) {
            tasksByPriority.put(p, 0L);
        }
        for (Task task : tasks) {
            Priority p = task.getPriority() != null ? task.getPriority() : Priority.MEDIUM;
            tasksByPriority.put(p, tasksByPriority.get(p) + 1);
        }

        // Overdue: incomplete tasks with dueDate strictly before today
        LocalDate today = LocalDate.now();
        List<TaskResponse> overdueTaskList = tasks.stream()
                .filter(t -> !t.isCompleted() && t.getDueDate() != null && t.getDueDate().isBefore(today))
                .map(t -> new TaskResponse(
                        t.getId(),
                        t.getTitle(),
                        t.getDescription(),
                        t.isCompleted(),
                        t.getPriority() != null ? t.getPriority() : Priority.MEDIUM,
                        t.getDueDate(),
                        t.getCategoryId(),
                        categoryNames.getOrDefault(t.getCategoryId(), "Uncategorized"),
                        t.getCreatedAt(),
                        t.getUpdatedAt()
                ))
                .toList();

        long overdueTasks = overdueTaskList.size();

        return new StatisticsResponse(
                totalTasks,
                completedTasks,
                incompleteTasks,
                completionPercentage,
                categoryStats,
                overdueTasks,
                tasksByPriority,
                overdueTaskList
        );
    }
}