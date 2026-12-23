package pl.vistula.taskmanager.dto;

import pl.vistula.taskmanager.model.Priority;

import java.time.Instant;
import java.time.LocalDate;

public record TaskResponse(
        Long id,
        String title,
        String description,
        boolean completed,
        Priority priority,
        LocalDate dueDate,
        Long categoryId,
        String categoryName,
        Instant createdAt,
        Instant updatedAt
) {
}
