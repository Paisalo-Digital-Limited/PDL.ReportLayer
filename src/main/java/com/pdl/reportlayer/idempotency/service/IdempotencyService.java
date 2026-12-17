package com.pdl.reportlayer.idempotency.service;

import com.pdl.reportlayer.idempotency.exception.IdempotencyException;
import com.pdl.reportlayer.idempotency.model.IdempotencyConfig;
import com.pdl.reportlayer.idempotency.model.IdempotencyKey;
import com.pdl.reportlayer.idempotency.model.IdempotencyStatus;
import com.pdl.reportlayer.logging.StructuredLogger;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;
import org.springframework.util.DigestUtils;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * Service for managing idempotency using Redis.
 * Ensures exactly-once processing in distributed environments.
 */
@Service
@ConditionalOnProperty(value = "idempotency.enabled", havingValue = "true")
@RequiredArgsConstructor
public class IdempotencyService {

    private static final StructuredLogger log = StructuredLogger.getLogger(IdempotencyService.class);
    private static final String KEY_PREFIX = "idempotency:";
    private static final String LOCK_PREFIX = "idempotency:lock:";

    private final RedisTemplate<String, Object> redisTemplate;
    
    // Lua script for atomic lock acquisition
    // Only acquire lock if no lock exists (doesn't check data key)
    private static final String ACQUIRE_LOCK_SCRIPT =
        "local lockKey = KEYS[1]\n" +
        "local lockValue = ARGV[1]\n" +
        "local ttl = ARGV[2]\n" +
        "local lockSet = redis.call('SET', lockKey, lockValue, 'NX', 'EX', ttl)\n" +
        "if lockSet then\n" +
        "  return 1\n" +
        "else\n" +
        "  return 0\n" +
        "end";
    
    /**
     * Acquire idempotency lock for a request
     */
    public IdempotencyKey acquireLock(String idempotencyKey, String requestPath, 
                                      String requestMethod, String requestBody,
                                      String userId, IdempotencyConfig config) {
        
        String redisKey = KEY_PREFIX + idempotencyKey + ":" + requestPath;
        String lockKey = LOCK_PREFIX + idempotencyKey;
        
        log.withEvent("idempotency_lock_attempt")
            .with("idempotencyKey", idempotencyKey)
            .with("requestPath", requestPath)
            .info("Attempting to acquire idempotency lock");
        
        try {
            // Check if key already exists
            IdempotencyKey existingKey = getIdempotencyKey(idempotencyKey, requestPath);
            if (existingKey != null) {
                return handleExistingKey(existingKey, requestBody, config);
            }
            
            // Try to acquire lock
            String lockValue = UUID.randomUUID().toString();
            Boolean lockAcquired = acquireLockAtomic(redisKey, lockKey, lockValue, 
                                                    config.getLockTimeout().getSeconds());
            
            if (!lockAcquired) {
                log.withEvent("idempotency_lock_failed")
                    .with("idempotencyKey", idempotencyKey)
                    .warn("Failed to acquire idempotency lock - concurrent request");
                throw new IdempotencyException("Request is already being processed");
            }
            
            // Create new idempotency key
            IdempotencyKey newKey = IdempotencyKey.builder()
                .id(UUID.randomUUID().toString())
                .idempotencyKey(idempotencyKey)
                .requestHash(hashRequest(requestBody))
                .requestPath(requestPath)
                .requestMethod(requestMethod)
                .requestBody(requestBody)
                .userId(userId)
                .status(IdempotencyStatus.IN_PROGRESS)
                .lockAcquiredAt(Instant.now())
                .lockExpiresAt(Instant.now().plus(config.getLockTimeout()))
                .createdAt(Instant.now())
                .expiresAt(Instant.now().plus(config.getTtl()))
                .retryCount(0)
                .metadata(new HashMap<>())
                .build();
            
            // Store in Redis
            storeIdempotencyKey(newKey, config.getTtl());
            
            log.withEvent("idempotency_lock_acquired")
                .with("idempotencyKey", idempotencyKey)
                .with("lockExpiry", newKey.getLockExpiresAt())
                .info("Idempotency lock acquired successfully");
            
            return newKey;
            
        } catch (IdempotencyException e) {
            throw e;
        } catch (Exception e) {
            log.withEvent("idempotency_lock_error")
                .with("idempotencyKey", idempotencyKey)
                .withError(e)
                .error("Error acquiring idempotency lock");
            throw new IdempotencyException("Failed to acquire idempotency lock", e);
        }
    }
    
    /**
     * Complete idempotency processing with success
     */
    public void completeWithSuccess(String idempotencyKey, String requestPath,
                                   Integer responseStatus, String responseBody,
                                   Map<String, String> responseHeaders) {
        
        String redisKey = KEY_PREFIX + idempotencyKey + ":" + requestPath;
        
        try {
            IdempotencyKey key = getIdempotencyKey(idempotencyKey, requestPath);
            if (key == null) {
                log.withEvent("idempotency_complete_no_key")
                    .with("idempotencyKey", idempotencyKey)
                    .warn("No idempotency key found to complete");
                return;
            }
            
            key.setStatus(IdempotencyStatus.COMPLETED);
            key.setCompletedAt(Instant.now());
            key.setResponseStatus(responseStatus);
            key.setResponseBody(responseBody);
            key.setResponseHeaders(responseHeaders);
            
            storeIdempotencyKey(key, Duration.between(Instant.now(), key.getExpiresAt()));
            
            // Release lock
            releaseLock(idempotencyKey);
            
            log.withEvent("idempotency_completed")
                .with("idempotencyKey", idempotencyKey)
                .with("responseStatus", responseStatus)
                .info("Idempotency processing completed successfully");
            
        } catch (Exception e) {
            log.withEvent("idempotency_complete_error")
                .with("idempotencyKey", idempotencyKey)
                .withError(e)
                .error("Error completing idempotency processing");
        }
    }
    
    /**
     * Complete idempotency processing with failure
     */
    public void completeWithFailure(String idempotencyKey, String requestPath,
                                   String errorMessage) {
        
        try {
            IdempotencyKey key = getIdempotencyKey(idempotencyKey, requestPath);
            if (key == null) {
                return;
            }
            
            key.setStatus(IdempotencyStatus.FAILED);
            key.setCompletedAt(Instant.now());
            key.setErrorMessage(errorMessage);
            
            storeIdempotencyKey(key, Duration.between(Instant.now(), key.getExpiresAt()));
            
            // Release lock
            releaseLock(idempotencyKey);
            
            log.withEvent("idempotency_failed")
                .with("idempotencyKey", idempotencyKey)
                .with("error", errorMessage)
                .warn("Idempotency processing failed");
            
        } catch (Exception e) {
            log.withEvent("idempotency_fail_error")
                .with("idempotencyKey", idempotencyKey)
                .withError(e)
                .error("Error marking idempotency as failed");
        }
    }
    
    /**
     * Get existing idempotency key from Redis
     */
    public IdempotencyKey getIdempotencyKey(String idempotencyKey, String requestPath) {
        String redisKey = KEY_PREFIX + idempotencyKey + ":" + requestPath;

        try {
            Object value = redisTemplate.opsForValue().get(redisKey);
            if (value != null) {
                // GenericJackson2JsonRedisSerializer already deserializes to the correct type
                // Just need to cast it
                if (value instanceof IdempotencyKey) {
                    return (IdempotencyKey) value;
                }
                // If not an IdempotencyKey instance, Redis serialization may be misconfigured
                log.withEvent("idempotency_unexpected_type")
                    .with("idempotencyKey", idempotencyKey)
                    .with("actualType", value.getClass().getName())
                    .warn("Unexpected type returned from Redis");
            }
        } catch (Exception e) {
            log.withEvent("idempotency_get_error")
                .with("idempotencyKey", idempotencyKey)
                .withError(e)
                .error("Error retrieving idempotency key");
        }

        return null;
    }
    
    /**
     * Handle existing idempotency key
     */
    private IdempotencyKey handleExistingKey(IdempotencyKey existingKey, 
                                            String requestBody, 
                                            IdempotencyConfig config) {
        
        // Check if request body matches (if validation enabled)
        if (config.isValidateRequestBody() && requestBody != null) {
            String requestHash = hashRequest(requestBody);
            if (!requestHash.equals(existingKey.getRequestHash())) {
                throw new IdempotencyException("Request body does not match previous request");
            }
        }
        
        // Check status
        switch (existingKey.getStatus()) {
            case COMPLETED:
                log.withEvent("idempotency_replay")
                    .with("idempotencyKey", existingKey.getIdempotencyKey())
                    .info("Replaying completed idempotent request");
                return existingKey;
                
            case IN_PROGRESS:
                if (existingKey.isLockValid()) {
                    throw new IdempotencyException("Request is currently being processed");
                } else {
                    // Lock expired, retry if allowed
                    if (config.isAllowRetry() && 
                        existingKey.getRetryCount() < config.getMaxRetries()) {
                        return retryExpiredRequest(existingKey, config);
                    } else {
                        throw new IdempotencyException("Request processing timed out");
                    }
                }
                
            case FAILED:
                if (config.isAllowRetry() && 
                    existingKey.getRetryCount() < config.getMaxRetries()) {
                    return retryFailedRequest(existingKey, config);
                } else {
                    throw new IdempotencyException("Request previously failed: " + 
                                                  existingKey.getErrorMessage());
                }
                
            case EXPIRED:
                throw new IdempotencyException("Idempotency key has expired");
                
            default:
                throw new IdempotencyException("Unknown idempotency status");
        }
    }
    
    /**
     * Retry an expired in-progress request
     */
    private IdempotencyKey retryExpiredRequest(IdempotencyKey key, IdempotencyConfig config) {
        key.setStatus(IdempotencyStatus.IN_PROGRESS);
        key.setLockAcquiredAt(Instant.now());
        key.setLockExpiresAt(Instant.now().plus(config.getLockTimeout()));
        key.setRetryCount(key.getRetryCount() + 1);
        
        storeIdempotencyKey(key, Duration.between(Instant.now(), key.getExpiresAt()));
        
        log.withEvent("idempotency_retry")
            .with("idempotencyKey", key.getIdempotencyKey())
            .with("retryCount", key.getRetryCount())
            .info("Retrying expired idempotent request");
        
        return key;
    }
    
    /**
     * Retry a failed request
     */
    private IdempotencyKey retryFailedRequest(IdempotencyKey key, IdempotencyConfig config) {
        key.setStatus(IdempotencyStatus.IN_PROGRESS);
        key.setLockAcquiredAt(Instant.now());
        key.setLockExpiresAt(Instant.now().plus(config.getLockTimeout()));
        key.setRetryCount(key.getRetryCount() + 1);
        key.setErrorMessage(null);
        
        storeIdempotencyKey(key, Duration.between(Instant.now(), key.getExpiresAt()));
        
        log.withEvent("idempotency_retry_failed")
            .with("idempotencyKey", key.getIdempotencyKey())
            .with("retryCount", key.getRetryCount())
            .info("Retrying previously failed idempotent request");
        
        return key;
    }
    
    /**
     * Store idempotency key in Redis
     */
    private void storeIdempotencyKey(IdempotencyKey key, Duration ttl) {
        String redisKey = KEY_PREFIX + key.getIdempotencyKey() + ":" + key.getRequestPath();
        redisTemplate.opsForValue().set(redisKey, key, ttl.getSeconds(), TimeUnit.SECONDS);
    }
    
    /**
     * Acquire lock atomically using Lua script
     */
    private Boolean acquireLockAtomic(String key, String lockKey, String lockValue, long ttl) {
        RedisScript<Long> script = new DefaultRedisScript<>(ACQUIRE_LOCK_SCRIPT, Long.class);
        Long result = redisTemplate.execute(script,
            Collections.singletonList(lockKey),  // Only pass lockKey now
            lockValue, ttl);  // Pass ttl as Long, not String - Redis EX requires integer
        return result != null && result == 1L;
    }
    
    /**
     * Release lock
     */
    private void releaseLock(String idempotencyKey) {
        String lockKey = LOCK_PREFIX + idempotencyKey;
        redisTemplate.delete(lockKey);
    }
    
    /**
     * Generate hash of request body
     */
    private String hashRequest(String requestBody) {
        if (requestBody == null) {
            return "";
        }
        return DigestUtils.md5DigestAsHex(requestBody.getBytes(StandardCharsets.UTF_8));
    }
    
    /**
     * Clean up expired keys (scheduled job)
     */
    public void cleanupExpiredKeys() {
        // Redis handles TTL automatically, but this can be used for additional cleanup
        log.withEvent("idempotency_cleanup")
            .info("Idempotency cleanup triggered");
    }
}