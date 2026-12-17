package com.pdl.reportlayer.repository;

import com.pdl.reportlayer.model.Task;
import com.pdl.reportlayer.model.enums.TaskStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface TaskRepository extends BaseRepository<Task, UUID> {

    @Query("SELECT t FROM Task t WHERE t.status = :status AND t.deleted = false")
    Page<Task> findByStatus(@Param("status") TaskStatus status, Pageable pageable);

    @Query("SELECT t FROM Task t WHERE t.assignedTo = :assignedTo AND t.deleted = false")
    Page<Task> findByAssignedTo(@Param("assignedTo") String assignedTo, Pageable pageable);
}
