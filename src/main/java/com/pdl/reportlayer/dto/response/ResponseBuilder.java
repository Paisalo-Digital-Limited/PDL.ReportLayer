package com.pdl.reportlayer.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.slf4j.MDC;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.function.Function;

/**
 * Fluent builder for creating standardized API responses.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResponseBuilder<T> {
    private boolean success;
    private String message;
    private T data;
    private ResponseMeta meta;

    // These methods are required by your ResponseBuilder
    public static <T> ApiResponse<T> success(T data) {
        return ApiResponse.<T>builder().success(true).data(data).build();
    }

    public static <T> ApiResponse<T> success(T data, String message) {
        return ApiResponse.<T>builder().success(true).data(data).message(message).build();
    }

    public static <T> ApiResponse<T> success(String message) {
        return ApiResponse.<T>builder().success(true).message(message).build();
    }

    // ... add paged() and accepted() similarly if used ...
}
