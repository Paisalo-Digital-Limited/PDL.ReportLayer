package com.pdl.reportlayer.interceptor;

import com.pdl.reportlayer.logging.StructuredLogger;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
@ConditionalOnProperty(name = "application.rate-limit.enabled", havingValue = "true", matchIfMissing = false)
public class RateLimitingInterceptor implements HandlerInterceptor {
    
    private static final StructuredLogger log = StructuredLogger.getLogger(RateLimitingInterceptor.class);
    private final Map<String, Bucket> cache = new ConcurrentHashMap<>();
    
    @Value("${application.rate-limit.requests-per-minute:50000}")
    private int requestsPerMinute;
    
    @Value("${application.rate-limit.requests-per-hour:500000}")
    private int requestsPerHour;
    
    @Value("${application.rate-limit.enabled:true}")
    private boolean rateLimitEnabled;
    
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if (!rateLimitEnabled) {
            return true;
        }
        
        String key = getClientKey(request);
        Bucket bucket = resolveBucket(key);
        
        if (bucket.tryConsume(1)) {
            response.addHeader("X-Rate-Limit-Remaining", String.valueOf(bucket.getAvailableTokens()));
            return true;
        }

        long waitForRefill = bucket.estimateAbilityToConsume(1).getNanosToWaitForRefill() / 1_000_000_000;

        response.setStatus(429);
        response.addHeader("X-Rate-Limit-Retry-After-Seconds", String.valueOf(waitForRefill));
        response.setContentType("application/json");
        response.getWriter().write(
            "{\"error\":\"Rate limit exceeded\",\"retryAfter\":" + waitForRefill + "}"
        );

        log.withEvent("rate_limit_exceeded")
            .with("clientKey", key)
            .with("retryAfter", waitForRefill)
            .with("resource", request.getRequestURI())
            .warn("Rate limit exceeded for client");

        return false;
    }
    
    private Bucket resolveBucket(String key) {
        return cache.computeIfAbsent(key, k -> {
            Bandwidth minuteLimit = Bandwidth.builder()
                .capacity(requestsPerMinute)
                .refillIntervally(requestsPerMinute, Duration.ofMinutes(1))
                .build();
            Bandwidth hourLimit = Bandwidth.builder()
                .capacity(requestsPerHour)
                .refillIntervally(requestsPerHour, Duration.ofHours(1))
                .build();
            return Bucket.builder()
                .addLimit(minuteLimit)
                .addLimit(hourLimit)
                .build();
        });
    }
    
    private String getClientKey(HttpServletRequest request) {
        // Try to get authenticated user
        if (request.getUserPrincipal() != null) {
            return "user:" + request.getUserPrincipal().getName();
        }
        
        // Try to get API key
        String apiKey = request.getHeader("X-API-Key");
        if (apiKey != null && !apiKey.isEmpty()) {
            return "api:" + apiKey;
        }
        
        // Fall back to IP address
        String clientIp = request.getHeader("X-Forwarded-For");
        if (clientIp == null || clientIp.isEmpty()) {
            clientIp = request.getHeader("X-Real-IP");
        }
        if (clientIp == null || clientIp.isEmpty()) {
            clientIp = request.getRemoteAddr();
        } else if (clientIp.contains(",")) {
            clientIp = clientIp.split(",")[0].trim();
        }

        return "ip:" + clientIp;
    }
}