package pl.vistula.taskmanager.service;

import org.springframework.stereotype.Service;
import pl.vistula.taskmanager.dto.CreateTaskRequest;
import pl.vistula.taskmanager.dto.TaskResponse;
import pl.vistula.taskmanager.dto.UpdateTaskRequest;
import pl.vistula.taskmanager.exception.ResourceNotFoundException;
import pl.vistula.taskmanager.model.Category;
import pl.vistula.taskmanager.model.Priority;
import pl.vistula.taskmanager.model.Task;
import pl.vistula.taskmanager.repository.DataStore;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class TaskService {

    private final DataStore dataStore;

    public TaskService(DataStore dataStore) {
        this.dataStore = dataStore;
    }

    public List<TaskResponse> getTasks(Long categoryId, Boolean completed, Priority priority, String search) {
        Map<Long, String> categoryNames = buildCategoryNameMap();
        String keyword = (search != null && !search.isBlank()) ? search.trim().toLowerCase() : null;

        return dataStore.findAllTasks().stream()
                .filter(task -> categoryId == null || categoryId.equals(task.getCategoryId()))
                .filter(task -> completed == null || task.isCompleted() == completed)
                .filter(task -> priority == null || task.getPriority() == priority)
                .filter(task -> keyword == null
                        || (task.getTitle() != null && task.getTitle().toLowerCase().contains(keyword))
                        || (task.getDescription() != null && task.getDescription().toLowerCase().contains(keyword)))
                .map(task -> toResponse(task, categoryNames))
                .toList();
    }

    public String exportTasksAsCsv(Long categoryId, Boolean completed, Priority priority, String search) {
        List<TaskResponse> tasks = getTasks(categoryId, completed, priority, search);
        StringBuilder csv = new StringBuilder();
        csv.append("id,title,description,category,priority,completed,dueDate\n");

        for (TaskResponse task : tasks) {
            csv.append(task.id() != null ? task.id() : "").append(",")
                    .append(escapeCsv(task.title())).append(",")
                    .append(escapeCsv(task.description())).append(",")
                    .append(escapeCsv(task.categoryName())).append(",")
                    .append(task.priority() != null ? task.priority().name() : "").append(",")
                    .append(task.completed()).append(",")
                    .append(task.dueDate() != null ? task.dueDate().toString() : "")
                    .append("\n");
        }
        return csv.toString();
    }

    public TaskResponse getTaskById(Long id) {
        Task task = dataStore.findTaskById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task with id " + id + " not found"));
        return toResponse(task, buildCategoryNameMap());
    }

    public TaskResponse createTask(CreateTaskRequest request) {
        Category category = dataStore.findCategoryById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category with id " + request.categoryId() + " not found"));

        Instant now = Instant.now();
        String description = normalizeOptionalText(request.description());
        Priority priority = request.priority() != null ? request.priority() : Priority.MEDIUM;

        Task task = new Task(
                null,
                request.title().trim(),
                description,
                false,
                priority,
                request.dueDate(),
                category.getId(),
                now,
                now
        );
        Task saved = dataStore.saveTask(task);
        return toResponse(saved, Map.of(category.getId(), category.getName()));
    }

    public TaskResponse updateTask(Long id, UpdateTaskRequest request) {
        Task existing = dataStore.findTaskById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task with id " + id + " not found"));
        Category category = dataStore.findCategoryById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category with id " + request.categoryId() + " not found"));

        existing.setTitle(request.title().trim());
        existing.setDescription(normalizeOptionalText(request.description()));
        existing.setCategoryId(category.getId());
        existing.setCompleted(Boolean.TRUE.equals(request.completed()));
        existing.setPriority(request.priority() != null ? request.priority() : Priority.MEDIUM);
        existing.setDueDate(request.dueDate());
        existing.setUpdatedAt(Instant.now());

        Task updated = dataStore.saveTask(existing);
        return toResponse(updated, Map.of(category.getId(), category.getName()));
    }

    public TaskResponse updateTaskStatus(Long id, boolean completed) {
        Task existing = dataStore.findTaskById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task with id " + id + " not found"));
        existing.setCompleted(completed);
        existing.setUpdatedAt(Instant.now());
        Task updated = dataStore.saveTask(existing);
        return toResponse(updated, buildCategoryNameMap());
    }

    public void deleteTask(Long id) {
        if (!dataStore.deleteTaskById(id)) {
            throw new ResourceNotFoundException("Task with id " + id + " not found");
        }
    }

    private Map<Long, String> buildCategoryNameMap() {
        return dataStore.findAllCategories().stream()
                .collect(Collectors.toMap(Category::getId, Category::getName));
    }

    private String normalizeOptionalText(String text) {
        if (text == null) {
            return null;
        }
        String trimmed = text.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String escapeCsv(String value) {
        if (value == null) {
            return "";
        }
        boolean needsQuotes = value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r");
        String escaped = value.replace("\"", "\"\"");
        return needsQuotes ? "\"" + escaped + "\"" : escaped;
    }

    private TaskResponse toResponse(Task task, Map<Long, String> categoryNames) {
        String categoryName = categoryNames.getOrDefault(task.getCategoryId(), "Uncategorized");
        return new TaskResponse(
                task.getId(),
                task.getTitle(),
                task.getDescription(),
                task.isCompleted(),
                task.getPriority() != null ? task.getPriority() : Priority.MEDIUM,
                task.getDueDate(),
                task.getCategoryId(),
                categoryName,
                task.getCreatedAt(),
                task.getUpdatedAt()
        );
    }
}