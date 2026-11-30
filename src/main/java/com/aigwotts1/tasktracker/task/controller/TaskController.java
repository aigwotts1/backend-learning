package com.aigwotts1.tasktracker.task.controller;

import com.aigwotts1.tasktracker.task.dto.CreateTaskRequest;
import com.aigwotts1.tasktracker.task.dto.Task;
import com.aigwotts1.tasktracker.task.dto.UpdateTaskRequest;
import java.net.URI;
import com.aigwotts1.tasktracker.task.service.TaskService;


import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ProblemDetail;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

//Controller including REST Endpoints for the Task entity. It handles HTTP requests related to tasks, such as listing all tasks and creating a new task. The controller uses the TaskService to perform business logic and data access operations.
@Tag(name = "Tasks", description = "Manage tasks and publish completion events")
@RestController
@RequestMapping("/api/tasks")
public class TaskController {
    private final TaskService taskService;

    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    @Operation(summary = "List all tasks", description = "Returns tasks ordered by ID.")
    @GetMapping
    public List<Task> list() {
        return taskService.findAll();
    }

    @Operation(summary = "Create a task", description = "Creates an incomplete task and returns its URL in the Location header.")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Task created", content = @Content(schema = @Schema(implementation = Task.class))),
        @ApiResponse(responseCode = "400", description = "Missing, blank or overlong title", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    })
    @PostMapping
    public ResponseEntity<Task> create(@Valid @RequestBody CreateTaskRequest request) {
        Task task = taskService.create(request.title());
        return ResponseEntity.created(URI.create("/api/tasks/" + task.id())).body(task);
    }

    @Operation(summary = "Get a task by ID")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Task found", content = @Content(schema = @Schema(implementation = Task.class))),
        @ApiResponse(responseCode = "400", description = "ID is not a valid integer", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))),
        @ApiResponse(responseCode = "404", description = "Task does not exist", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    })
    @GetMapping("/{id}")
    public Task getById(@PathVariable long id) {
        return taskService.findById(id);
    }

    @Operation(summary = "Update a task", description = "Both title and completed are required. Set completed to false to reopen a task. A false-to-true transition publishes a Kafka event.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Task updated", content = @Content(schema = @Schema(implementation = Task.class))),
        @ApiResponse(responseCode = "400", description = "Invalid ID or request fields", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))),
        @ApiResponse(responseCode = "404", description = "Task does not exist", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    })
    @PutMapping("/{id}")
    public Task update(@PathVariable long id, @Valid @RequestBody UpdateTaskRequest request) {
        return taskService.update(id, request.title(), request.completed());
    }

    @Operation(summary = "Complete a task", description = "Marks the task complete and publishes an event after commit. Repeating completion without reopening does not publish another event. Kafka processing is asynchronous.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Task completed", content = @Content(schema = @Schema(implementation = Task.class))),
        @ApiResponse(responseCode = "400", description = "ID is not a valid integer", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))),
        @ApiResponse(responseCode = "404", description = "Task does not exist", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    })
    @PatchMapping("/{id}/complete")
    public Task complete(@PathVariable long id) {
        return taskService.complete(id);
    }

    @Operation(summary = "Delete a task")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Task deleted; response has no body", content = @Content),
        @ApiResponse(responseCode = "400", description = "ID is not a valid integer", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))),
        @ApiResponse(responseCode = "404", description = "Task does not exist", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable long id) {
        taskService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
