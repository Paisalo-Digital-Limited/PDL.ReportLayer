package com.pdl.reportlayer.logging;

import com.pdl.reportlayer.common.Constants;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.*;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

@Aspect
@Component
@RequiredArgsConstructor
public class LoggingAspect {

    private static final Logger log = LoggerFactory.getLogger(LoggingAspect.class);

    private final ObjectMapper objectMapper;

    @Pointcut("@within(org.springframework.web.bind.annotation.RestController)")
    public void controllerMethods() {}

    @Pointcut("@within(org.springframework.stereotype.Service)")
    public void serviceMethods() {}

    @Pointcut("@within(org.springframework.stereotype.Repository)")
    public void repositoryMethods() {}

    @Pointcut("@annotation(com.pdl.reportlayer.logging.Loggable)")
    public void loggableMethod() {}

    @Around("controllerMethods() || loggableMethod()")
    public Object logControllerMethod(ProceedingJoinPoint joinPoint) throws Throwable {
        String className = joinPoint.getTarget().getClass().getSimpleName();
        String methodName = joinPoint.getSignature().getName();
        String correlationId = MDC.get(Constants.Logging.MDC_CORRELATION_ID);
        
        Map<String, Object> logContext = new HashMap<>();
        logContext.put("class", className);
        logContext.put("method", methodName);
        logContext.put("correlationId", correlationId);
        logContext.put("args", sanitizeArguments(joinPoint.getArgs()));
        
        log.info("Entering method - {}", objectMapper.writeValueAsString(logContext));
        
        long startTime = System.currentTimeMillis();
        Object result = null;
        
        try {
            result = joinPoint.proceed();
            long duration = System.currentTimeMillis() - startTime;
            
            logContext.put("duration", duration);
            logContext.put("resultType", result != null ? result.getClass().getSimpleName() : "null");
            
            log.info("Exiting method - {}", objectMapper.writeValueAsString(logContext));
            
            return result;
        } catch (Exception ex) {
            long duration = System.currentTimeMillis() - startTime;
            
            logContext.put("duration", duration);
            logContext.put("error", ex.getClass().getSimpleName());
            logContext.put("errorMessage", ex.getMessage());
            
            log.error("Method failed - {}", objectMapper.writeValueAsString(logContext), ex);
            throw ex;
        }
    }
    
    @Around("serviceMethods()")
    public Object logServiceMethod(ProceedingJoinPoint joinPoint) throws Throwable {
        if (log.isDebugEnabled()) {
            String className = joinPoint.getTarget().getClass().getSimpleName();
            String methodName = joinPoint.getSignature().getName();
            
            log.debug("Service call: {}.{}", className, methodName);
            long startTime = System.currentTimeMillis();
            
            try {
                Object result = joinPoint.proceed();
                long duration = System.currentTimeMillis() - startTime;
                log.debug("Service call completed: {}.{} [{}ms]", className, methodName, duration);
                return result;
            } catch (Exception ex) {
                long duration = System.currentTimeMillis() - startTime;
                log.error("Service call failed: {}.{} [{}ms]", className, methodName, duration, ex);
                throw ex;
            }
        } else {
            return joinPoint.proceed();
        }
    }
    
    @AfterThrowing(pointcut = "repositoryMethods()", throwing = "exception")
    public void logRepositoryError(JoinPoint joinPoint, Throwable exception) {
        String className = joinPoint.getTarget().getClass().getSimpleName();
        String methodName = joinPoint.getSignature().getName();
        
        log.error("Repository error in {}.{}: {}", className, methodName, exception.getMessage());
    }
    
    private Object[] sanitizeArguments(Object[] args) {
        if (args == null || args.length == 0) {
            return new Object[0];
        }
        
        return Arrays.stream(args)
            .map(this::sanitizeArgument)
            .toArray();
    }
    
    private Object sanitizeArgument(Object arg) {
        if (arg == null) {
            return null;
        }
        
        String className = arg.getClass().getSimpleName();
        
        if (className.toLowerCase().contains("password") || 
            className.toLowerCase().contains("secret") ||
            className.toLowerCase().contains("token") ||
            className.toLowerCase().contains("credential")) {
            return "[REDACTED]";
        }
        
        if (arg instanceof String) {
            String str = (String) arg;
            if (str.length() > 1000) {
                return str.substring(0, 1000) + "... [truncated]";
            }
        }
        
        return arg;
    }
}