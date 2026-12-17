package com.pdl.reportlayer.idempotency.annotation;

import java.lang.annotation.*;
import java.time.temporal.ChronoUnit;

/**
 * Annotation to mark methods as idempotent.
 * Methods marked with this annotation will have automatic idempotency handling.
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface Idempotent {
    
    /**
     * TTL for idempotency key in the specified time unit
     */
    long ttl() default 24;
    
    /**
     * Time unit for TTL
     */
    ChronoUnit ttlUnit() default ChronoUnit.HOURS;
    
    /**
     * Lock timeout in seconds
     */
    long lockTimeout() default 30;
    
    /**
     * Whether to validate request body hash
     */
    boolean validateBody() default true;
    
    /**
     * Whether to allow retry on failure
     */
    boolean allowRetry() default true;
    
    /**
     * Maximum number of retries
     */
    int maxRetries() default 3;
    
    /**
     * Whether to require explicit idempotency key
     */
    boolean requireKey() default true;
    
    /**
     * Custom key expression (SpEL)
     * Example: "#request.orderId + '-' + #request.userId"
     */
    String keyExpression() default "";
    
    /**
     * Whether to store the response for replay
     */
    boolean storeResponse() default true;
    
    /**
     * Maximum response size to store (in bytes)
     */
    int maxResponseSize() default 1048576; // 1MB
}