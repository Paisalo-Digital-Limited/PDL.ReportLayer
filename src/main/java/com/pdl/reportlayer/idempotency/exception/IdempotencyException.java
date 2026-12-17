package com.pdl.reportlayer.idempotency.exception;

/**
 * Exception thrown for idempotency-related issues.
 */
public class IdempotencyException extends RuntimeException {
    
    public IdempotencyException(String message) {
        super(message);
    }
    
    public IdempotencyException(String message, Throwable cause) {
        super(message, cause);
    }
}