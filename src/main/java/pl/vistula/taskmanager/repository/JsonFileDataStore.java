package pl.vistula.taskmanager.repository;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;
import pl.vistula.taskmanager.config.StorageProperties;
import pl.vistula.taskmanager.model.Category;
import pl.vistula.taskmanager.model.DataSnapshot;
import pl.vistula.taskmanager.model.Priority;
import pl.vistula.taskmanager.model.Task;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Thread-safe in-memory cache backed by an atomic JSON file on disk.
 * Reads are served directly from memory; writes update the cache and flush to JSON.
 */
@Repository
public class JsonFileDataStore implements DataStore {

    private static final Logger log = LoggerFactory.getLogger(JsonFileDataStore.class);

    private final ObjectMapper objectMapper;
    private final Path storagePath;
    private final ReadWriteLock lock = new ReentrantReadWriteLock();

    private final Map<Long, Category> categoryCache = new LinkedHashMap<>();
    private final Map<Long, Task> taskCache = new LinkedHashMap<>();
    private long nextCategoryId = 1;
    private long nextTaskId = 1;

    public JsonFileDataStore(ObjectMapper objectMapper, StorageProperties properties) {
        this.objectMapper = objectMapper.copy().enable(SerializationFeature.INDENT_OUTPUT);
        this.storagePath = Path.of(properties.getFilePath()).toAbsolutePath().normalize();
    }

    @PostConstruct
    public void initialize() {
        lock.writeLock().lock();
        try {
            if (Files.exists(storagePath) && Files.size(storagePath) > 0) {
                loadFromDisk();
                log.info("Loaded {} categories and {} tasks from {}", categoryCache.size(), taskCache.size(), storagePath);
            } else {
                seedDefaultData();
                persistToDisk();
                log.info("Initialized JSON data store with seed data at {}", storagePath);
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to initialize JSON file storage at " + storagePath, ex);
        } finally {
            lock.writeLock().unlock();
        }
    }

    private void loadFromDisk() throws IOException {
        DataSnapshot snapshot = objectMapper.readValue(storagePath.toFile(), DataSnapshot.class);
        categoryCache.clear();
        taskCache.clear();

        long maxCatId = 0;
        for (Category c : snapshot.getCategories()) {
            categoryCache.put(c.getId(), copyCategory(c));
            if (c.getId() != null && c.getId() > maxCatId) {
                maxCatId = c.getId();
            }
        }

        long maxTaskId = 0;
        for (Task t : snapshot.getTasks()) {
            taskCache.put(t.getId(), copyTask(t));
            if (t.getId() != null && t.getId() > maxTaskId) {
                maxTaskId = t.getId();
            }
        }

        nextCategoryId = Math.max(snapshot.getNextCategoryId(), maxCatId + 1);
        nextTaskId = Math.max(snapshot.getNextTaskId(), maxTaskId + 1);
    }

    private void seedDefaultData() {
        Instant now = Instant.now();
        Category university = new Category(nextCategoryId++, "University");
        Category work = new Category(nextCategoryId++, "Work");
        Category personal = new Category(nextCategoryId++, "Personal");
        categoryCache.put(university.getId(), university);
        categoryCache.put(work.getId(), work);
        categoryCache.put(personal.getId(), personal);

        List<Task> starterTasks = List.of(
                new Task(nextTaskId++, "Finalize Semester Project REST API",
                        "Verify Java 21 endpoints, Bean Validation, and JUnit integration tests",
                        false, Priority.HIGH, LocalDate.now().plusDays(3), university.getId(), now, now),
                new Task(nextTaskId++, "Coordinate Partner Pull Requests",
                        "Review search/export PR and priority analytics PR from teammate 73206",
                        false, Priority.MEDIUM, LocalDate.now().plusDays(5), university.getId(), now, now),
                new Task(nextTaskId++, "Prepare Deployment Pipeline",
                        "Verify Dockerfile build and public Render deployment health check",
                        true, Priority.HIGH, LocalDate.now().minusDays(1), work.getId(), now, now),
                new Task(nextTaskId++, "Evening Gym & Swimming",
                        "45 min strength training + 20 min swim",
                        false, Priority.LOW, LocalDate.now().plusDays(2), personal.getId(), now, now)
        );
        for (Task task : starterTasks) {
            taskCache.put(task.getId(), task);
        }
    }

    private void persistToDisk() {
        try {
            Path parent = storagePath.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            DataSnapshot snapshot = new DataSnapshot();
            snapshot.setNextCategoryId(nextCategoryId);
            snapshot.setNextTaskId(nextTaskId);
            snapshot.setCategories(new ArrayList<>(categoryCache.values()));
            snapshot.setTasks(new ArrayList<>(taskCache.values()));

            Path tempFile = storagePath.resolveSibling(storagePath.getFileName() + ".tmp");
            objectMapper.writeValue(tempFile.toFile(), snapshot);
            Files.move(tempFile, storagePath, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException ex) {
            // Fallback if filesystem does not support ATOMIC_MOVE
            try {
                Path tempFile = storagePath.resolveSibling(storagePath.getFileName() + ".tmp");
                if (Files.exists(tempFile)) {
                    Files.move(tempFile, storagePath, StandardCopyOption.REPLACE_EXISTING);
                    return;
                }
            } catch (IOException fallbackEx) {
                ex.addSuppressed(fallbackEx);
            }
            throw new IllegalStateException("Failed to persist data to " + storagePath, ex);
        }
    }

    @Override
    public List<Category> findAllCategories() {
        lock.readLock().lock();
        try {
            return categoryCache.values().stream()
                    .sorted(Comparator.comparing(Category::getId))
                    .map(this::copyCategory)
                    .toList();
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public Optional<Category> findCategoryById(Long id) {
        lock.readLock().lock();
        try {
            Category c = categoryCache.get(id);
            return c == null ? Optional.empty() : Optional.of(copyCategory(c));
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public boolean existsCategoryByNameIgnoreCase(String name) {
        lock.readLock().lock();
        try {
            return categoryCache.values().stream()
                    .anyMatch(c -> c.getName().equalsIgnoreCase(name));
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public Category saveCategory(Category category) {
        lock.writeLock().lock();
        try {
            Category stored = copyCategory(category);
            if (stored.getId() == null) {
                stored.setId(nextCategoryId++);
            }
            categoryCache.put(stored.getId(), stored);
            persistToDisk();
            return copyCategory(stored);
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public boolean deleteCategoryById(Long id) {
        lock.writeLock().lock();
        try {
            if (categoryCache.remove(id) == null) {
                return false;
            }
            persistToDisk();
            return true;
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public List<Task> findAllTasks() {
        lock.readLock().lock();
        try {
            return taskCache.values().stream()
                    .sorted(Comparator.comparing(Task::getId).reversed())
                    .map(this::copyTask)
                    .toList();
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public Optional<Task> findTaskById(Long id) {
        lock.readLock().lock();
        try {
            Task t = taskCache.get(id);
            return t == null ? Optional.empty() : Optional.of(copyTask(t));
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public boolean existsTaskByCategoryId(Long categoryId) {
        lock.readLock().lock();
        try {
            return taskCache.values().stream()
                    .anyMatch(t -> categoryId.equals(t.getCategoryId()));
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public Task saveTask(Task task) {
        lock.writeLock().lock();
        try {
            Task stored = copyTask(task);
            if (stored.getId() == null) {
                stored.setId(nextTaskId++);
            }
            taskCache.put(stored.getId(), stored);
            persistToDisk();
            return copyTask(stored);
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public boolean deleteTaskById(Long id) {
        lock.writeLock().lock();
        try {
            if (taskCache.remove(id) == null) {
                return false;
            }
            persistToDisk();
            return true;
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public Path getStoragePath() {
        return storagePath;
    }

    private Category copyCategory(Category c) {
        return new Category(c.getId(), c.getName());
    }

    private Task copyTask(Task t) {
        return new Task(
                t.getId(),
                t.getTitle(),
                t.getDescription(),
                t.isCompleted(),
                t.getPriority(),
                t.getDueDate(),
                t.getCategoryId(),
                t.getCreatedAt(),
                t.getUpdatedAt()
        );
    }
}
