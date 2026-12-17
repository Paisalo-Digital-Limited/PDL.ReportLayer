package com.pdl.reportlayer.controller;

import com.pdl.reportlayer.dto.request.CreateTaskRequest;
import com.pdl.reportlayer.dto.request.UpdateTaskRequest;
import com.pdl.reportlayer.dto.response.ApiResponse;
import com.pdl.reportlayer.dto.response.PagedData;
import com.pdl.reportlayer.dto.response.TaskResponse;
import com.pdl.reportlayer.mapper.TaskMapper;
import com.pdl.reportlayer.model.Task;
import com.pdl.reportlayer.model.enums.TaskStatus;
import com.pdl.reportlayer.service.TaskService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@Validated
@RequiredArgsConstructor
@RequestMapping("/api/v1/tasks")
@Tag(name = "Tasks", description = "Example template API. Replace this with report endpoints.")
public class TaskController {

    private final TaskService taskService;
    private final TaskMapper taskMapper;

    @PostMapping
    @Operation(summary = "Create a task")
    public ResponseEntity<ApiResponse<TaskResponse>> create(@Valid @RequestBody CreateTaskRequest request) {
        Task entity = taskMapper.toEntity(request);
        if (entity.getPriority() == null) {
            entity.setPriority(com.pdl.reportlayer.model.enums.TaskPriority.MEDIUM);
        }
        Task created = taskService.create(entity);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(taskMapper.toResponse(created), "Task created"));
    }

    @GetMapping
    @Operation(summary = "List tasks")
    public ResponseEntity<ApiResponse<PagedData<TaskResponse>>> list(
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) String assignedTo,
            @PageableDefault(size = 20) Pageable pageable) {
        Page<Task> page;
        if (status != null) {
            page = taskService.findByStatus(status, pageable);
        } else if (assignedTo != null && !assignedTo.isBlank()) {
            page = taskService.findByAssignedTo(assignedTo, pageable);
        } else {
            page = taskService.findAll(pageable);
        }
        return ResponseEntity.ok(ApiResponse.paged(PagedData.from(page, taskMapper::toResponse)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a task by id")
    public ResponseEntity<ApiResponse<TaskResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(taskMapper.toResponse(taskService.getById(id))));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a task")
    public ResponseEntity<ApiResponse<TaskResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateTaskRequest request) {
        Task existing = taskService.getById(id);
        if (request.getStatus() != null && request.getStatus() != existing.getStatus()) {
            existing = taskService.updateStatus(id, request.getStatus());
        }
        if (request.getTitle() != null) {
            existing.setTitle(request.getTitle());
        }
        if (request.getDescription() != null) {
            existing.setDescription(request.getDescription());
        }
        if (request.getPriority() != null) {
            existing.setPriority(request.getPriority());
        }
        if (request.getDueDate() != null) {
            existing.setDueDate(request.getDueDate());
        }
        if (request.getAssignedTo() != null) {
            existing.setAssignedTo(request.getAssignedTo());
        }
        Task updated = taskService.update(id, existing);
        return ResponseEntity.ok(ApiResponse.success(taskMapper.toResponse(updated), "Task updated"));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Update task status")
    public ResponseEntity<ApiResponse<TaskResponse>> updateStatus(
            @PathVariable UUID id,
            @RequestParam TaskStatus status) {
        Task updated = taskService.updateStatus(id, status);
        return ResponseEntity.ok(ApiResponse.success(taskMapper.toResponse(updated), "Task status updated"));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Soft-delete a task")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        taskService.softDeleteById(id);
        return ResponseEntity.ok(ApiResponse.success("Task deleted"));
    }
}
