package pl.vistula.taskmanager.service;

import org.springframework.stereotype.Service;
import pl.vistula.taskmanager.dto.CreateCategoryRequest;
import pl.vistula.taskmanager.exception.ConflictException;
import pl.vistula.taskmanager.exception.ResourceNotFoundException;
import pl.vistula.taskmanager.model.Category;
import pl.vistula.taskmanager.repository.DataStore;

import java.util.List;

@Service
public class CategoryService {

    private final DataStore dataStore;

    public CategoryService(DataStore dataStore) {
        this.dataStore = dataStore;
    }

    public List<Category> getAllCategories() {
        return dataStore.findAllCategories();
    }

    public Category getCategoryById(Long id) {
        return dataStore.findCategoryById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category with id " + id + " not found"));
    }

    public Category createCategory(CreateCategoryRequest request) {
        String normalizedName = request.name().trim();
        if (dataStore.existsCategoryByNameIgnoreCase(normalizedName)) {
            throw new ConflictException("Category \"" + normalizedName + "\" already exists");
        }
        return dataStore.saveCategory(new Category(null, normalizedName));
    }

    public void deleteCategory(Long id) {
        getCategoryById(id);
        if (dataStore.existsTaskByCategoryId(id)) {
            throw new ConflictException("Cannot delete category with id " + id + " because it still has tasks assigned");
        }
        dataStore.deleteCategoryById(id);
    }
}
