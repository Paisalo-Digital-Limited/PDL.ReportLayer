package com.pdl.reportlayer.service;

import com.pdl.reportlayer.model.Task;
import com.pdl.reportlayer.model.enums.TaskStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface TaskService extends BaseService<Task, UUID> {

    Page<Task> findByStatus(TaskStatus status, Pageable pageable);

    Page<Task> findByAssignedTo(String assignedTo, Pageable pageable);

    Task updateStatus(UUID id, TaskStatus newStatus);
}
