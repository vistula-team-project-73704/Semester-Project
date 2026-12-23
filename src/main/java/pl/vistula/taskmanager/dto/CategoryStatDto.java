package pl.vistula.taskmanager.dto;

public record CategoryStatDto(
        Long categoryId,
        String categoryName,
        long taskCount,
        long completedCount
) {
}
