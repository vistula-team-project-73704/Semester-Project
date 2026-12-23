package pl.vistula.taskmanager.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pl.vistula.taskmanager.dto.CreateCategoryRequest;
import pl.vistula.taskmanager.dto.StatisticsResponse;
import pl.vistula.taskmanager.model.Category;
import pl.vistula.taskmanager.repository.DataStore;
import pl.vistula.taskmanager.service.CategoryService;
import pl.vistula.taskmanager.service.StatisticsService;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
public class CategoryAndSystemController {

    private final CategoryService categoryService;
    private final StatisticsService statisticsService;
    private final DataStore dataStore;

    public CategoryAndSystemController(
            CategoryService categoryService,
            StatisticsService statisticsService,
            DataStore dataStore
    ) {
        this.categoryService = categoryService;
        this.statisticsService = statisticsService;
        this.dataStore = dataStore;
    }

    @GetMapping("/api/categories")
    public List<Category> listCategories() {
        return categoryService.getAllCategories();
    }

    @PostMapping("/api/categories")
    @ResponseStatus(HttpStatus.CREATED)
    public Category createCategory(@Valid @RequestBody CreateCategoryRequest body) {
        return categoryService.createCategory(body);
    }

    @DeleteMapping("/api/categories/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCategory(@PathVariable Long id) {
        categoryService.deleteCategory(id);
    }

    @GetMapping("/api/statistics")
    public StatisticsResponse getStatistics() {
        return statisticsService.getStatistics();
    }

    @GetMapping("/api/health")
    public Map<String, Object> health() {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("status", "UP");
        status.put("timestamp", Instant.now());
        status.put("storage", "in-memory-cache + json-file");
        status.put("dataFile", dataStore.getStoragePath().getFileName().toString());
        status.put("categoriesCount", dataStore.findAllCategories().size());
        status.put("tasksCount", dataStore.findAllTasks().size());
        return status;
    }

    @GetMapping("/info.json")
    public Map<String, Object> appInfo() {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("studentId", "73704");
        info.put("studentName", "Ndayishimiye Birezi Prince");
        info.put("partnerStudentId", "73206");
        info.put("partnerName", "Lwandile Nonhle Sibanda");
        info.put("applicationName", "Vistula Task Manager — Semester Project");
        info.put("version", "2.0.0");
        info.put("backend", "Java 21 + Spring Boot 3");
        info.put("persistence", "In-Memory Cache synchronized with local JSON file");
        return info;
    }
}
