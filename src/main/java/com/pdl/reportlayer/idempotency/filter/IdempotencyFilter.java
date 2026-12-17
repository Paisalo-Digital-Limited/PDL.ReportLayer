package com.pdl.reportlayer.idempotency.filter;

import com.pdl.reportlayer.common.Constants;
import com.pdl.reportlayer.idempotency.exception.IdempotencyException;
import com.pdl.reportlayer.idempotency.model.IdempotencyConfig;
import com.pdl.reportlayer.idempotency.model.IdempotencyKey;
import com.pdl.reportlayer.idempotency.model.IdempotencyStatus;
import com.pdl.reportlayer.idempotency.service.IdempotencyService;
import com.pdl.reportlayer.logging.StructuredLogger;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Filter for handling idempotent requests using Redis.
 * Ensures exactly-once processing for critical operations.
 * Note: Registered via FilterRegistrationBean in IdempotencyConfig, not as @Component
 */
@ConditionalOnProperty(value = "idempotency.enabled", havingValue = "true")
@RequiredArgsConstructor
public class IdempotencyFilter extends OncePerRequestFilter {
    
    private static final StructuredLogger log = StructuredLogger.getLogger(IdempotencyFilter.class);
    private static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";
    private static final String IDEMPOTENCY_KEY_MDC = "idempotencyKey";
    
    private final IdempotencyService idempotencyService;
    private final ObjectMapper objectMapper;
    private final AntPathMatcher pathMatcher = new AntPathMatcher();
    
    @Value("#{'${idempotency.enabled-paths:/api/*/payments,/api/*/orders,/api/*/transactions}'.split(',')}")
    private List<String> enabledPaths;
    
    @Value("${idempotency.default-ttl:86400}")
    private long defaultTtlSeconds;
    
    @Value("${idempotency.lock-timeout:30}")
    private long lockTimeoutSeconds;
    
    @Value("${idempotency.validate-body:true}")
    private boolean validateBody;
    
    @Value("${idempotency.auto-generate:false}")
    private boolean autoGenerateKey;
    
    @Value("${idempotency.max-response-size:1048576}")
    private int maxResponseSize;
    
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, 
                                  FilterChain filterChain) throws ServletException, IOException {
        
        // Check if idempotency is required for this path
        if (!isIdempotencyRequired(request)) {
            filterChain.doFilter(request, response);
            return;
        }

        // Mark that this request is being processed by the filter
        // This prevents the IdempotencyAspect from also processing it
        request.setAttribute("idempotency.processed", true);

        // Wrap request and response for body caching
        ContentCachingRequestWrapper wrappedRequest = new ContentCachingRequestWrapper(request);
        ContentCachingResponseWrapper wrappedResponse = new ContentCachingResponseWrapper(response);
        
        String idempotencyKey = extractIdempotencyKey(wrappedRequest);
        
        if (!StringUtils.hasText(idempotencyKey)) {
            if (autoGenerateKey) {
                idempotencyKey = generateIdempotencyKey(wrappedRequest);
            } else {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST, 
                    "Idempotency-Key header is required for this endpoint");
                return;
            }
        }
        
        MDC.put(IDEMPOTENCY_KEY_MDC, idempotencyKey);
        
        try {
            processIdempotentRequest(idempotencyKey, wrappedRequest, wrappedResponse, filterChain);
        } catch (IdempotencyException e) {
            handleIdempotencyException(e, response);
        } finally {
            MDC.remove(IDEMPOTENCY_KEY_MDC);
            wrappedResponse.copyBodyToResponse();
        }
    }
    
    /**
     * Process idempotent request
     */
    private void processIdempotentRequest(String idempotencyKey, 
                                         ContentCachingRequestWrapper request,
                                         ContentCachingResponseWrapper response, 
                                         FilterChain filterChain) throws IOException, ServletException {
        
        String requestPath = request.getRequestURI();
        String requestMethod = request.getMethod();
        String requestBody = extractRequestBody(request);
        String userId = extractUserId(request);
        
        // Build configuration
        IdempotencyConfig config = IdempotencyConfig.builder()
            .enabled(true)
            .ttl(Duration.ofSeconds(defaultTtlSeconds))
            .lockTimeout(Duration.ofSeconds(lockTimeoutSeconds))
            .validateRequestBody(validateBody)
            .maxResponseSize(maxResponseSize)
            .build();
        
        // Try to acquire idempotency lock
        IdempotencyKey key = idempotencyService.acquireLock(
            idempotencyKey, requestPath, requestMethod, requestBody, userId, config);
        
        // Check if this is a replay
        if (key.getStatus() == IdempotencyStatus.COMPLETED) {
            replayResponse(key, response);
            return;
        }
        
        try {
            // Process the request
            filterChain.doFilter(request, response);
            
            // Capture response
            int responseStatus = response.getStatus();
            String responseBody = extractResponseBody(response);
            Map<String, String> responseHeaders = extractResponseHeaders(response);
            
            // Mark as complete based on status
            if (responseStatus >= 200 && responseStatus < 300) {
                idempotencyService.completeWithSuccess(
                    idempotencyKey, requestPath, responseStatus, 
                    responseBody, responseHeaders);
            } else if (responseStatus >= 500) {
                // Server errors - allow retry
                idempotencyService.completeWithFailure(
                    idempotencyKey, requestPath, 
                    "Server error: " + responseStatus);
            } else {
                // Client errors - mark as complete (no retry)
                idempotencyService.completeWithSuccess(
                    idempotencyKey, requestPath, responseStatus, 
                    responseBody, responseHeaders);
            }
            
        } catch (Exception e) {
            log.withEvent("idempotency_processing_error")
                .with("idempotencyKey", idempotencyKey)
                .withError(e)
                .error("Error processing idempotent request");
            
            idempotencyService.completeWithFailure(
                idempotencyKey, requestPath, e.getMessage());
            throw e;
        }
    }
    
    /**
     * Replay cached response for completed idempotent request
     */
    private void replayResponse(IdempotencyKey key, HttpServletResponse response) 
            throws IOException {
        
        log.withEvent("idempotency_replay")
            .with("idempotencyKey", key.getIdempotencyKey())
            .with("originalStatus", key.getResponseStatus())
            .info("Replaying cached response for idempotent request");
        
        // Set status
        if (key.getResponseStatus() != null) {
            response.setStatus(key.getResponseStatus());
        }
        
        // Set headers
        if (key.getResponseHeaders() != null) {
            key.getResponseHeaders().forEach(response::setHeader);
        }
        
        // Add idempotency header to indicate replay
        response.setHeader("X-Idempotency-Replay", "true");
        response.setHeader("X-Idempotency-Key", key.getIdempotencyKey());
        
        // Write body
        if (key.getResponseBody() != null) {
            response.setContentType("application/json");
            response.getWriter().write(key.getResponseBody());
        }
    }
    
    /**
     * Handle idempotency exceptions
     */
    private void handleIdempotencyException(IdempotencyException e, HttpServletResponse response) 
            throws IOException {
        
        log.withEvent("idempotency_exception")
            .with("error", e.getMessage())
            .warn("Idempotency exception occurred");
        
        response.setStatus(HttpServletResponse.SC_CONFLICT);
        response.setContentType("application/json");
        
        Map<String, Object> errorResponse = new HashMap<>();
        errorResponse.put("error", "Idempotency conflict");
        errorResponse.put("message", e.getMessage());
        errorResponse.put("timestamp", System.currentTimeMillis());
        
        if (e.getMessage().contains("currently being processed")) {
            response.setHeader("Retry-After", "5");
            errorResponse.put("retryAfter", 5);
        }
        
        response.getWriter().write(objectMapper.writeValueAsString(errorResponse));
    }
    
    /**
     * Check if idempotency is required for this request
     */
    private boolean isIdempotencyRequired(HttpServletRequest request) {
        // Only for POST, PUT, PATCH methods
        String method = request.getMethod();
        if (!("POST".equals(method) || "PUT".equals(method) || "PATCH".equals(method))) {
            return false;
        }
        
        // Check if path matches enabled patterns
        String path = request.getRequestURI();
        return enabledPaths.stream()
            .anyMatch(pattern -> pathMatcher.match(pattern, path));
    }
    
    /**
     * Extract idempotency key from request
     */
    private String extractIdempotencyKey(HttpServletRequest request) {
        return request.getHeader(IDEMPOTENCY_KEY_HEADER);
    }
    
    /**
     * Generate idempotency key if auto-generation is enabled
     */
    private String generateIdempotencyKey(HttpServletRequest request) {
        // Generate based on user + path + timestamp
        String userId = extractUserId(request);
        String path = request.getRequestURI();
        long timestamp = System.currentTimeMillis() / 1000; // Second precision
        
        return String.format("%s-%s-%d-%s", 
            userId != null ? userId : "anonymous",
            path.replaceAll("/", "-"),
            timestamp,
            UUID.randomUUID().toString().substring(0, 8));
    }
    
    /**
     * Extract user ID from request context
     */
    private String extractUserId(HttpServletRequest request) {
        // Try to get from MDC (set by JWT filter)
        String userId = MDC.get(Constants.Logging.MDC_USER_ID);
        
        // Try to get from header
        if (userId == null) {
            userId = request.getHeader("X-User-Id");
        }
        
        // Try to get from JWT principal
        if (userId == null && request.getUserPrincipal() != null) {
            userId = request.getUserPrincipal().getName();
        }
        
        return userId;
    }
    
    /**
     * Extract request body
     */
    private String extractRequestBody(ContentCachingRequestWrapper request) {
        byte[] content = request.getContentAsByteArray();
        if (content.length > 0) {
            return new String(content, StandardCharsets.UTF_8);
        }
        return null;
    }
    
    /**
     * Extract response body
     */
    private String extractResponseBody(ContentCachingResponseWrapper response) {
        byte[] content = response.getContentAsByteArray();
        if (content.length > 0 && content.length <= maxResponseSize) {
            return new String(content, StandardCharsets.UTF_8);
        }
        return null;
    }
    
    /**
     * Extract response headers
     */
    private Map<String, String> extractResponseHeaders(ContentCachingResponseWrapper response) {
        return response.getHeaderNames().stream()
            .filter(name -> !name.toLowerCase().contains("cookie"))
            .collect(Collectors.toMap(
                name -> name,
                name -> response.getHeader(name),
                (v1, v2) -> v1
            ));
    }
}