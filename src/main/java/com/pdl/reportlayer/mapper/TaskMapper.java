package com.pdl.reportlayer.mapper;

import com.pdl.reportlayer.dto.request.CreateTaskRequest;
import com.pdl.reportlayer.dto.response.TaskResponse;
import com.pdl.reportlayer.model.Task;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

@Mapper(componentModel = "spring")
public interface TaskMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "status", constant = "TODO")
    @Mapping(target = "active", constant = "true")
    @Mapping(target = "deleted", constant = "false")
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    @Mapping(target = "deletedAt", ignore = true)
    @Mapping(target = "deletedBy", ignore = true)
    @Mapping(target = "version", ignore = true)
    Task toEntity(CreateTaskRequest request);


    TaskResponse toResponse(Task task);

    // Add this to convert Entity (LocalDateTime) to DTO (OffsetDateTime)
    default OffsetDateTime map(LocalDateTime value) {
        return value == null ? null : value.atOffset(ZoneOffset.UTC);
    }

    // Add this to convert DTO (OffsetDateTime) to Entity (LocalDateTime)
    default LocalDateTime map(OffsetDateTime value) {
        return value == null ? null : value.toLocalDateTime();
    }
}
