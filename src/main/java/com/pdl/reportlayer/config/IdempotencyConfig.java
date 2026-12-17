package com.pdl.reportlayer.config;

import com.pdl.reportlayer.idempotency.filter.IdempotencyFilter;
import com.pdl.reportlayer.idempotency.service.IdempotencyService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.core.Ordered;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Configuration for idempotency support.
 * Enables idempotent request processing using Redis.
 */
@Configuration
@EnableAspectJAutoProxy
@EnableScheduling
@ConditionalOnProperty(value = "idempotency.enabled", havingValue = "true")
public class IdempotencyConfig {

    /**
     * Create IdempotencyFilter bean (no longer auto-registered as @Component)
     */
    @Bean
    public IdempotencyFilter idempotencyFilter(IdempotencyService idempotencyService,
                                               ObjectMapper objectMapper) {
        return new IdempotencyFilter(idempotencyService, objectMapper);
    }

    /**
     * Register idempotency filter with proper order
     * This ensures the filter runs AFTER authentication
     */
    @Bean
    public FilterRegistrationBean<IdempotencyFilter> idempotencyFilterRegistration(
            IdempotencyFilter idempotencyFilter) {

        FilterRegistrationBean<IdempotencyFilter> registration = new FilterRegistrationBean<>();
        registration.setFilter(idempotencyFilter);
        registration.addUrlPatterns("/api/*");
        registration.setName("idempotencyFilter");
        // Run after authentication but before rate limiting
        registration.setOrder(Ordered.LOWEST_PRECEDENCE - 100);
        return registration;
    }
    
    /**
     * Scheduled task for cleanup (optional - Redis TTL handles most cleanup)
     */
    @Scheduled(cron = "${idempotency.cleanup.cron:0 0 * * * *}") // Every hour
    public void cleanupExpiredKeys() {
        // Redis handles TTL automatically, but this can be used for additional cleanup
        // or metrics collection
    }
}