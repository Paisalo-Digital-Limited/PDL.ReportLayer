package com.pdl.reportlayer.config;

import com.pdl.reportlayer.common.Constants;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tag;
import io.opentelemetry.api.GlobalOpenTelemetry;
import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.propagation.ContextPropagators;
import io.opentelemetry.exporter.otlp.trace.OtlpGrpcSpanExporter;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import io.opentelemetry.sdk.resources.Resource;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.export.BatchSpanProcessor;
import io.opentelemetry.sdk.trace.export.SpanExporter;
import io.opentelemetry.sdk.trace.samplers.Sampler;
import io.opentelemetry.semconv.ResourceAttributes;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.extension.trace.propagation.B3Propagator;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.autoconfigure.metrics.MeterRegistryCustomizer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.Arrays;

/**
 * OpenTelemetry configuration for distributed tracing.
 * Exports traces via gRPC to OTLP collectors. Metrics are handled
 * by Micrometer's OTLP registry (configured in application.yml).
 */
@Configuration
@ConditionalOnProperty(value = "otel.enabled", havingValue = "true", matchIfMissing = true)
public class OpenTelemetryConfig {
    
    @Value("${spring.application.name}")
    private String applicationName;
    
    @Value("${otel.exporter.otlp.endpoint:http://otel-collector:4317}")
    private String otlpEndpoint;
    
    @Value("${otel.traces.sampler.probability:0.1}")
    private double samplerProbability;
    
    @Value("${spring.profiles.active:local}")
    private String environment;
    
    @Value("${otel.service.version:1.0.0}")
    private String serviceVersion;
    
    /**
     * Creates OpenTelemetry resource with service information
     */
    @Bean
    public Resource openTelemetryResource() {
        return Resource.getDefault()
            .merge(Resource.create(Attributes.builder()
                .put(ResourceAttributes.SERVICE_NAME, applicationName)
                .put(ResourceAttributes.SERVICE_VERSION, serviceVersion)
                .put(ResourceAttributes.DEPLOYMENT_ENVIRONMENT, environment)
                .put("service.namespace", "enterprise")
                .build()));
    }
    
    /**
     * Configures OTLP span exporter for traces
     */
    @Bean
    public SpanExporter otlpSpanExporter() {
        return OtlpGrpcSpanExporter.builder()
            .setEndpoint(otlpEndpoint)
            .setTimeout(Duration.ofSeconds(30))
            .build();
    }
    
    /**
     * Creates tracer provider with batch span processor
     */
    @Bean
    public SdkTracerProvider tracerProvider(Resource resource, @Qualifier("otlpSpanExporter") SpanExporter spanExporter) {
        return SdkTracerProvider.builder()
            .addSpanProcessor(BatchSpanProcessor.builder(spanExporter)
                .setScheduleDelay(Duration.ofSeconds(5))
                .setMaxQueueSize(2048)
                .setMaxExportBatchSize(512)
                .build())
            .setResource(resource)
            .setSampler(Sampler.traceIdRatioBased(samplerProbability))
            .build();
    }
    
    /**
     * Configures OpenTelemetry SDK (tracing only; metrics handled by Micrometer OTLP registry)
     */
    @Bean
    public OpenTelemetry openTelemetry(SdkTracerProvider tracerProvider) {
        OpenTelemetrySdk openTelemetry = OpenTelemetrySdk.builder()
            .setTracerProvider(tracerProvider)
            .setPropagators(ContextPropagators.create(B3Propagator.injectingMultiHeaders()))
            .build();
        
        // Register globally
        GlobalOpenTelemetry.set(openTelemetry);
        
        return openTelemetry;
    }
    
    /**
     * Creates tracer for application use
     */
    @Bean
    public Tracer tracer(OpenTelemetry openTelemetry) {
        return openTelemetry.getTracer(applicationName, serviceVersion);
    }
    
    /**
     * Customizes Micrometer registry with common tags
     */
    @Bean
    public MeterRegistryCustomizer<MeterRegistry> metricsCommonTags() {
        return registry -> registry.config().commonTags(Arrays.asList(
            Tag.of("application", applicationName),
            Tag.of("environment", environment),
            Tag.of("version", serviceVersion)
        ));
    }
    
    /**
     * Custom metrics for JWT validation
     */
    @Bean
    public JwtMetrics jwtMetrics(MeterRegistry registry) {
        return new JwtMetrics(registry);
    }
    
    /**
     * Custom metrics for Kong validation
     */
    @Bean
    public KongMetrics kongMetrics(MeterRegistry registry) {
        return new KongMetrics(registry);
    }
    
    /**
     * Helper class for JWT validation metrics
     */
    public static class JwtMetrics {
        private final MeterRegistry registry;
        
        public JwtMetrics(MeterRegistry registry) {
            this.registry = registry;
        }
        
        public void recordValidation(boolean success) {
            registry.counter(Constants.Metrics.JWT_VALIDATION_TOTAL,
                "status", success ? "success" : "failed").increment();
        }
        
        public void recordTokenExpired() {
            registry.counter(Constants.Metrics.JWT_VALIDATION_FAILED,
                "reason", "expired").increment();
        }
        
        public void recordTokenInvalid() {
            registry.counter(Constants.Metrics.JWT_VALIDATION_FAILED,
                "reason", "invalid").increment();
        }
    }
    
    /**
     * Helper class for Kong validation metrics
     */
    public static class KongMetrics {
        private final MeterRegistry registry;
        
        public KongMetrics(MeterRegistry registry) {
            this.registry = registry;
        }
        
        public void recordValidation(boolean success) {
            registry.counter(Constants.Metrics.KONG_VALIDATION_TOTAL,
                "status", success ? "success" : "failed").increment();
        }
        
        public void recordValidationDuration(long durationMs) {
            registry.timer("kong.validation.duration").record(Duration.ofMillis(durationMs));
        }
    }
}