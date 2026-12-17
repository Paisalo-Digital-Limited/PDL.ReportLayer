package com.pdl.reportlayer.config;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.Retry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

import java.io.IOException;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class ResilienceConfigTest {

    private ResilienceConfig config;

    @BeforeEach
    void setUp() {
        config = new ResilienceConfig();
        ReflectionTestUtils.setField(config, "failureRateThreshold", 50F);
        ReflectionTestUtils.setField(config, "waitDurationInOpenState", Duration.ofSeconds(10));
        ReflectionTestUtils.setField(config, "maxRetryAttempts", 3);
        ReflectionTestUtils.setField(config, "retryWaitDuration", 100L);
    }

    @Test
    void circuitBreakerConfigEvaluatesWithinConfiguredWindow() {
        CircuitBreaker circuitBreaker = config.defaultCircuitBreaker(config.circuitBreakerRegistry());

        assertThat(circuitBreaker.getCircuitBreakerConfig().getSlidingWindowSize()).isEqualTo(10);
        assertThat(circuitBreaker.getCircuitBreakerConfig().getMinimumNumberOfCalls()).isEqualTo(5);
    }

    @Test
    void circuitBreakerRecordsOnlyDownstreamInfrastructureAndServerFailures() {
        CircuitBreaker circuitBreaker = config.defaultCircuitBreaker(config.circuitBreakerRegistry());

        assertThat(circuitBreaker.getCircuitBreakerConfig().getRecordExceptionPredicate()
            .test(new ResourceAccessException("timed out"))).isTrue();
        assertThat(circuitBreaker.getCircuitBreakerConfig().getRecordExceptionPredicate()
            .test(new HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR, "server error"))).isTrue();
        assertThat(circuitBreaker.getCircuitBreakerConfig().getRecordExceptionPredicate()
            .test(new IOException("connection reset"))).isTrue();
        assertThat(circuitBreaker.getCircuitBreakerConfig().getIgnoreExceptionPredicate()
            .test(new HttpClientErrorException(HttpStatus.BAD_REQUEST, "bad request"))).isTrue();
        assertThat(circuitBreaker.getCircuitBreakerConfig().getIgnoreExceptionPredicate()
            .test(new IllegalArgumentException("bad request"))).isTrue();
        assertThat(circuitBreaker.getCircuitBreakerConfig().getIgnoreExceptionPredicate()
            .test(new com.pdl.reportlayer.exception.BusinessException(
                com.pdl.reportlayer.exception.ErrorCode.VALIDATION_ERROR, "No records found"))).isTrue();
        assertThat(circuitBreaker.getCircuitBreakerConfig().getIgnoreExceptionPredicate()
            .test(CallNotPermittedException.createCallNotPermittedException(
                CircuitBreaker.ofDefaults("open")))).isTrue();
    }

    @Test
    void kycProviderCircuitBreakersAreIndependentInstances() {
        CircuitBreakerRegistry registry = config.circuitBreakerRegistry();

        CircuitBreaker proteanBank = config.proteanBankCircuitBreaker(registry);
        CircuitBreaker proteanVoter = config.proteanVoterCircuitBreaker(registry);
        CircuitBreaker proteanDl = config.proteanDlCircuitBreaker(registry);
        CircuitBreaker tartan = config.tartanKycCircuitBreaker(registry);
        CircuitBreaker idCentral = config.idCentralKycCircuitBreaker(registry);
        CircuitBreaker generic = config.genericFallbackCircuitBreaker(registry);

        assertThat(proteanBank).isNotSameAs(proteanVoter);
        assertThat(proteanBank).isNotSameAs(proteanDl);
        assertThat(proteanVoter).isNotSameAs(proteanDl);
        assertThat(proteanBank).isNotSameAs(tartan);
        assertThat(proteanBank).isNotSameAs(idCentral);
        assertThat(proteanBank).isNotSameAs(generic);
        assertThat(proteanBank.getName()).isEqualTo("proteanBank");
        assertThat(proteanVoter.getName()).isEqualTo("proteanVoter");
        assertThat(proteanDl.getName()).isEqualTo("proteanDl");
        assertThat(tartan.getName()).isEqualTo("tartanKyc");
        assertThat(idCentral.getName()).isEqualTo("idCentralKyc");
    }

    @Test
    void retryConfigRetriesOnlyDownstreamInfrastructureAndServerFailures() {
        Retry retry = config.defaultRetry(config.retryRegistry());

        assertThat(retry.getRetryConfig().getMaxAttempts()).isEqualTo(3);
        assertThat(retry.getRetryConfig().getIntervalBiFunction().apply(1, null)).isEqualTo(100L);
        assertThat(retry.getRetryConfig().getExceptionPredicate()
            .test(new ResourceAccessException("timed out"))).isTrue();
        assertThat(retry.getRetryConfig().getExceptionPredicate()
            .test(new HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR, "server error"))).isTrue();
        assertThat(retry.getRetryConfig().getExceptionPredicate()
            .test(new IOException("connection reset"))).isTrue();
        assertThat(retry.getRetryConfig().getExceptionPredicate()
            .test(new HttpClientErrorException(HttpStatus.BAD_REQUEST, "bad request"))).isFalse();
        assertThat(retry.getRetryConfig().getExceptionPredicate()
            .test(new IllegalArgumentException("bad request"))).isFalse();
        assertThat(retry.getRetryConfig().getExceptionPredicate()
            .test(CallNotPermittedException.createCallNotPermittedException(
                CircuitBreaker.ofDefaults("open")))).isFalse();
    }
}
