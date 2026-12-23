package pl.vistula.taskmanager.model;

import java.util.ArrayList;
import java.util.List;

public class DataSnapshot {

    private long nextCategoryId = 1;
    private long nextTaskId = 1;
    private List<Category> categories = new ArrayList<>();
    private List<Task> tasks = new ArrayList<>();

    public DataSnapshot() {
    }

    public long getNextCategoryId() {
        return nextCategoryId;
    }

    public void setNextCategoryId(long nextCategoryId) {
        this.nextCategoryId = nextCategoryId;
    }

    public long getNextTaskId() {
        return nextTaskId;
    }

    public void setNextTaskId(long nextTaskId) {
        this.nextTaskId = nextTaskId;
    }

    public List<Category> getCategories() {
        return categories;
    }

    public void setCategories(List<Category> categories) {
        this.categories = categories != null ? categories : new ArrayList<>();
    }

    public List<Task> getTasks() {
        return tasks;
    }

    public void setTasks(List<Task> tasks) {
        this.tasks = tasks != null ? tasks : new ArrayList<>();
    }
}
