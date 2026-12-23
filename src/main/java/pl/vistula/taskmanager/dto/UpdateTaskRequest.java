package pl.vistula.taskmanager.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import pl.vistula.taskmanager.model.Priority;

import java.time.LocalDate;

public record UpdateTaskRequest(
        @NotBlank(message = "Task title is required")
        @Size(min = 2, max = 120, message = "Task title must be between 2 and 120 characters")
        String title,

        @Size(max = 500, message = "Description cannot exceed 500 characters")
        String description,

        @NotNull(message = "Category ID is required")
        Long categoryId,

        @NotNull(message = "Completed flag is required")
        Boolean completed,

        Priority priority,

        LocalDate dueDate
) {
}
