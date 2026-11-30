package com.aigwotts1.tasktracker.task.dto;



import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateTaskRequest(
        //Bean Validation annotations in Java
        @Schema(description = "Task title; must contain non-whitespace text", example = "Learn Swagger UI") @NotBlank @Size(max = 120) String title) {
}
