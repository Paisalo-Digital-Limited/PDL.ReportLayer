package com.pdl.reportlayer.repository;

import com.pdl.reportlayer.config.JpaAuditingConfig;
import com.pdl.reportlayer.model.Task;
import com.pdl.reportlayer.model.enums.TaskPriority;
import com.pdl.reportlayer.model.enums.TaskStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
@EntityScan(basePackages = "com.pdl.reportlayer.model")
@Import(JpaAuditingConfig.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@DisplayName("TaskRepository")
class TaskRepositoryTest {

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TestEntityManager entityManager;

    @BeforeEach
    void clearData() {
        taskRepository.deleteAll();
        entityManager.flush();
        entityManager.clear();
    }

    private Task persistTask(String title, TaskStatus status, String assignedTo, boolean deleted) {
        Task task = Task.builder()
            .title(title)
            .description("Test description")
            .status(status)
            .priority(TaskPriority.MEDIUM)
            .assignedTo(assignedTo)
            .deleted(deleted)
            .active(!deleted)
            .build();
        Task saved = taskRepository.save(task);
        entityManager.flush();
        entityManager.clear();
        return saved;
    }

    @Test
    @DisplayName("findByStatus returns only non-deleted tasks with matching status")
    void findByStatus_excludesDeletedAndFiltersStatus() {
        persistTask("Todo open", TaskStatus.TODO, "alice@example.com", false);
        persistTask("In progress", TaskStatus.IN_PROGRESS, "alice@example.com", false);
        persistTask("Deleted todo", TaskStatus.TODO, "alice@example.com", true);

        Page<Task> todoPage = taskRepository.findByStatus(TaskStatus.TODO, PageRequest.of(0, 10));
        Page<Task> inProgressPage = taskRepository.findByStatus(TaskStatus.IN_PROGRESS, PageRequest.of(0, 10));

        assertThat(todoPage.getTotalElements()).isEqualTo(1);
        assertThat(todoPage.getContent().get(0).getTitle()).isEqualTo("Todo open");
        assertThat(todoPage.getContent().get(0).getStatus()).isEqualTo(TaskStatus.TODO);

        assertThat(inProgressPage.getTotalElements()).isEqualTo(1);
        assertThat(inProgressPage.getContent().get(0).getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);
    }

    @Test
    @DisplayName("findByAssignedTo returns only non-deleted tasks for assignee")
    void findByAssignedTo_excludesDeletedAndFiltersAssignee() {
        persistTask("Alice task", TaskStatus.TODO, "alice@example.com", false);
        persistTask("Bob task", TaskStatus.TODO, "bob@example.com", false);
        persistTask("Deleted alice task", TaskStatus.TODO, "alice@example.com", true);

        Page<Task> alicePage = taskRepository.findByAssignedTo("alice@example.com", PageRequest.of(0, 10));
        Page<Task> bobPage = taskRepository.findByAssignedTo("bob@example.com", PageRequest.of(0, 10));

        assertThat(alicePage.getTotalElements()).isEqualTo(1);
        assertThat(alicePage.getContent().get(0).getAssignedTo()).isEqualTo("alice@example.com");

        assertThat(bobPage.getTotalElements()).isEqualTo(1);
        assertThat(bobPage.getContent().get(0).getAssignedTo()).isEqualTo("bob@example.com");
    }
}
