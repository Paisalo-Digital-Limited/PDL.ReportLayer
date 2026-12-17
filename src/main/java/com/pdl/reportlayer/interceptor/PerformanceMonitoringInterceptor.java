package com.pdl.reportlayer.interceptor;

import com.pdl.reportlayer.logging.StructuredLogger;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;

import java.util.concurrent.TimeUnit;

@Component
@ConditionalOnProperty(name = "spring.profiles.active", havingValue = "prod")
@RequiredArgsConstructor
public class PerformanceMonitoringInterceptor implements HandlerInterceptor {
    
    private static final StructuredLogger log = StructuredLogger.getLogger(PerformanceMonitoringInterceptor.class);
    private final MeterRegistry meterRegistry;
    
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        request.setAttribute("startTime", System.currentTimeMillis());
        
        if (handler instanceof HandlerMethod) {
            HandlerMethod handlerMethod = (HandlerMethod) handler;
            String controllerName = handlerMethod.getBeanType().getSimpleName();
            String methodName = handlerMethod.getMethod().getName();
            
            request.setAttribute("controllerName", controllerName);
            request.setAttribute("methodName", methodName);
            
            meterRegistry.counter("http.requests.active",
                "controller", controllerName,
                "method", methodName
            ).increment();
        }
        
        return true;
    }
    
    @Override
    public void postHandle(HttpServletRequest request, HttpServletResponse response, Object handler,
                          ModelAndView modelAndView) throws Exception {
        // Called after handler execution, before view rendering
    }
    
    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler,
                               Exception ex) throws Exception {
        Long startTime = (Long) request.getAttribute("startTime");
        if (startTime == null) {
            return;
        }
        
        long duration = System.currentTimeMillis() - startTime;
        
        String controllerName = (String) request.getAttribute("controllerName");
        String methodName = (String) request.getAttribute("methodName");
        
        if (controllerName != null && methodName != null) {
            // Decrement active requests counter
            meterRegistry.counter("http.requests.active",
                "controller", controllerName,
                "method", methodName
            ).increment(-1);
            
            // Record request duration
            Timer.Sample sample = Timer.start(meterRegistry);
            sample.stop(Timer.builder("http.requests.duration")
                .tag("controller", controllerName)
                .tag("method", methodName)
                .tag("status", String.valueOf(response.getStatus()))
                .tag("uri", request.getRequestURI())
                .tag("http.method", request.getMethod())
                .tag("exception", ex != null ? ex.getClass().getSimpleName() : "none")
                .register(meterRegistry));
            
            // Record request count
            meterRegistry.counter("http.requests.total",
                "controller", controllerName,
                "method", methodName,
                "status", String.valueOf(response.getStatus()),
                "uri", request.getRequestURI(),
                "http.method", request.getMethod()
            ).increment();
            
            // Log performance metrics
            if (duration > 1000) {
                log.withEvent("slow_endpoint")
                    .with("controller", controllerName)
                    .with("method", methodName)
                    .with("uri", request.getRequestURI())
                    .with("duration", duration)
                    .with("status", response.getStatus())
                    .warn("Slow endpoint detected");
            }
            
            // Record error metrics
            if (ex != null) {
                meterRegistry.counter("http.requests.errors",
                    "controller", controllerName,
                    "method", methodName,
                    "exception", ex.getClass().getSimpleName()
                ).increment();
            }
        }
        
        // Record general metrics
        meterRegistry.summary("http.response.size").record(response.getBufferSize());
        
        // Custom business metrics
        recordBusinessMetrics(request, response, duration);
    }
    
    private void recordBusinessMetrics(HttpServletRequest request, HttpServletResponse response, long duration) {
        String uri = request.getRequestURI();
        
        // Record API usage by endpoint category
        if (uri.startsWith("/api/")) {
            String category = extractCategory(uri);
            meterRegistry.counter("business.api.usage",
                "category", category,
                "method", request.getMethod()
            ).increment();
            
            meterRegistry.timer("business.api.duration",
                "category", category,
                "method", request.getMethod()
            ).record(duration, TimeUnit.MILLISECONDS);
        }
        
        // Record authentication metrics
        if (uri.contains("/auth/")) {
            meterRegistry.counter("business.auth.attempts",
                "endpoint", uri,
                "status", response.getStatus() == 200 ? "success" : "failure"
            ).increment();
        }
        
        // Record data access patterns
        if (request.getMethod().equals("GET") && response.getStatus() == 200) {
            meterRegistry.counter("business.data.reads",
                "resource", extractResource(uri)
            ).increment();
        } else if ((request.getMethod().equals("POST") || request.getMethod().equals("PUT")) 
                   && response.getStatus() < 300) {
            meterRegistry.counter("business.data.writes",
                "resource", extractResource(uri),
                "method", request.getMethod()
            ).increment();
        }
    }
    
    private String extractCategory(String uri) {
        String[] parts = uri.split("/");
        if (parts.length >= 3) {
            return parts[2];
        }
        return "unknown";
    }
    
    private String extractResource(String uri) {
        String[] parts = uri.split("/");
        if (parts.length >= 3) {
            return parts[parts.length - 1].split("\\?")[0];
        }
        return "unknown";
    }
}