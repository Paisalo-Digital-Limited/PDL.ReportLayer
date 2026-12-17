package com.pdl.reportlayer.service;

import com.pdl.reportlayer.exception.BusinessException;
import com.pdl.reportlayer.exception.ErrorCode;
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

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("BaseServiceImpl via TaskServiceImpl")
class BaseServiceImplTest {

    @Mock
    private TaskRepository taskRepository;

    private TaskServiceImpl taskService;

    @BeforeEach
    void setUp() {
        taskService = new TaskServiceImpl(taskRepository);
    }

    private Task newTask(UUID id) {
        OffsetDateTime now = OffsetDateTime.now();
        return Task.builder()
            .id(id)
            .title("Sample task")
            .description("Description")
            .status(TaskStatus.TODO)
            .priority(TaskPriority.MEDIUM)
            .assignedTo("alice@example.com")
            .active(true)
            .deleted(false)
            .createdAt(now)
            .updatedAt(now)
            .createdBy("tester")
            .version(0L)
            .build();
    }

    @Nested
    @DisplayName("getById")
    class GetById {

        @Test
        @DisplayName("returns entity when present and not deleted")
        void returnsEntityWhenFound() {
            UUID id = UUID.randomUUID();
            Task task = newTask(id);
            when(taskRepository.findByIdAndNotDeleted(id)).thenReturn(Optional.of(task));

            Task result = taskService.getById(id);

            assertThat(result).isSameAs(task);
            verify(taskRepository).findByIdAndNotDeleted(id);
        }

        @Test
        @DisplayName("throws BusinessException when missing")
        void throwsWhenMissing() {
            UUID id = UUID.randomUUID();
            when(taskRepository.findByIdAndNotDeleted(id)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> taskService.getById(id))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException businessEx = (BusinessException) ex;
                    assertThat(businessEx.getErrorCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
                    assertThat(businessEx.getMessage()).contains("Task");
                    assertThat(businessEx.getMessage()).contains(id.toString());
                });

            verify(taskRepository).findByIdAndNotDeleted(id);
        }
    }

    @Nested
    @DisplayName("create")
    class Create {

        @Test
        @DisplayName("validates and persists entity")
        void validatesAndPersists() {
            Task toCreate = newTask(null);
            Task saved = newTask(UUID.randomUUID());
            when(taskRepository.save(toCreate)).thenReturn(saved);

            Task result = taskService.create(toCreate);

            assertThat(result).isSameAs(saved);
            verify(taskRepository).save(toCreate);
        }

        @Test
        @DisplayName("rejects null entity")
        void rejectsNullEntity() {
            assertThatThrownBy(() -> taskService.create(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Task");

            verify(taskRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("update")
    class Update {

        @Test
        @DisplayName("merges audit fields and saves")
        void mergesAuditFieldsAndSaves() {
            UUID id = UUID.randomUUID();
            Task existing = newTask(id);
            Task incoming = Task.builder()
                .title("Updated title")
                .description("Updated description")
                .status(TaskStatus.IN_PROGRESS)
                .priority(TaskPriority.HIGH)
                .assignedTo("bob@example.com")
                .build();

            when(taskRepository.findByIdAndNotDeleted(id)).thenReturn(Optional.of(existing));
            when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));

            Task result = taskService.update(id, incoming);

            assertThat(result.getId()).isEqualTo(id);
            assertThat(result.getCreatedAt()).isEqualTo(existing.getCreatedAt());
            assertThat(result.getCreatedBy()).isEqualTo(existing.getCreatedBy());
            assertThat(result.getVersion()).isEqualTo(existing.getVersion());
            assertThat(result.getTitle()).isEqualTo("Updated title");
            verify(taskRepository).save(incoming);
        }

        @Test
        @DisplayName("throws when entity does not exist")
        void throwsWhenEntityMissing() {
            UUID id = UUID.randomUUID();
            when(taskRepository.findByIdAndNotDeleted(id)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> taskService.update(id, newTask(null)))
                .isInstanceOf(BusinessException.class);

            verify(taskRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("deleteById")
    class DeleteById {

        @Test
        @DisplayName("deletes when entity exists")
        void deletesWhenExists() {
            UUID id = UUID.randomUUID();
            when(taskRepository.existsById(id)).thenReturn(true);

            taskService.deleteById(id);

            verify(taskRepository).deleteById(id);
        }

        @Test
        @DisplayName("throws BusinessException when entity missing")
        void throwsWhenMissing() {
            UUID id = UUID.randomUUID();
            when(taskRepository.existsById(id)).thenReturn(false);

            assertThatThrownBy(() -> taskService.deleteById(id))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("not found");

            verify(taskRepository, never()).deleteById(id);
        }
    }
}
