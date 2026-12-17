package com.pdl.reportlayer.dto.response;
import com.pdl.reportlayer.dto.response.ResponseMeta;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;


import lombok.*;
@Data
@Builder // <--- CRITICAL: This enables the .builder() syntax
@NoArgsConstructor
@AllArgsConstructor
public class ApiResponse<T> {
    private boolean success;
    private String message;
    private T data;
    private ResponseMeta meta;
    private int status;
    private Object errorDescription; // <--- Add this for detailed error info

    // =========================================================================
    // Static Factory Methods (Required by ResponseBuilder)
    // =========================================================================

    /**
     * Standard success with data only
     */
    public static <T> ApiResponse<T> success(T data) {
        return ApiResponse.<T>builder()
                .success(true)
                .message("Operation successful")
                .data(data)
                .meta(ResponseMeta.now())
                .build();
    }

    /**
     * Success with data and a custom message
     */
    public static <T> ApiResponse<T> success(T data, String message) {
        return ApiResponse.<T>builder()
                .success(true)
                .message(message)
                .data(data)
                .meta(ResponseMeta.now())
                .build();
    }

    /**
     * Success with message only (no data)
     */
    public static <T> ApiResponse<T> success(String message) {
        return ApiResponse.<T>builder()
                .success(true)
                .message(message)
                .meta(ResponseMeta.now())
                .build();
    }

    /**
     * Paged response
     */
    public static <T> ApiResponse<PagedData<T>> paged(PagedData<T> pagedData) {
        return ApiResponse.<PagedData<T>>builder()
                .success(true)
                .message("Data retrieved successfully")
                .data(pagedData)
                .meta(ResponseMeta.now())
                .build();
    }

    /**
     * Accepted response for async tasks
     */
    public static ApiResponse<Void> accepted(String operationId) {
        return ApiResponse.<Void>builder()
                .success(true)
                .message("Request accepted")
                .meta(ResponseMeta.builder()
                        .correlationId(operationId)
                        .build())
                .build();
    }

    /**
     * Create a standard error response.
     *
     * @param message descriptive error message
     * @param <T>     the type of the payload
     * @return ApiResponse indicating failure
     */
    public static <T> ApiResponse<T> error(String message) {
        return ApiResponse.<T>builder()
                .success(false)
                .message(message)
                .meta(ResponseMeta.now())
                .build();
    }

    /**
     * Create a standard error response.
     *
     * @param message descriptive error message
     * @param <T>     the type of the payload
     * @return ApiResponse indicating failure
     */
    public static <T> ApiResponse<T> error(T data, String message) {
        return ApiResponse.<T>builder()
                .success(false)
                .message(message)
                .data(data)
                .meta(ResponseMeta.now())
                .build();
    }

    public static <T> ApiResponse<T> error(T data, String message,Object errorDescription) {
        return ApiResponse.<T>builder()
                .success(false)
                .message(message)
                .errorDescription(errorDescription)
                .data(data)
                .meta(ResponseMeta.now())
                .build();
    }

    public static <T> ApiResponse<T> error(String message, Object errorDescription) {
        return ApiResponse.<T>builder()
                .success(false)
                .message(message)
                .errorDescription(errorDescription)
                .meta(ResponseMeta.now())
                .build();
    }

    public ApiResponse(int status) {
        this.status = status;
        this.success = (status == 1);
    }
}