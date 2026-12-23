package pl.vistula.taskmanager.repository;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pl.vistula.taskmanager.config.StorageProperties;
import pl.vistula.taskmanager.model.Category;
import pl.vistula.taskmanager.model.Priority;
import pl.vistula.taskmanager.model.Task;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class JsonFileDataStoreTest {

    @TempDir
    Path tempDir;

    private ObjectMapper createMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        return mapper;
    }

    @Test
    void seedsDefaultDataAndPersistsChangesAcrossReload() {
        Path file = tempDir.resolve("tasks-cache.json");
        StorageProperties props = new StorageProperties();
        props.setFilePath(file.toString());

        JsonFileDataStore firstStore = new JsonFileDataStore(createMapper(), props);
        firstStore.initialize();

        assertThat(Files.exists(file)).isTrue();
        assertThat(firstStore.findAllCategories()).hasSize(3);
        assertThat(firstStore.findAllTasks()).hasSize(4);

        Category createdCategory = firstStore.saveCategory(new Category(null, "Exams"));
        Task createdTask = firstStore.saveTask(new Task(
                null,
                "Study Distributed Systems",
                "Review REST and caching patterns",
                false,
                Priority.HIGH,
                LocalDate.of(2027, 1, 10),
                createdCategory.getId(),
                Instant.now(),
                Instant.now()
        ));

        // Reload from disk using a fresh store instance to prove JSON persistence
        JsonFileDataStore reloadedStore = new JsonFileDataStore(createMapper(), props);
        reloadedStore.initialize();

        assertThat(reloadedStore.findCategoryById(createdCategory.getId()))
                .isPresent()
                .get()
                .extracting(Category::getName)
                .isEqualTo("Exams");

        assertThat(reloadedStore.findTaskById(createdTask.getId()))
                .isPresent()
                .get()
                .extracting(Task::getTitle, Task::getPriority)
                .containsExactly("Study Distributed Systems", Priority.HIGH);
    }
}
