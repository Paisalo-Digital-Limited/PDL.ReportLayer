package com.pdl.reportlayer.logging;

import com.pdl.reportlayer.common.Constants;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter extends OncePerRequestFilter {
    
    private static final Logger log = LoggerFactory.getLogger(CorrelationIdFilter.class);
    
    // Remove local constants as we'll use them from Constants class
    
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) 
            throws ServletException, IOException {
        
        try {
            String correlationId = extractOrGenerateCorrelationId(request);
            String requestId = generateRequestId();
            String traceId = extractTraceId(request);
            String spanId = generateSpanId();
            
            MDC.put(Constants.Logging.MDC_CORRELATION_ID, correlationId);
            MDC.put(Constants.Logging.MDC_REQUEST_ID, requestId);
            MDC.put(Constants.Logging.MDC_TRACE_ID, traceId != null ? traceId : correlationId);
            MDC.put(Constants.Logging.MDC_SPAN_ID, spanId);
            MDC.put("method", request.getMethod());
            MDC.put("uri", request.getRequestURI());
            MDC.put("queryString", request.getQueryString());
            MDC.put("remoteAddr", request.getRemoteAddr());
            MDC.put("userAgent", request.getHeader("User-Agent"));
            
            response.setHeader(Constants.Headers.CORRELATION_ID, correlationId);
            response.setHeader(Constants.Headers.REQUEST_ID, requestId);
            
            long startTime = System.currentTimeMillis();
            MDC.put("startTime", String.valueOf(startTime));
            
            log.info("Incoming request - Method: {}, URI: {}, CorrelationId: {}", 
                request.getMethod(), request.getRequestURI(), correlationId);
            
            filterChain.doFilter(request, response);
            
            long duration = System.currentTimeMillis() - startTime;
            MDC.put("duration", String.valueOf(duration));
            MDC.put("statusCode", String.valueOf(response.getStatus()));
            
            log.info("Request completed - Status: {}, Duration: {}ms", response.getStatus(), duration);
            
        } finally {
            MDC.clear();
        }
    }
    
    private String extractOrGenerateCorrelationId(HttpServletRequest request) {
        String correlationId = request.getHeader(Constants.Headers.CORRELATION_ID);
        if (correlationId == null || correlationId.trim().isEmpty()) {
            correlationId = request.getHeader("X-B3-TraceId");
        }
        if (correlationId == null || correlationId.trim().isEmpty()) {
            correlationId = generateCorrelationId();
            log.debug("Generated new correlation ID: {}", correlationId);
        } else {
            log.debug("Using existing correlation ID: {}", correlationId);
        }
        return correlationId;
    }
    
    private String extractTraceId(HttpServletRequest request) {
        String traceId = request.getHeader("X-B3-TraceId");
        if (traceId == null || traceId.trim().isEmpty()) {
            traceId = request.getHeader("X-Trace-Id");
        }
        return traceId;
    }
    
    private String generateCorrelationId() {
        return UUID.randomUUID().toString().replace("-", "");
    }
    
    private String generateRequestId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
    
    private String generateSpanId() {
        return Long.toHexString(System.nanoTime());
    }
}