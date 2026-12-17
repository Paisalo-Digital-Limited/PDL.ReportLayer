package com.pdl.reportlayer.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {
    
    GENERIC_ERROR("ERR-001", "An unexpected error occurred", HttpStatus.INTERNAL_SERVER_ERROR),
    VALIDATION_ERROR("ERR-002", "Validation failed", HttpStatus.BAD_REQUEST),
    RESOURCE_NOT_FOUND("ERR-003", "Resource not found", HttpStatus.NOT_FOUND),
    DUPLICATE_RESOURCE("ERR-004", "Resource already exists", HttpStatus.CONFLICT),
    
    AUTHENTICATION_FAILED("AUTH-001", "Authentication failed", HttpStatus.UNAUTHORIZED),
    INVALID_TOKEN("AUTH-002", "Invalid or expired token", HttpStatus.UNAUTHORIZED),
    ACCESS_DENIED("AUTH-003", "Access denied", HttpStatus.FORBIDDEN),
    INSUFFICIENT_PRIVILEGES("AUTH-004", "Insufficient privileges", HttpStatus.FORBIDDEN),
    SESSION_EXPIRED("AUTH-005", "Session has expired", HttpStatus.UNAUTHORIZED),
    KONG_VALIDATION_FAILED("AUTH-006", "Kong gateway validation failed", HttpStatus.UNAUTHORIZED),
    
    INVALID_REQUEST("REQ-001", "Invalid request format", HttpStatus.BAD_REQUEST),
    MISSING_PARAMETER("REQ-002", "Required parameter is missing", HttpStatus.BAD_REQUEST),
    INVALID_PARAMETER("REQ-003", "Invalid parameter value", HttpStatus.BAD_REQUEST),
    REQUEST_TIMEOUT("REQ-004", "Request timeout", HttpStatus.REQUEST_TIMEOUT),
    PAYLOAD_TOO_LARGE("REQ-005", "Request payload too large", HttpStatus.PAYLOAD_TOO_LARGE),
    
    DATABASE_ERROR("DB-001", "Database operation failed", HttpStatus.INTERNAL_SERVER_ERROR),
    CONNECTION_ERROR("DB-002", "Database connection failed", HttpStatus.SERVICE_UNAVAILABLE),
    TRANSACTION_FAILED("DB-003", "Transaction failed", HttpStatus.INTERNAL_SERVER_ERROR),
    OPTIMISTIC_LOCK_ERROR("DB-004", "Resource was modified by another transaction", HttpStatus.CONFLICT),
    
    EXTERNAL_SERVICE_ERROR("EXT-001", "External service error", HttpStatus.BAD_GATEWAY),
    SERVICE_UNAVAILABLE("EXT-002", "Service temporarily unavailable", HttpStatus.SERVICE_UNAVAILABLE),
    CIRCUIT_BREAKER_OPEN("EXT-003", "Circuit breaker is open", HttpStatus.SERVICE_UNAVAILABLE),
    RATE_LIMIT_EXCEEDED("EXT-004", "Rate limit exceeded", HttpStatus.TOO_MANY_REQUESTS),
    GATEWAY_TIMEOUT("EXT-005", "Gateway timeout", HttpStatus.GATEWAY_TIMEOUT),
    
    CACHE_ERROR("CACHE-001", "Cache operation failed", HttpStatus.INTERNAL_SERVER_ERROR),
    
    FILE_NOT_FOUND("FILE-001", "File not found", HttpStatus.NOT_FOUND),
    FILE_UPLOAD_ERROR("FILE-002", "File upload failed", HttpStatus.BAD_REQUEST),
    INVALID_FILE_TYPE("FILE-003", "Invalid file type", HttpStatus.BAD_REQUEST),

    UNSUPPORTED_MEDIA_TYPE("REQ-006", "Unsupported media type", HttpStatus.UNSUPPORTED_MEDIA_TYPE),
    HTTP_VERSION_NOT_SUPPORTED("REQ-007", "HTTP version not supported", HttpStatus.HTTP_VERSION_NOT_SUPPORTED),
    
    BUSINESS_RULE_VIOLATION("BIZ-001", "Business rule violation", HttpStatus.UNPROCESSABLE_ENTITY),
    INVALID_STATE_TRANSITION("BIZ-002", "Invalid state transition", HttpStatus.UNPROCESSABLE_ENTITY),
    QUOTA_EXCEEDED("BIZ-003", "Quota exceeded", HttpStatus.PAYMENT_REQUIRED);
    
    private final String code;
    private final String message;
    private final HttpStatus httpStatus;

    public static ErrorCode fromHttpStatus(HttpStatusCode status) {
        for (ErrorCode code : ErrorCode.values()) {
            if (code.getHttpStatus().value() == status.value()) {
                return code;
            }
        }
        // Fallback if the status code isn't explicitly mapped in your Enum
        return GENERIC_ERROR;
    }
}