package com.aigwotts1.tasktracker.task.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/*Java Records, finalized in Java 16 via JEP 395,
 are a special type of class designed to act as immutable data carriers with minimal boilerplate.
 They allow you to define a pure data holder—like a Plain Old Java Object (POJO) .*/
public record Task(
        @Schema(description = "Database-generated task ID", example = "1") long id,
        @Schema(example = "Learn Swagger UI") String title,
        @Schema(example = "false") boolean completed) {
}
