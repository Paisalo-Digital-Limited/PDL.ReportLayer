package com.pdl.reportlayer.logging;

import com.pdl.reportlayer.common.Constants;
import lombok.extern.slf4j.Slf4j;
import net.logstash.logback.argument.StructuredArguments;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

import java.util.HashMap;
import java.util.Map;

@Slf4j
public class StructuredLogger {

    private final Logger logger;
    private final Map<String, Object> context;

    private StructuredLogger(Class<?> clazz) {
        this.logger = LoggerFactory.getLogger(clazz);
        this.context = new HashMap<>();
    }

    public static StructuredLogger getLogger(Class<?> clazz) {
        return new StructuredLogger(clazz);
    }

    public StructuredLogger with(String key, Object value) {
        context.put(key, value);
        return this;
    }

    public StructuredLogger withCorrelationId() {
        String correlationId = MDC.get(Constants.Logging.MDC_CORRELATION_ID);
        if (correlationId != null) {
            context.put("correlationId", correlationId);
        }
        return this;
    }

    public StructuredLogger withUserId(String userId) {
        if (userId != null) {
            context.put("userId", userId);
            MDC.put(Constants.Logging.MDC_USER_ID, userId);
        }
        return this;
    }

    public StructuredLogger withEvent(String eventName) {
        context.put("event", eventName);
        return this;
    }
    
    public StructuredLogger withDuration(long durationMs) {
        context.put("durationMs", durationMs);
        return this;
    }
    
    public StructuredLogger withError(Throwable throwable) {
        context.put("errorType", throwable.getClass().getSimpleName());
        context.put("errorMessage", throwable.getMessage());
        if (throwable.getCause() != null) {
            context.put("errorCause", throwable.getCause().getClass().getSimpleName());
        }
        return this;
    }
    
    public void trace(String message) {
        if (logger.isTraceEnabled()) {
            logger.trace(message, StructuredArguments.entries(context));
        }
        clearContext();
    }
    
    public void debug(String message) {
        if (logger.isDebugEnabled()) {
            logger.debug(message, StructuredArguments.entries(context));
        }
        clearContext();
    }
    
    public void info(String message) {
        logger.info(message, StructuredArguments.entries(context));
        clearContext();
    }
    
    public void warn(String message) {
        logger.warn(message, StructuredArguments.entries(context));
        clearContext();
    }
    
    public void warn(String message, Throwable throwable) {
        withError(throwable);
        logger.warn(message, StructuredArguments.entries(context), throwable);
        clearContext();
    }
    
    public void error(String message) {
        logger.error(message, StructuredArguments.entries(context));
        clearContext();
    }
    
    public void error(String message, Throwable throwable) {
        withError(throwable);
        logger.error(message, StructuredArguments.entries(context), throwable);
        clearContext();
    }
    
    public void audit(String action, String resource, String result) {
        with("auditAction", action)
            .with("auditResource", resource)
            .with("auditResult", result)
            .with("auditTimestamp", System.currentTimeMillis())
            .info("AUDIT: " + action + " on " + resource);
    }
    
    public void metric(String metricName, Number value, String unit) {
        with("metricName", metricName)
            .with("metricValue", value)
            .with("metricUnit", unit)
            .info("METRIC: " + metricName);
    }
    
    private void clearContext() {
        context.clear();
    }
}