package com.pdl.reportlayer.idempotency.model;

/**
 * Idempotency processing status for tracking request state.
 */
public enum IdempotencyStatus {
    PENDING,      // Request received but not yet processed
    IN_PROGRESS,  // Currently being processed
    COMPLETED,    // Successfully processed
    FAILED,       // Processing failed
    EXPIRED       // Key expired before completion
}