package com.pdl.reportlayer.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

import java.util.List;

/**
 * Thrown by GlobalFallbackAspect when both the primary service
 * and ALL its registered fallbacks have failed.
 *
 * Caught by GlobalExceptionHandler → returns HTTP 503.
 *
 * <p>Optionally carries the per-provider failures collected during routing so callers can surface
 * every provider's error (e.g. as a list) instead of only the last one.</p>
 */
@ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
public class ServiceUnavailableException extends RuntimeException {

    private final transient List<ProviderError> providerErrors;

    public ServiceUnavailableException(String message) {
        this(message, null, List.of());
    }

    public ServiceUnavailableException(String message, Throwable cause) {
        this(message, cause, List.of());
    }

    public ServiceUnavailableException(String message, Throwable cause, List<ProviderError> providerErrors) {
        super(message, cause);
        this.providerErrors = providerErrors != null ? List.copyOf(providerErrors) : List.of();
    }

    public List<ProviderError> getProviderErrors() {
        return providerErrors;
    }

    /**
     * One provider's failure during routing. {@code status} and {@code code} are populated when the
     * provider raised a {@link BaseException} (business/client error); they are {@code null} for
     * generic provider outages.
     */
    public record ProviderError(String provider, Integer status, String code, String message) {
    }
}
