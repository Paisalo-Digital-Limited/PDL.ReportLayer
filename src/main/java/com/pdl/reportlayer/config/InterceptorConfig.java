package com.pdl.reportlayer.config;

import com.pdl.reportlayer.interceptor.PerformanceMonitoringInterceptor;
import com.pdl.reportlayer.interceptor.RateLimitingInterceptor;
import com.pdl.reportlayer.interceptor.RequestResponseLoggingInterceptor;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@RequiredArgsConstructor
public class InterceptorConfig implements WebMvcConfigurer {
    
    private static final Logger log = LoggerFactory.getLogger(InterceptorConfig.class);
    
    @Autowired(required = false)
    private RequestResponseLoggingInterceptor requestResponseLoggingInterceptor;
    
    @Autowired(required = false)
    private RateLimitingInterceptor rateLimitingInterceptor;
    
    @Autowired(required = false)
    private PerformanceMonitoringInterceptor performanceMonitoringInterceptor;
    
    @Value("${spring.profiles.active:local}")
    private String activeProfile;
    
    @Value("${application.interceptors.logging.enabled:true}")
    private boolean loggingEnabled;
    
    @Value("${application.interceptors.rate-limiting.enabled:true}")
    private boolean rateLimitingEnabled;
    
    @Value("${application.interceptors.performance.enabled:true}")
    private boolean performanceEnabled;
    
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        log.info("Configuring interceptors for profile: {}", activeProfile);
        
        // Only activate interceptors in production environment
        if ("prod".equals(activeProfile)) {
            
            // Rate Limiting Interceptor (highest priority)
            if (rateLimitingEnabled && rateLimitingInterceptor != null) {
                registry.addInterceptor(rateLimitingInterceptor)
                    .addPathPatterns("/api/**")
                    .excludePathPatterns(
                        "/api/auth/login",
                        "/api/auth/register",
                        "/api/auth/refresh",
                        "/actuator/**",
                        "/swagger-ui/**",
                        "/api-docs/**"
                    )
                    .order(Ordered.HIGHEST_PRECEDENCE);
                log.info("Rate limiting interceptor registered");
            }
            
            // Request/Response Logging Interceptor
            if (loggingEnabled && requestResponseLoggingInterceptor != null) {
                registry.addInterceptor(requestResponseLoggingInterceptor)
                    .addPathPatterns("/**")
                    .excludePathPatterns(
                        "/actuator/health/**",
                        "/swagger-ui/**",
                        "/api-docs/**",
                        "/static/**",
                        "/favicon.ico"
                    )
                    .order(1);
                log.info("Request/Response logging interceptor registered");
            }
            
            // Performance Monitoring Interceptor
            if (performanceEnabled && performanceMonitoringInterceptor != null) {
                registry.addInterceptor(performanceMonitoringInterceptor)
                    .addPathPatterns("/**")
                    .excludePathPatterns(
                        "/actuator/**",
                        "/swagger-ui/**",
                        "/api-docs/**",
                        "/static/**",
                        "/favicon.ico"
                    )
                    .order(2);
                log.info("Performance monitoring interceptor registered");
            }
            
        } else if ("dev".equals(activeProfile) || "test".equals(activeProfile) || "local".equals(activeProfile)) {
            // In dev/test/local, enable rate limiting and performance monitoring if configured

            // Rate Limiting Interceptor (if explicitly enabled)
            if (rateLimitingEnabled && rateLimitingInterceptor != null) {
                registry.addInterceptor(rateLimitingInterceptor)
                    .addPathPatterns("/api/**")
                    .excludePathPatterns(
                        "/api/auth/login",
                        "/api/auth/register",
                        "/api/auth/refresh",
                        "/actuator/**",
                        "/swagger-ui/**",
                        "/api-docs/**"
                    )
                    .order(Ordered.HIGHEST_PRECEDENCE);
                log.info("Rate limiting interceptor registered for {}", activeProfile);
            }

            // Performance monitoring
            if (performanceEnabled && performanceMonitoringInterceptor != null) {
                registry.addInterceptor(performanceMonitoringInterceptor)
                    .addPathPatterns("/api/**")
                    .order(1);
                log.info("Performance monitoring interceptor registered for {}", activeProfile);
            }
        } else {
            log.info("No interceptors registered for profile: {}", activeProfile);
        }
    }
}