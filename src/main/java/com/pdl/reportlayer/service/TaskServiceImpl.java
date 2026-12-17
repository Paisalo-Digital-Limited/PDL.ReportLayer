package com.pdl.reportlayer.service;

import com.pdl.reportlayer.exception.BusinessException;
import com.pdl.reportlayer.exception.ErrorCode;
import com.pdl.reportlayer.model.Task;
import com.pdl.reportlayer.model.enums.TaskStatus;
import com.pdl.reportlayer.repository.TaskRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class TaskServiceImpl extends BaseServiceImpl<Task, UUID> implements TaskService {

    private final TaskRepository taskRepository;

    public TaskServiceImpl(TaskRepository taskRepository) {
        super(taskRepository, "Task");
        this.taskRepository = taskRepository;
    }

    @Override
    public Page<Task> findByStatus(TaskStatus status, Pageable pageable) {
        return taskRepository.findByStatus(status, pageable);
    }

    @Override
    public Page<Task> findByAssignedTo(String assignedTo, Pageable pageable) {
        return taskRepository.findByAssignedTo(assignedTo, pageable);
    }

    @Override
    @Transactional
    public Task updateStatus(UUID id, TaskStatus newStatus) {
        Task task = getById(id);

        TaskStatus currentStatus = task.getStatus();
        validateStatusTransition(currentStatus, newStatus);

        task.setStatus(newStatus);

        log.withEvent("task_status_updated")
            .with("taskId", id)
            .with("from", currentStatus)
            .with("to", newStatus)
            .info("Task status updated");

        return repository.save(task);
    }

    private void validateStatusTransition(TaskStatus from, TaskStatus to) {
        if (from == TaskStatus.CANCELLED) {
            throw new BusinessException(ErrorCode.INVALID_STATE_TRANSITION,
                    "Cannot transition from CANCELLED status");
        }
        if (from == TaskStatus.DONE && to != TaskStatus.CANCELLED) {
            throw new BusinessException(ErrorCode.INVALID_STATE_TRANSITION,
                    "Completed tasks can only be cancelled");
        }
    }
}
