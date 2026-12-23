package pl.vistula.taskmanager.repository;

import pl.vistula.taskmanager.model.Category;
import pl.vistula.taskmanager.model.Task;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

public interface DataStore {

    List<Category> findAllCategories();

    Optional<Category> findCategoryById(Long id);

    boolean existsCategoryByNameIgnoreCase(String name);

    Category saveCategory(Category category);

    boolean deleteCategoryById(Long id);

    List<Task> findAllTasks();

    Optional<Task> findTaskById(Long id);

    boolean existsTaskByCategoryId(Long categoryId);

    Task saveTask(Task task);

    boolean deleteTaskById(Long id);

    Path getStoragePath();
}
