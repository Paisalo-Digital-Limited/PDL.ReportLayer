package com.pdl.reportlayer.exception;

public class SecurityException extends BaseException {
    
    public SecurityException(ErrorCode errorCode) {
        super(errorCode);
    }
    
    public SecurityException(ErrorCode errorCode, String message) {
        super(errorCode, message);
    }
    
    public SecurityException(ErrorCode errorCode, String message, Throwable cause) {
        super(errorCode, message, cause);
    }
    
    public static SecurityException authenticationFailed(String reason) {
        return new SecurityException(ErrorCode.AUTHENTICATION_FAILED, reason);
    }
    
    public static SecurityException invalidToken() {
        return new SecurityException(ErrorCode.INVALID_TOKEN, "The provided token is invalid or has expired");
    }
    
    public static SecurityException accessDenied(String resource) {
        SecurityException exception = new SecurityException(ErrorCode.ACCESS_DENIED, 
            String.format("Access denied to resource: %s", resource));
        exception.withDetail("resource", resource);
        return exception;
    }
    
    public static SecurityException insufficientPrivileges(String requiredRole) {
        SecurityException exception = new SecurityException(ErrorCode.INSUFFICIENT_PRIVILEGES,
            String.format("This operation requires role: %s", requiredRole));
        exception.withDetail("requiredRole", requiredRole);
        return exception;
    }
    
    public static SecurityException kongValidationFailed(String reason) {
        return new SecurityException(ErrorCode.KONG_VALIDATION_FAILED,
            String.format("Kong gateway validation failed: %s", reason));
    }

    public static SecurityException sessionExpired() {
        return new SecurityException(ErrorCode.SESSION_EXPIRED, "Your session has expired. Please login again.");
    }
}