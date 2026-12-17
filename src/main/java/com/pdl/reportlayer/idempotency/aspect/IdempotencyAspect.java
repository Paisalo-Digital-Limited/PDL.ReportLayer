package com.pdl.reportlayer.idempotency.aspect;

import com.pdl.reportlayer.common.Constants;
import com.pdl.reportlayer.idempotency.annotation.Idempotent;
import com.pdl.reportlayer.idempotency.exception.IdempotencyException;
import com.pdl.reportlayer.idempotency.model.IdempotencyConfig;
import com.pdl.reportlayer.idempotency.model.IdempotencyKey;
import com.pdl.reportlayer.idempotency.model.IdempotencyStatus;
import com.pdl.reportlayer.idempotency.service.IdempotencyService;
import com.pdl.reportlayer.logging.StructuredLogger;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Method;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/**
 * AOP aspect for handling @Idempotent annotated methods.
 * Provides automatic idempotency handling using Redis.
 */
@Aspect
@Component
@ConditionalOnProperty(value = "idempotency.enabled", havingValue = "true")
@RequiredArgsConstructor
public class IdempotencyAspect {
    
    private static final StructuredLogger log = StructuredLogger.getLogger(IdempotencyAspect.class);
    private static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";
    
    private final IdempotencyService idempotencyService;
    private final ObjectMapper objectMapper;
    private final ExpressionParser parser = new SpelExpressionParser();
    
    @Around("@annotation(idempotent)")
    public Object handleIdempotency(ProceedingJoinPoint joinPoint, Idempotent idempotent)
            throws Throwable {

        HttpServletRequest request = getCurrentRequest();
        if (request == null) {
            // Not a web request, proceed normally
            return joinPoint.proceed();
        }

        // Check if IdempotencyFilter already processed this request
        // If the filter set an attribute, skip aspect processing
        if (request.getAttribute("idempotency.processed") != null) {
            log.debug("Idempotency already handled by filter, skipping aspect processing");
            return joinPoint.proceed();
        }

        String idempotencyKey = extractIdempotencyKey(request, joinPoint, idempotent);
        if (!StringUtils.hasText(idempotencyKey)) {
            if (idempotent.requireKey()) {
                throw new IdempotencyException("Idempotency key is required");
            }
            // No key and not required, proceed normally
            return joinPoint.proceed();
        }
        
        Method method = ((MethodSignature) joinPoint.getSignature()).getMethod();
        String methodName = method.getDeclaringClass().getSimpleName() + "." + method.getName();
        
        log.withEvent("idempotency_aspect_start")
            .with("method", methodName)
            .with("idempotencyKey", idempotencyKey)
            .info("Processing idempotent method");
        
        // Build configuration from annotation
        IdempotencyConfig config = buildConfig(idempotent);
        
        // Get request details
        String requestPath = request.getRequestURI();
        String requestMethod = request.getMethod();
        String requestBody = serializeArgs(joinPoint.getArgs());
        String userId = extractUserId();
        
        // Try to acquire lock
        IdempotencyKey key = idempotencyService.acquireLock(
            idempotencyKey, requestPath, requestMethod, requestBody, userId, config);
        
        // Check if this is a replay
        if (key.getStatus() == IdempotencyStatus.COMPLETED) {
            log.withEvent("idempotency_aspect_replay")
                .with("method", methodName)
                .with("idempotencyKey", idempotencyKey)
                .info("Replaying cached result for idempotent method");
            
            // Deserialize and return cached response
            if (key.getResponseBody() != null && idempotent.storeResponse()) {
                return objectMapper.readValue(key.getResponseBody(), method.getReturnType());
            }
            return null;
        }
        
        try {
            // Execute the method
            Object result = joinPoint.proceed();
            
            // Store successful result
            String responseBody = idempotent.storeResponse() ? 
                objectMapper.writeValueAsString(result) : null;
            
            idempotencyService.completeWithSuccess(
                idempotencyKey, requestPath, 200, responseBody, new HashMap<>());
            
            log.withEvent("idempotency_aspect_success")
                .with("method", methodName)
                .with("idempotencyKey", idempotencyKey)
                .info("Idempotent method completed successfully");
            
            return result;
            
        } catch (Exception e) {
            log.withEvent("idempotency_aspect_error")
                .with("method", methodName)
                .with("idempotencyKey", idempotencyKey)
                .withError(e)
                .error("Error in idempotent method");
            
            idempotencyService.completeWithFailure(
                idempotencyKey, requestPath, e.getMessage());
            
            throw e;
        }
    }
    
    /**
     * Extract idempotency key from request or generate from expression
     */
    private String extractIdempotencyKey(HttpServletRequest request, 
                                        ProceedingJoinPoint joinPoint,
                                        Idempotent idempotent) {
        
        // First try to get from header
        String key = request.getHeader(IDEMPOTENCY_KEY_HEADER);
        
        // If no header and expression is provided, evaluate it
        if (!StringUtils.hasText(key) && StringUtils.hasText(idempotent.keyExpression())) {
            key = evaluateKeyExpression(idempotent.keyExpression(), joinPoint);
        }
        
        return key;
    }
    
    /**
     * Evaluate SpEL expression to generate idempotency key
     */
    private String evaluateKeyExpression(String expression, ProceedingJoinPoint joinPoint) {
        try {
            StandardEvaluationContext context = new StandardEvaluationContext();
            
            // Add method arguments to context
            Method method = ((MethodSignature) joinPoint.getSignature()).getMethod();
            String[] paramNames = ((MethodSignature) joinPoint.getSignature()).getParameterNames();
            Object[] args = joinPoint.getArgs();
            
            for (int i = 0; i < paramNames.length; i++) {
                context.setVariable(paramNames[i], args[i]);
            }
            
            // Add request to context
            HttpServletRequest request = getCurrentRequest();
            if (request != null) {
                context.setVariable("request", request);
                context.setVariable("userId", extractUserId());
            }
            
            Object result = parser.parseExpression(expression).getValue(context);
            return result != null ? result.toString() : null;
            
        } catch (Exception e) {
            log.withEvent("idempotency_key_expression_error")
                .with("expression", expression)
                .withError(e)
                .error("Error evaluating idempotency key expression");
            return null;
        }
    }
    
    /**
     * Build configuration from annotation
     */
    private IdempotencyConfig buildConfig(Idempotent idempotent) {
        return IdempotencyConfig.builder()
            .enabled(true)
            .ttl(Duration.of(idempotent.ttl(), idempotent.ttlUnit()))
            .lockTimeout(Duration.ofSeconds(idempotent.lockTimeout()))
            .validateRequestBody(idempotent.validateBody())
            .allowRetry(idempotent.allowRetry())
            .maxRetries(idempotent.maxRetries())
            .requireExplicitKey(idempotent.requireKey())
            .storeResponse(idempotent.storeResponse())
            .maxResponseSize(idempotent.maxResponseSize())
            .build();
    }
    
    /**
     * Get current HTTP request
     */
    private HttpServletRequest getCurrentRequest() {
        ServletRequestAttributes attrs = 
            (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        return attrs != null ? attrs.getRequest() : null;
    }
    
    /**
     * Extract user ID from context
     */
    private String extractUserId() {
        String userId = MDC.get(Constants.Logging.MDC_USER_ID);
        
        if (userId == null) {
            HttpServletRequest request = getCurrentRequest();
            if (request != null && request.getUserPrincipal() != null) {
                userId = request.getUserPrincipal().getName();
            }
        }
        
        return userId;
    }
    
    /**
     * Serialize method arguments for request body
     */
    private String serializeArgs(Object[] args) {
        try {
            if (args == null || args.length == 0) {
                return null;
            }
            
            // Filter out non-serializable arguments
            Map<String, Object> serializableArgs = new HashMap<>();
            for (int i = 0; i < args.length; i++) {
                if (isSerializable(args[i])) {
                    serializableArgs.put("arg" + i, args[i]);
                }
            }
            
            return objectMapper.writeValueAsString(serializableArgs);
        } catch (Exception e) {
            log.withEvent("idempotency_serialize_error")
                .withError(e)
                .debug("Error serializing method arguments");
            return null;
        }
    }
    
    /**
     * Check if object is serializable
     */
    private boolean isSerializable(Object obj) {
        if (obj == null) {
            return true;
        }
        
        // Skip servlet objects
        String className = obj.getClass().getName();
        return !className.contains("jakarta.servlet") && 
               !className.contains("javax.servlet") &&
               !className.contains("org.springframework.web");
    }
}