package com.pdl.reportlayer.exception;

import lombok.Getter;
import java.util.HashMap;
import java.util.Map;

@Getter
public abstract class BaseException extends RuntimeException {
    
    private final ErrorCode errorCode;
    private final Map<String, Object> details;
    private final String correlationId;
    
    protected BaseException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
        this.details = new HashMap<>();
        this.correlationId = getCurrentCorrelationId();
    }
    
    protected BaseException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
        this.details = new HashMap<>();
        this.correlationId = getCurrentCorrelationId();
    }
    
    protected BaseException(ErrorCode errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
        this.details = new HashMap<>();
        this.correlationId = getCurrentCorrelationId();
    }
    
    protected BaseException(ErrorCode errorCode, Throwable cause) {
        super(errorCode.getMessage(), cause);
        this.errorCode = errorCode;
        this.details = new HashMap<>();
        this.correlationId = getCurrentCorrelationId();
    }
    
    public BaseException withDetail(String key, Object value) {
        this.details.put(key, value);
        return this;
    }
    
    public BaseException withDetails(Map<String, Object> details) {
        this.details.putAll(details);
        return this;
    }
    
    private String getCurrentCorrelationId() {
        return org.slf4j.MDC.get("correlationId");
    }
}