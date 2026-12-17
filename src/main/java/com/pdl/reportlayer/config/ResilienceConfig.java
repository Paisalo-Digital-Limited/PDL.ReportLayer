package com.pdl.reportlayer.config;

import com.pdl.reportlayer.exception.BaseException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.web.client.HttpClientErrorException;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.time.Duration;

@Slf4j
@Configuration
public class ResilienceConfig {

    // ─────────────────────────────────────────────────────────────────────────
    // These @Value pull from application.resilience.* (your base yml)
    // for the DEFAULT fallback config only.
    // The "genericFallBackService" named instance is built explicitly below
    // from its own properties — completely independent.
    // ─────────────────────────────────────────────────────────────────────────

    @Value("${application.resilience.circuit-breaker.failure-rate-threshold:50}")
    private float failureRateThreshold;

    @Value("${application.resilience.circuit-breaker.wait-duration-in-open-state:10s}")
    private Duration waitDurationInOpenState;

    @Value("${application.resilience.retry.max-attempts:3}")
    private int maxRetryAttempts;

    @Value("${application.resilience.retry.wait-duration:1000}")
    private long retryWaitDuration;

    // ─────────────────────────────────────────────────────────────────────────
    // RETRY REGISTRY
    // Builds the registry with TWO named instances:
    //   "default"                — used by generic @Retry without a name
    //   "genericFallBackService" — used by @Retry(name="genericFallBackService")
    // ─────────────────────────────────────────────────────────────────────────

    @Bean
    @Primary
    public RetryRegistry retryRegistry() {
        // Default config — used as base for unnamed retries
        RetryConfig defaultConfig = RetryConfig.custom()
                .maxAttempts(maxRetryAttempts)
                .waitDuration(Duration.ofMillis(retryWaitDuration))
                .retryExceptions(IOException.class, SocketTimeoutException.class, RuntimeException.class)
                .ignoreExceptions(
                        IllegalArgumentException.class,
                        BaseException.class,
                        HttpClientErrorException.class,
                        CallNotPermittedException.class)
                .build();

        // For genericFallBackService retry config
        RetryConfig genericFallbackConfig = RetryConfig.custom()
                .maxAttempts(maxRetryAttempts)
                .waitDuration(Duration.ofMillis(retryWaitDuration))
                .retryExceptions(RuntimeException.class, IOException.class, SocketTimeoutException.class)
                .ignoreExceptions(
                        IllegalArgumentException.class,
                        BaseException.class,
                        HttpClientErrorException.class,
                        CallNotPermittedException.class)
                .build();

        RetryRegistry registry = RetryRegistry.of(defaultConfig);

        // Register the named instance explicitly so Resilience4j finds it
        registry.retry("genericFallBackService", genericFallbackConfig);
        registry.retry("vfirstSmsService", genericFallbackConfig);
        registry.retry("default", defaultConfig);

        // Startup log — proves the config is loaded
        log.info("[ResilienceConfig] RetryRegistry built. " + "genericFallBackService → maxAttempts={}, waitDuration={}ms", genericFallbackConfig.getMaxAttempts(), genericFallbackConfig.getIntervalBiFunction() != null ? retryWaitDuration : "unknown");

        return registry;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // CIRCUIT BREAKER REGISTRY
    // Same pattern — default + named "genericFallBackService" instance
    // ─────────────────────────────────────────────────────────────────────────

    @Bean
    @Primary
    public CircuitBreakerRegistry circuitBreakerRegistry() {
        // Default config
        CircuitBreakerConfig defaultConfig = providerCircuitBreakerConfig();
        CircuitBreakerConfig genericFallbackConfig = providerCircuitBreakerConfig();

        CircuitBreakerRegistry registry = CircuitBreakerRegistry.of(defaultConfig);

        // Register named instances. Providers and Protean operations MUST NOT share a breaker.
        // A voter outage must not open the circuit for bank or driving licence.
        registry.circuitBreaker("genericFallBackService", genericFallbackConfig);
        registry.circuitBreaker("vfirstSmsService", genericFallbackConfig);
        registry.circuitBreaker("default", defaultConfig);
        registry.circuitBreaker("proteanBank", genericFallbackConfig);
        registry.circuitBreaker("proteanVoter", genericFallbackConfig);
        registry.circuitBreaker("proteanDl", genericFallbackConfig);
        registry.circuitBreaker("tartanKyc", genericFallbackConfig);
        registry.circuitBreaker("idCentralKyc", genericFallbackConfig);

        log.info("[ResilienceConfig] CircuitBreakerRegistry built. " + "genericFallBackService → failureRateThreshold={}%, waitDuration={}", genericFallbackConfig.getFailureRateThreshold(), waitDurationInOpenState);

        return registry;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // CONVENIENCE BEANS — default instances for injection elsewhere
    // ─────────────────────────────────────────────────────────────────────────

    @Bean
    public Retry genericFallbackRetry(RetryRegistry registry) {
        return registry.retry("genericFallBackService");
    }

    @Bean
    public CircuitBreaker genericFallbackCircuitBreaker(CircuitBreakerRegistry registry) {
        return registry.circuitBreaker("genericFallBackService");
    }

    @Bean
    public CircuitBreaker proteanBankCircuitBreaker(CircuitBreakerRegistry registry) {
        return registry.circuitBreaker("proteanBank");
    }

    @Bean
    public CircuitBreaker proteanVoterCircuitBreaker(CircuitBreakerRegistry registry) {
        return registry.circuitBreaker("proteanVoter");
    }

    @Bean
    public CircuitBreaker proteanDlCircuitBreaker(CircuitBreakerRegistry registry) {
        return registry.circuitBreaker("proteanDl");
    }

    @Bean
    public CircuitBreaker tartanKycCircuitBreaker(CircuitBreakerRegistry registry) {
        return registry.circuitBreaker("tartanKyc");
    }

    @Bean
    public CircuitBreaker idCentralKycCircuitBreaker(CircuitBreakerRegistry registry) {
        return registry.circuitBreaker("idCentralKyc");
    }

    @Bean
    public CircuitBreaker defaultCircuitBreaker(CircuitBreakerRegistry registry) {
        return registry.circuitBreaker("default");
    }

    private CircuitBreakerConfig providerCircuitBreakerConfig() {
        return CircuitBreakerConfig.custom()
                .failureRateThreshold(failureRateThreshold)
                .waitDurationInOpenState(waitDurationInOpenState)
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .permittedNumberOfCallsInHalfOpenState(3)
                .automaticTransitionFromOpenToHalfOpenEnabled(true)
                .recordExceptions(RuntimeException.class, IOException.class, SocketTimeoutException.class)
                .ignoreExceptions(
                        IllegalArgumentException.class,
                        BaseException.class,
                        HttpClientErrorException.class,
                        CallNotPermittedException.class)
                .build();
    }

    @Bean
    public Retry defaultRetry(RetryRegistry registry) {
        return registry.retry("default");
    }

    // ─────────────────────────────────────────────────────────────────────────
    // RATE LIMITER
    // ─────────────────────────────────────────────────────────────────────────

    @Bean
    public RateLimiterRegistry rateLimiterRegistry() {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .limitForPeriod(100)
                .timeoutDuration(Duration.ofSeconds(5))
                .build();
        return RateLimiterRegistry.of(config);
    }

    @Bean
    public RateLimiter defaultRateLimiter(RateLimiterRegistry registry) {
        return registry.rateLimiter("default");
    }
}