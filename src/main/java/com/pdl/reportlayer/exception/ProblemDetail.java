package com.pdl.reportlayer.exception;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * RFC 7807 Problem Details for HTTP APIs.
 *
 * <p>This class implements the Problem Details specification (RFC 7807) for
 * conveying machine-readable error information in HTTP responses.
 *
 * <p>Aligned with ApiResponse structure by including {@code success: false}
 * to maintain consistency across all API responses.
 *
 * @see <a href="https://tools.ietf.org/html/rfc7807">RFC 7807</a>
 */
@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonPropertyOrder({"success", "type", "title", "status", "detail", "instance",
                    "errorCode", "correlationId", "timestamp", "errors", "metadata"})
@Schema(description = "RFC 7807 Problem Details response for errors")
public class ProblemDetail {

    @Schema(description = "Always false for error responses", example = "false")
    @JsonProperty("success")
    @Builder.Default
    private boolean success = false;

    @Schema(description = "URI reference identifying the problem type",
            example = "https://api.enterprise.com/problems/validation-error")
    @JsonProperty("type")
    private String type;
    
    @Schema(description = "Short human-readable summary of the problem",
            example = "Validation failed")
    @JsonProperty("title")
    private String title;

    @Schema(description = "HTTP status code", example = "400")
    @JsonProperty("status")
    private Integer status;

    @Schema(description = "Human-readable explanation specific to this occurrence",
            example = "One or more fields have validation errors")
    @JsonProperty("detail")
    private String detail;

    @Schema(description = "URI reference of the specific occurrence",
            example = "/api/v1/tasks")
    @JsonProperty("instance")
    private String instance;

    @Schema(description = "Timestamp when the error occurred",
            example = "2025-11-27T10:30:00.123Z")
    @JsonProperty("timestamp")
    private Instant timestamp;

    @Schema(description = "Correlation ID for request tracing",
            example = "550e8400-e29b-41d4-a716-446655440000")
    @JsonProperty("correlationId")
    private String correlationId;

    @Schema(description = "Application-specific error code",
            example = "VAL-001")
    @JsonProperty("errorCode")
    private String errorCode;

    @Schema(description = "List of field-level validation errors; always present in API responses (null when none)")
    @JsonInclude(JsonInclude.Include.ALWAYS)
    @JsonProperty("errors")
    private List<FieldError> errors;

    @Schema(description = "Additional context-specific metadata")
    @JsonProperty("metadata")
    private Map<String, Object> metadata;

    /**
     * Field-level validation error details.
     */
    @Data
    @Builder
    @Schema(description = "Field validation error")
    public static class FieldError {

        @Schema(description = "Field name that failed validation", example = "title")
        private String field;

        @Schema(description = "The value that was rejected", example = "-100")
        private Object rejectedValue;

        @Schema(description = "Error message explaining the validation failure",
                example = "must be greater than 0")
        private String message;

        @Schema(description = "Validation constraint code", example = "Min")
        private String code;
    }
}