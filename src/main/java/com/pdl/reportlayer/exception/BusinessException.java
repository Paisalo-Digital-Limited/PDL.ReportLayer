package com.pdl.reportlayer.exception;

public class BusinessException extends BaseException {
    
    public BusinessException(ErrorCode errorCode) {
        super(errorCode);
    }
    
    public BusinessException(ErrorCode errorCode, String message) {
        super(errorCode, message);
    }
    
    public BusinessException(String message) {
        super(ErrorCode.BUSINESS_RULE_VIOLATION, message);
    }
    
    public static BusinessException notFound(String resource, Object id) {
        BusinessException exception = new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, 
            String.format("%s with id %s not found", resource, id));
        exception.withDetail("resource", resource);
        exception.withDetail("id", id);
        return exception;
    }
    
    public static BusinessException duplicate(String resource, Object identifier) {
        BusinessException exception = new BusinessException(ErrorCode.DUPLICATE_RESOURCE,
            String.format("%s with identifier %s already exists", resource, identifier));
        exception.withDetail("resource", resource);
        exception.withDetail("identifier", identifier);
        return exception;
    }
    
    public static BusinessException invalidState(String entity, String currentState, String targetState) {
        BusinessException exception = new BusinessException(ErrorCode.INVALID_STATE_TRANSITION,
            String.format("Cannot transition %s from %s to %s", entity, currentState, targetState));
        exception.withDetail("entity", entity);
        exception.withDetail("currentState", currentState);
        exception.withDetail("targetState", targetState);
        return exception;
    }
}