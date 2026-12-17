package com.pdl.reportlayer.idempotency.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;
import java.util.Map;

/**
 * Idempotency key model for tracking request processing.
 * Stored in Redis for distributed caching across multiple service instances.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IdempotencyKey implements Serializable {
    
    @Serial
    private static final long serialVersionUID = 1L;
    
    private String id;
    private String idempotencyKey;
    private String requestHash;
    private String requestPath;
    private String requestMethod;
    private String requestBody;
    private Integer responseStatus;
    private String responseBody;
    private Map<String, String> responseHeaders;
    private String userId;
    private String clientId;
    private IdempotencyStatus status;
    private Instant lockAcquiredAt;
    private Instant lockExpiresAt;
    private Instant completedAt;
    private Integer retryCount;
    private String errorMessage;
    private Map<String, Object> metadata;
    private Instant createdAt;
    private Instant expiresAt;
    
    /**
     * Check if the lock is still valid
     */
    public boolean isLockValid() {
        return lockExpiresAt != null && Instant.now().isBefore(lockExpiresAt);
    }
    
    /**
     * Check if the key has expired
     */
    public boolean isExpired() {
        return expiresAt != null && Instant.now().isAfter(expiresAt);
    }
    
    /**
     * Check if processing is complete
     */
    public boolean isComplete() {
        return status == IdempotencyStatus.COMPLETED || status == IdempotencyStatus.FAILED;
    }
    
    /**
     * Check if currently being processed
     */
    public boolean isInProgress() {
        return status == IdempotencyStatus.IN_PROGRESS && isLockValid();
    }
}