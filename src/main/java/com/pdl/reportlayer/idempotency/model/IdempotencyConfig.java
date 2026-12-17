package com.pdl.reportlayer.idempotency.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Duration;

/**
 * Configuration for idempotency behavior per endpoint or globally.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IdempotencyConfig {
    
    @Builder.Default
    private boolean enabled = true;
    
    @Builder.Default
    private Duration ttl = Duration.ofHours(24);
    
    @Builder.Default
    private Duration lockTimeout = Duration.ofSeconds(30);
    
    @Builder.Default
    private boolean allowRetry = true;
    
    @Builder.Default
    private int maxRetries = 3;
    
    @Builder.Default
    private boolean requireExplicitKey = false;
    
    @Builder.Default
    private boolean validateRequestBody = true;
    
    @Builder.Default
    private boolean storeResponse = true;
    
    @Builder.Default
    private Duration retryAfter = Duration.ofSeconds(1);
    
    @Builder.Default
    private String keyHeader = "Idempotency-Key";
    
    @Builder.Default
    private boolean autoGenerateKey = false;
    
    @Builder.Default
    private int maxResponseSize = 1024 * 1024; // 1MB default
}