package com.pdl.reportlayer.exception;

public class TechnicalException extends BaseException {
    
    public TechnicalException(ErrorCode errorCode) {
        super(errorCode);
    }
    
    public TechnicalException(ErrorCode errorCode, String message) {
        super(errorCode, message);
    }
    
    public TechnicalException(ErrorCode errorCode, String message, Throwable cause) {
        super(errorCode, message, cause);
    }
    
    public TechnicalException(ErrorCode errorCode, Throwable cause) {
        super(errorCode, cause);
    }
    
    public static TechnicalException databaseError(String operation, Throwable cause) {
        TechnicalException exception = new TechnicalException(ErrorCode.DATABASE_ERROR,
            String.format("Database operation failed: %s", operation), cause);
        exception.withDetail("operation", operation);
        return exception;
    }
    
    public static TechnicalException externalServiceError(String service, int statusCode) {
        TechnicalException exception = new TechnicalException(ErrorCode.EXTERNAL_SERVICE_ERROR,
            String.format("External service %s returned status %d", service, statusCode));
        exception.withDetail("service", service);
        exception.withDetail("statusCode", statusCode);
        return exception;
    }
    
    public static TechnicalException circuitBreakerOpen(String service) {
        TechnicalException exception = new TechnicalException(ErrorCode.CIRCUIT_BREAKER_OPEN,
            String.format("Circuit breaker is open for service: %s", service));
        exception.withDetail("service", service);
        return exception;
    }
    
    public static TechnicalException rateLimitExceeded(String resource) {
        TechnicalException exception = new TechnicalException(ErrorCode.RATE_LIMIT_EXCEEDED,
            String.format("Rate limit exceeded for resource: %s", resource));
        exception.withDetail("resource", resource);
        return exception;
    }
}