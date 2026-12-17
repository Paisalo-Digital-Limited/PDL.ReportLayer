package com.pdl.reportlayer.interceptor;

import com.pdl.reportlayer.logging.StructuredLogger;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.util.ContentCachingRequestWrapper;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;

@Component
@ConditionalOnProperty(name = "spring.profiles.active", havingValue = "prod")
@RequiredArgsConstructor
public class RequestResponseLoggingInterceptor implements HandlerInterceptor {
    
    private static final StructuredLogger log = StructuredLogger.getLogger(RequestResponseLoggingInterceptor.class);
    private static final Set<String> SENSITIVE_HEADERS = Set.of(
        "authorization", "x-api-key", "x-auth-token", "cookie", "set-cookie"
    );
    private static final int MAX_PAYLOAD_LENGTH = 10000;
    
    private final ObjectMapper objectMapper;
    
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        long startTime = System.currentTimeMillis();
        request.setAttribute("startTime", startTime);
        
        if (shouldLogRequest(request)) {
            Map<String, Object> requestInfo = new HashMap<>();
            requestInfo.put("method", request.getMethod());
            requestInfo.put("uri", request.getRequestURI());
            requestInfo.put("queryString", request.getQueryString());
            requestInfo.put("remoteAddr", request.getRemoteAddr());
            requestInfo.put("headers", sanitizeHeaders(request));
            requestInfo.put("correlationId", MDC.get("correlationId"));
            
            if (request instanceof ContentCachingRequestWrapper) {
                String payload = getRequestPayload((ContentCachingRequestWrapper) request);
                if (payload != null) {
                    requestInfo.put("payload", truncatePayload(payload));
                }
            }
            
            log.withEvent("http_request")
                .with("requestInfo", requestInfo)
                .info("Incoming HTTP request");
        }
        
        return true;
    }
    
    @Override
    public void postHandle(HttpServletRequest request, HttpServletResponse response, Object handler,
                          ModelAndView modelAndView) throws Exception {
        // This method is called after the handler method is executed
        // but before the view is rendered (if applicable)
    }
    
    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler,
                               Exception ex) throws Exception {
        long startTime = (Long) request.getAttribute("startTime");
        long duration = System.currentTimeMillis() - startTime;
        
        if (shouldLogResponse(request)) {
            Map<String, Object> responseInfo = new HashMap<>();
            responseInfo.put("status", response.getStatus());
            responseInfo.put("duration", duration);
            responseInfo.put("correlationId", MDC.get("correlationId"));
            
            if (response instanceof ContentCachingResponseWrapper) {
                String payload = getResponsePayload((ContentCachingResponseWrapper) response);
                if (payload != null) {
                    responseInfo.put("payload", truncatePayload(payload));
                }
            }
            
            if (ex != null) {
                responseInfo.put("error", ex.getClass().getSimpleName());
                responseInfo.put("errorMessage", ex.getMessage());
            }
            
            log.withEvent("http_response")
                .with("responseInfo", responseInfo)
                .info("HTTP response completed");
        }
        
        // Log slow requests
        if (duration > 1000) {
            log.withEvent("slow_request")
                .with("uri", request.getRequestURI())
                .with("method", request.getMethod())
                .with("duration", duration)
                .warn("Slow request detected");
        }
    }
    
    private Map<String, String> sanitizeHeaders(HttpServletRequest request) {
        Map<String, String> headers = new HashMap<>();
        Enumeration<String> headerNames = request.getHeaderNames();
        
        while (headerNames.hasMoreElements()) {
            String headerName = headerNames.nextElement();
            if (SENSITIVE_HEADERS.contains(headerName.toLowerCase())) {
                headers.put(headerName, "[REDACTED]");
            } else {
                headers.put(headerName, request.getHeader(headerName));
            }
        }
        
        return headers;
    }
    
    private String getRequestPayload(ContentCachingRequestWrapper request) {
        byte[] content = request.getContentAsByteArray();
        if (content.length > 0) {
            return new String(content, StandardCharsets.UTF_8);
        }
        return null;
    }
    
    private String getResponsePayload(ContentCachingResponseWrapper response) throws IOException {
        byte[] content = response.getContentAsByteArray();
        if (content.length > 0) {
            response.copyBodyToResponse();
            return new String(content, StandardCharsets.UTF_8);
        }
        return null;
    }
    
    private String truncatePayload(String payload) {
        if (payload == null) {
            return null;
        }
        if (payload.length() <= MAX_PAYLOAD_LENGTH) {
            return payload;
        }
        return payload.substring(0, MAX_PAYLOAD_LENGTH) + "... [truncated]";
    }
    
    private boolean shouldLogRequest(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return !uri.startsWith("/actuator/health") && 
               !uri.startsWith("/favicon.ico") &&
               !uri.contains("/static/");
    }
    
    private boolean shouldLogResponse(HttpServletRequest request) {
        return shouldLogRequest(request);
    }
}