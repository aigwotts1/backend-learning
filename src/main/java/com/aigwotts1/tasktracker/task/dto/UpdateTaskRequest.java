package com.aigwotts1.tasktracker.task.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateTaskRequest(
        @Schema(example = "Practice API testing") @NotBlank @Size(max = 120) String title,
        @Schema(description = "Required; false reopens a completed task", example = "false") @NotNull Boolean completed) {
}
