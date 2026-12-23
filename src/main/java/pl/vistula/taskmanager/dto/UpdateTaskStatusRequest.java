package pl.vistula.taskmanager.dto;

import jakarta.validation.constraints.NotNull;

public record UpdateTaskStatusRequest(
        @NotNull(message = "Completed status is required")
        Boolean completed
) {
}
