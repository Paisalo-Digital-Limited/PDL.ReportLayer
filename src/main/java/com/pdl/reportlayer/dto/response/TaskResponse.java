package com.pdl.reportlayer.dto.response;

import com.pdl.reportlayer.model.enums.TaskPriority;
import com.pdl.reportlayer.model.enums.TaskStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaskResponse {

    private UUID id;
    private String title;
    private String description;
    private TaskStatus status;
    private TaskPriority priority;
    private LocalDate dueDate;
    private String assignedTo;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
