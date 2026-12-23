package pl.vistula.taskmanager.service;

import org.springframework.stereotype.Service;
import pl.vistula.taskmanager.dto.CategoryStatDto;
import pl.vistula.taskmanager.dto.StatisticsResponse;
import pl.vistula.taskmanager.model.Category;
import pl.vistula.taskmanager.model.Task;
import pl.vistula.taskmanager.repository.DataStore;

import java.util.List;

@Service
public class StatisticsService {

    private final DataStore dataStore;

    public StatisticsService(DataStore dataStore) {
        this.dataStore = dataStore;
    }

    public StatisticsResponse getStatistics() {
        List<Category> categories = dataStore.findAllCategories();
        List<Task> tasks = dataStore.findAllTasks();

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

        return new StatisticsResponse(
                totalTasks,
                completedTasks,
                incompleteTasks,
                completionPercentage,
                categoryStats
        );
    }
}
