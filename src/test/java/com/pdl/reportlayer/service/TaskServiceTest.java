package com.pdl.reportlayer.service;

import com.pdl.reportlayer.exception.BusinessException;
import com.pdl.reportlayer.model.Task;
import com.pdl.reportlayer.model.enums.TaskPriority;
import com.pdl.reportlayer.model.enums.TaskStatus;
import com.pdl.reportlayer.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("TaskService Tests")
class TaskServiceTest {

    @Mock
    private TaskRepository taskRepository;

    private TaskServiceImpl taskService;

    @BeforeEach
    void setUp() {
        taskService = new TaskServiceImpl(taskRepository);
    }

    private Task createTask(TaskStatus status) {
        return Task.builder()
            .id(UUID.randomUUID())
            .title("Test Task")
            .description("A test task")
            .status(status)
            .priority(TaskPriority.MEDIUM)
            .dueDate(LocalDate.now().plusDays(7))
            .assignedTo("user@example.com")
            .active(true)
            .deleted(false)
            .build();
    }

    @Nested
    @DisplayName("findByStatus")
    class FindByStatus {

        @Test
        @DisplayName("should return tasks filtered by status")
        void shouldReturnTasksFilteredByStatus() {
            // Given
            Pageable pageable = PageRequest.of(0, 10);
            Task task = createTask(TaskStatus.TODO);
            Page<Task> expectedPage = new PageImpl<>(List.of(task));

            when(taskRepository.findByStatus(TaskStatus.TODO, pageable))
                .thenReturn(expectedPage);

            // When
            Page<Task> result = taskService.findByStatus(TaskStatus.TODO, pageable);

            // Then
            assertThat(result.getContent()).hasSize(1);
            assertThat(result.getContent().get(0).getStatus()).isEqualTo(TaskStatus.TODO);
            verify(taskRepository).findByStatus(TaskStatus.TODO, pageable);
        }
    }

    @Nested
    @DisplayName("findByAssignedTo")
    class FindByAssignedTo {

        @Test
        @DisplayName("should return tasks filtered by assignee")
        void shouldReturnTasksFilteredByAssignee() {
            // Given
            Pageable pageable = PageRequest.of(0, 10);
            Task task = createTask(TaskStatus.IN_PROGRESS);
            Page<Task> expectedPage = new PageImpl<>(List.of(task));

            when(taskRepository.findByAssignedTo("user@example.com", pageable))
                .thenReturn(expectedPage);

            // When
            Page<Task> result = taskService.findByAssignedTo("user@example.com", pageable);

            // Then
            assertThat(result.getContent()).hasSize(1);
            assertThat(result.getContent().get(0).getAssignedTo()).isEqualTo("user@example.com");
            verify(taskRepository).findByAssignedTo("user@example.com", pageable);
        }
    }

    @Nested
    @DisplayName("updateStatus")
    class UpdateStatus {

        @Test
        @DisplayName("should update status from TODO to IN_PROGRESS")
        void shouldUpdateStatusFromTodoToInProgress() {
            // Given
            Task task = createTask(TaskStatus.TODO);
            UUID taskId = task.getId();

            when(taskRepository.findByIdAndNotDeleted(taskId))
                .thenReturn(Optional.of(task));
            when(taskRepository.save(any(Task.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

            // When
            Task result = taskService.updateStatus(taskId, TaskStatus.IN_PROGRESS);

            // Then
            assertThat(result.getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);
            verify(taskRepository).save(task);
        }

        @Test
        @DisplayName("should throw exception when transitioning from CANCELLED")
        void shouldThrowExceptionWhenTransitioningFromCancelled() {
            // Given
            Task task = createTask(TaskStatus.CANCELLED);
            UUID taskId = task.getId();

            when(taskRepository.findByIdAndNotDeleted(taskId))
                .thenReturn(Optional.of(task));

            // When & Then
            assertThatThrownBy(() -> taskService.updateStatus(taskId, TaskStatus.TODO))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("CANCELLED");
        }

        @Test
        @DisplayName("should throw exception when DONE task transitions to non-CANCELLED")
        void shouldThrowExceptionWhenDoneTransitionsToNonCancelled() {
            // Given
            Task task = createTask(TaskStatus.DONE);
            UUID taskId = task.getId();

            when(taskRepository.findByIdAndNotDeleted(taskId))
                .thenReturn(Optional.of(task));

            // When & Then
            assertThatThrownBy(() -> taskService.updateStatus(taskId, TaskStatus.IN_PROGRESS))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Completed tasks");
        }

        @Test
        @DisplayName("should allow DONE to CANCELLED transition")
        void shouldAllowDoneToCancelledTransition() {
            // Given
            Task task = createTask(TaskStatus.DONE);
            UUID taskId = task.getId();

            when(taskRepository.findByIdAndNotDeleted(taskId))
                .thenReturn(Optional.of(task));
            when(taskRepository.save(any(Task.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

            // When
            Task result = taskService.updateStatus(taskId, TaskStatus.CANCELLED);

            // Then
            assertThat(result.getStatus()).isEqualTo(TaskStatus.CANCELLED);
        }

        @Test
        @DisplayName("should throw exception when task not found")
        void shouldThrowExceptionWhenTaskNotFound() {
            // Given
            UUID taskId = UUID.randomUUID();

            when(taskRepository.findByIdAndNotDeleted(taskId))
                .thenReturn(Optional.empty());

            // When & Then
            assertThatThrownBy(() -> taskService.updateStatus(taskId, TaskStatus.IN_PROGRESS))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("not found");
        }
    }
}
