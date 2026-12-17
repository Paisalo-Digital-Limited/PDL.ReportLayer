package com.pdl.reportlayer.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;
import org.slf4j.MDC;

import java.time.Instant;

/**
 * Metadata included in every API response for tracing and debugging.
 *
 * <p>Provides essential information for:
 * <ul>
 *   <li>Request tracing via correlationId</li>
 *   <li>Response timing for performance analysis</li>
 *   <li>Resource identification for HATEOAS-lite patterns</li>
 *   <li>Async operation tracking</li>
 * </ul>
 */
@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Response metadata for tracing and debugging")
public class ResponseMeta {

    @Schema(
        description = "ISO 8601 timestamp when the response was generated",
        example = "2025-11-27T10:30:00.123Z"
    )
    private Instant timestamp;

    @Schema(
        description = "Unique correlation ID for request tracing across services",
        example = "550e8400-e29b-41d4-a716-446655440000"
    )
    private String correlationId;

    @Schema(
        description = "Request path that generated this response",
        example = "/api/v1/tasks"
    )
    private String path;

    @Schema(
        description = "ID of the resource affected by this operation",
        example = "bre-rule-12345"
    )
    private String resourceId;

    @Schema(
        description = "ID for tracking async operations",
        example = "op-async-67890"
    )
    private String operationId;

    @Schema(
        description = "Processing time in milliseconds",
        example = "42"
    )
    private Long processingTimeMs;

    @Schema(
        description = "API version that processed the request",
        example = "v1"
    )
    private String apiVersion;

    // =========================================================================
    // Factory Methods
    // =========================================================================

    /**
     * Create metadata with current timestamp and correlation ID from MDC.
     *
     * @return ResponseMeta with basic fields populated
     */
    public static ResponseMeta now() {
        return ResponseMeta.builder()
            .timestamp(Instant.now())
            .correlationId(MDC.get("correlationId"))
            .build();
    }

    /**
     * Create metadata with path information.
     *
     * @param path the request path
     * @return ResponseMeta with path
     */
    public static ResponseMeta withPath(String path) {
        return ResponseMeta.builder()
            .timestamp(Instant.now())
            .correlationId(MDC.get("correlationId"))
            .path(path)
            .build();
    }

    /**
     * Create metadata with processing time.
     *
     * @param startTimeMs start time in milliseconds (System.currentTimeMillis())
     * @return ResponseMeta with processingTimeMs calculated
     */
    public static ResponseMeta withProcessingTime(long startTimeMs) {
        return ResponseMeta.builder()
            .timestamp(Instant.now())
            .correlationId(MDC.get("correlationId"))
            .processingTimeMs(System.currentTimeMillis() - startTimeMs)
            .build();
    }
}
