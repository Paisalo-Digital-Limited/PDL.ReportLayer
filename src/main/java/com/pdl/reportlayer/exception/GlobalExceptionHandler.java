package com.pdl.reportlayer.exception;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingPathVariableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;


@Slf4j
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
@RequiredArgsConstructor
public class GlobalExceptionHandler {
    private static final String CORRELATION_ID_KEY = "correlationId";
    private static final String PROBLEM_BASE_URL = "https://api.enterprise.com/problems";
    private static final String GENERIC_SERVICE_UNAVAILABLE_DETAIL =
            "The requested service is temporarily unavailable due to high failure rates. Please try again later.";
    
    @ExceptionHandler(BaseException.class)
    public ResponseEntity<ProblemDetail> handleBaseException(BaseException ex, HttpServletRequest request) {
        if (isProviderScopedError(ex)) {
            logProviderBusinessError(ex);
        } else {
            log.error("Application exception occurred: {}", ex.getMessage(), ex);
        }

        ProblemDetail problemDetail = ProblemDetail.builder()
            .type(PROBLEM_BASE_URL + "/" + ex.getErrorCode().getCode())
            .title(ex.getErrorCode().getMessage())
            .status(ex.getErrorCode().getHttpStatus().value())
            .detail(ex.getMessage())
            .instance(request.getRequestURI())
            .timestamp(Instant.now())
            .correlationId(ex.getCorrelationId())
            .errorCode(ex.getErrorCode().getCode())
            .errors(null)
            .metadata(ex.getDetails())
            .build();
        
        return ResponseEntity.status(ex.getErrorCode().getHttpStatus()).body(problemDetail);
    }
    
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleValidationException(MethodArgumentNotValidException ex, HttpServletRequest request) {
        List<ProblemDetail.FieldError> fieldErrors = ex.getBindingResult().getFieldErrors().stream()
            .map(this::createFieldError)
            .collect(Collectors.toList());
        
        ProblemDetail problemDetail = ProblemDetail.builder()
            .type(PROBLEM_BASE_URL + "/validation-error")
            .title("Validation failed")
            .status(HttpStatus.BAD_REQUEST.value())
            .detail("One or more fields have validation errors")
            .instance(request.getRequestURI())
            .timestamp(Instant.now())
            .correlationId(org.slf4j.MDC.get("correlationId"))
            .errorCode(ErrorCode.VALIDATION_ERROR.getCode())
            .errors(fieldErrors)
            .build();
        
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(problemDetail);
    }
    
    @ExceptionHandler(jakarta.validation.ConstraintViolationException.class)
    public ResponseEntity<ProblemDetail> handleConstraintViolation(jakarta.validation.ConstraintViolationException ex, HttpServletRequest request) {
        List<ProblemDetail.FieldError> fieldErrors = new ArrayList<>();
        for (ConstraintViolation<?> violation : ex.getConstraintViolations()) {
            String code = violation.getConstraintDescriptor().getAnnotation().annotationType().getSimpleName();
            String field = violation.getPropertyPath().toString();
            Object rejectedValue = scalarOrNull(violation.getInvalidValue());
            fieldErrors.add(ProblemDetail.FieldError.builder()
                .field(field)
                .rejectedValue(rejectedValue)
                .message(violation.getMessage())
                .code(code)
                .build());
        }
        
        ProblemDetail problemDetail = ProblemDetail.builder()
            .type(PROBLEM_BASE_URL + "/constraint-violation")
            .title("Constraint violation")
            .status(HttpStatus.BAD_REQUEST.value())
            .detail("Constraint validation failed")
            .instance(request.getRequestURI())
            .timestamp(Instant.now())
            .correlationId(org.slf4j.MDC.get("correlationId"))
            .errorCode(ErrorCode.VALIDATION_ERROR.getCode())
            .errors(fieldErrors)
            .build();
        
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(problemDetail);
    }
    
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ProblemDetail> handleDataIntegrityViolation(DataIntegrityViolationException ex, HttpServletRequest request) {
        log.error("Data integrity violation: {}", ex.getMessage());
        
        String detail = "Data integrity constraint violated";
        if (ex.getMessage() != null && ex.getMessage().contains("duplicate")) {
            detail = "Duplicate entry detected";
        }
        
        ProblemDetail problemDetail = ProblemDetail.builder()
            .type(PROBLEM_BASE_URL + "/data-integrity-violation")
            .title("Data integrity violation")
            .status(HttpStatus.CONFLICT.value())
            .detail(detail)
            .instance(request.getRequestURI())
            .timestamp(Instant.now())
            .correlationId(org.slf4j.MDC.get("correlationId"))
            .errorCode(ErrorCode.DATABASE_ERROR.getCode())
            .build();
        
        return ResponseEntity.status(HttpStatus.CONFLICT).body(problemDetail);
    }
    
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<ProblemDetail> handleOptimisticLock(OptimisticLockingFailureException ex, HttpServletRequest request) {
        ProblemDetail problemDetail = ProblemDetail.builder()
            .type(PROBLEM_BASE_URL + "/optimistic-lock")
            .title("Concurrent modification detected")
            .status(HttpStatus.CONFLICT.value())
            .detail("The resource was modified by another transaction")
            .instance(request.getRequestURI())
            .timestamp(Instant.now())
            .correlationId(org.slf4j.MDC.get("correlationId"))
            .errorCode(ErrorCode.OPTIMISTIC_LOCK_ERROR.getCode())
            .build();
        
        return ResponseEntity.status(HttpStatus.CONFLICT).body(problemDetail);
    }
    
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ProblemDetail> handleAuthentication(AuthenticationException ex, HttpServletRequest request) {
        ProblemDetail problemDetail = ProblemDetail.builder()
            .type(PROBLEM_BASE_URL + "/authentication-failed")
            .title("Authentication failed")
            .status(HttpStatus.UNAUTHORIZED.value())
            .detail(ex.getMessage())
            .instance(request.getRequestURI())
            .timestamp(Instant.now())
            .correlationId(org.slf4j.MDC.get("correlationId"))
            .errorCode(ErrorCode.AUTHENTICATION_FAILED.getCode())
            .build();
        
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(problemDetail);
    }
    
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
        ProblemDetail problemDetail = ProblemDetail.builder()
            .type(PROBLEM_BASE_URL + "/access-denied")
            .title("Access denied")
            .status(HttpStatus.FORBIDDEN.value())
            .detail("You do not have permission to access this resource")
            .instance(request.getRequestURI())
            .timestamp(Instant.now())
            .correlationId(org.slf4j.MDC.get("correlationId"))
            .errorCode(ErrorCode.ACCESS_DENIED.getCode())
            .build();
        
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(problemDetail);
    }
    
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ProblemDetail> handleHttpMessageNotReadable(HttpMessageNotReadableException ex, HttpServletRequest request) {
        // Spring wraps JSON/body parse failures; the useful text (field name, type mismatch, etc.)
        // is usually on the root cause (e.g. Jackson), not on HttpMessageNotReadable itself.
        String specific = null;
        try {
            Throwable cause = ex.getMostSpecificCause();
            specific = cause != null ? cause.getMessage() : ex.getMessage();
        } catch (Exception ignored) {
            specific = ex.getMessage();
        }

        // Cap length for logs and ProblemDetail.detail so responses stay bounded.
        if (specific != null && specific.length() > 500) {
            specific = specific.substring(0, 500);
        }

        log.warn("Request body could not be parsed for {}. Cause: {}", request.getRequestURI(), specific);

        ProblemDetail problemDetail = ProblemDetail.builder()
            .type(PROBLEM_BASE_URL + "/invalid-request")
            .title("Invalid request format")
            .status(HttpStatus.BAD_REQUEST.value())
            .detail(specific != null && !specific.isBlank() ? specific : "The request body could not be parsed")
            .instance(request.getRequestURI())
            .timestamp(Instant.now())
            .correlationId(org.slf4j.MDC.get("correlationId"))
            .errorCode(ErrorCode.INVALID_REQUEST.getCode())
            .build();
        
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(problemDetail);
    }
    
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ProblemDetail> handleMaxUploadSize(MaxUploadSizeExceededException ex, HttpServletRequest request) {
        ProblemDetail problemDetail = ProblemDetail.builder()
            .type(PROBLEM_BASE_URL + "/payload-too-large")
            .title("Payload too large")
            .status(HttpStatus.PAYLOAD_TOO_LARGE.value())
            .detail("The uploaded file exceeds the maximum allowed size")
            .instance(request.getRequestURI())
            .timestamp(Instant.now())
            .correlationId(org.slf4j.MDC.get("correlationId"))
            .errorCode(ErrorCode.PAYLOAD_TOO_LARGE.getCode())
            .build();

        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(problemDetail);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ProblemDetail> handleIllegalArgument(IllegalArgumentException ex, HttpServletRequest request) {
        log.warn("Invalid argument: {}", ex.getMessage());

        ProblemDetail problemDetail = ProblemDetail.builder()
            .type(PROBLEM_BASE_URL + "/invalid-argument")
            .title("Invalid argument")
            .status(HttpStatus.BAD_REQUEST.value())
            .detail(ex.getMessage())
            .instance(request.getRequestURI())
            .timestamp(Instant.now())
            .correlationId(org.slf4j.MDC.get("correlationId"))
            .errorCode(ErrorCode.VALIDATION_ERROR.getCode())
            .build();

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(problemDetail);
    }

    // =========================================================================
    // REQUEST PARAMETER EXCEPTIONS
    // =========================================================================

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ProblemDetail> handleMissingParameter(MissingServletRequestParameterException ex, HttpServletRequest request) {
        log.warn("Missing request parameter: {}", ex.getParameterName());

        List<ProblemDetail.FieldError> errors = List.of(
            ProblemDetail.FieldError.builder()
                .field(ex.getParameterName())
                .message("Required parameter '" + ex.getParameterName() + "' of type " + ex.getParameterType() + " is missing")
                .code("Required")
                .build()
        );

        ProblemDetail problemDetail = ProblemDetail.builder()
            .type(PROBLEM_BASE_URL + "/missing-parameter")
            .title("Missing required parameter")
            .status(HttpStatus.BAD_REQUEST.value())
            .detail("Required request parameter '" + ex.getParameterName() + "' is not present")
            .instance(request.getRequestURI())
            .timestamp(Instant.now())
            .correlationId(org.slf4j.MDC.get("correlationId"))
            .errorCode(ErrorCode.MISSING_PARAMETER.getCode())
            .errors(errors)
            .build();

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(problemDetail);
    }

    @ExceptionHandler(MissingPathVariableException.class)
    public ResponseEntity<ProblemDetail> handleMissingPathVariable(MissingPathVariableException ex, HttpServletRequest request) {
        log.warn("Missing path variable: {}", ex.getVariableName());

        List<ProblemDetail.FieldError> errors = List.of(
            ProblemDetail.FieldError.builder()
                .field(ex.getVariableName())
                .message("Required path variable '" + ex.getVariableName() + "' is missing")
                .code("Required")
                .build()
        );

        ProblemDetail problemDetail = ProblemDetail.builder()
            .type(PROBLEM_BASE_URL + "/missing-path-variable")
            .title("Missing required path variable")
            .status(HttpStatus.BAD_REQUEST.value())
            .detail("Required path variable '" + ex.getVariableName() + "' is not present")
            .instance(request.getRequestURI())
            .timestamp(Instant.now())
            .correlationId(org.slf4j.MDC.get("correlationId"))
            .errorCode(ErrorCode.MISSING_PARAMETER.getCode())
            .errors(errors)
            .build();

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(problemDetail);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ProblemDetail> handleTypeMismatch(MethodArgumentTypeMismatchException ex, HttpServletRequest request) {
        log.warn("Type mismatch for parameter '{}': expected {}, got '{}'",
            ex.getName(), ex.getRequiredType(), ex.getValue());

        String expectedType = ex.getRequiredType() != null ? ex.getRequiredType().getSimpleName() : "unknown";

        List<ProblemDetail.FieldError> errors = List.of(
            ProblemDetail.FieldError.builder()
                .field(ex.getName())
                .rejectedValue(ex.getValue())
                .message("Parameter '" + ex.getName() + "' must be of type " + expectedType)
                .code("TypeMismatch")
                .build()
        );

        ProblemDetail problemDetail = ProblemDetail.builder()
            .type(PROBLEM_BASE_URL + "/type-mismatch")
            .title("Invalid parameter type")
            .status(HttpStatus.BAD_REQUEST.value())
            .detail("Failed to convert parameter '" + ex.getName() + "' to required type " + expectedType)
            .instance(request.getRequestURI())
            .timestamp(Instant.now())
            .correlationId(org.slf4j.MDC.get("correlationId"))
            .errorCode(ErrorCode.INVALID_PARAMETER.getCode())
            .errors(errors)
            .build();

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(problemDetail);
    }

    // =========================================================================
    // HTTP METHOD & MEDIA TYPE EXCEPTIONS
    // =========================================================================

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ProblemDetail> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex, HttpServletRequest request) {
        log.warn("Method not supported: {} for {}", ex.getMethod(), request.getRequestURI());

        String supportedMethods = ex.getSupportedHttpMethods() != null
            ? ex.getSupportedHttpMethods().stream().map(Object::toString).collect(Collectors.joining(", "))
            : "none";

        ProblemDetail problemDetail = ProblemDetail.builder()
            .type(PROBLEM_BASE_URL + "/method-not-allowed")
            .title("HTTP method not allowed")
            .status(HttpStatus.METHOD_NOT_ALLOWED.value())
            .detail("Method '" + ex.getMethod() + "' is not supported. Supported methods: " + supportedMethods)
            .instance(request.getRequestURI())
            .timestamp(Instant.now())
            .correlationId(org.slf4j.MDC.get("correlationId"))
            .errorCode(ErrorCode.INVALID_REQUEST.getCode())
            .build();

        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).body(problemDetail);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ProblemDetail> handleMediaTypeNotSupported(HttpMediaTypeNotSupportedException ex, HttpServletRequest request) {
        log.warn("Media type not supported: {}", ex.getContentType());

        String supportedTypes = ex.getSupportedMediaTypes().stream()
            .map(Object::toString)
            .collect(Collectors.joining(", "));

        ProblemDetail problemDetail = ProblemDetail.builder()
            .type(PROBLEM_BASE_URL + "/unsupported-media-type")
            .title("Unsupported media type")
            .status(HttpStatus.UNSUPPORTED_MEDIA_TYPE.value())
            .detail("Content-Type '" + ex.getContentType() + "' is not supported. Supported types: " + supportedTypes)
            .instance(request.getRequestURI())
            .timestamp(Instant.now())
            .correlationId(org.slf4j.MDC.get("correlationId"))
            .errorCode(ErrorCode.INVALID_REQUEST.getCode())
            .build();

        return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE).body(problemDetail);
    }

    // =========================================================================
    // RESOURCE NOT FOUND EXCEPTIONS
    // =========================================================================

    @ExceptionHandler(NoHandlerFoundException.class)
    public ResponseEntity<ProblemDetail> handleNoHandlerFound(NoHandlerFoundException ex, HttpServletRequest request) {
        log.warn("No handler found for {} {}", ex.getHttpMethod(), ex.getRequestURL());

        ProblemDetail problemDetail = ProblemDetail.builder()
            .type(PROBLEM_BASE_URL + "/endpoint-not-found")
            .title("Endpoint not found")
            .status(HttpStatus.NOT_FOUND.value())
            .detail("No endpoint found for " + ex.getHttpMethod() + " " + ex.getRequestURL())
            .instance(request.getRequestURI())
            .timestamp(Instant.now())
            .correlationId(org.slf4j.MDC.get("correlationId"))
            .errorCode(ErrorCode.RESOURCE_NOT_FOUND.getCode())
            .build();

        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(problemDetail);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ProblemDetail> handleNoResourceFound(NoResourceFoundException ex, HttpServletRequest request) {
        log.warn("No resource found: {}", ex.getResourcePath());

        ProblemDetail problemDetail = ProblemDetail.builder()
            .type(PROBLEM_BASE_URL + "/resource-not-found")
            .title("Resource not found")
            .status(HttpStatus.NOT_FOUND.value())
            .detail("No resource found at path: " + ex.getResourcePath())
            .instance(request.getRequestURI())
            .timestamp(Instant.now())
            .correlationId(org.slf4j.MDC.get("correlationId"))
            .errorCode(ErrorCode.RESOURCE_NOT_FOUND.getCode())
            .build();

        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(problemDetail);
    }

    // =========================================================================
    // GENERIC FALLBACK
    // =========================================================================

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleGenericException(Exception ex, HttpServletRequest request) {
        log.error("Unexpected error occurred: {}", ex.getMessage(), ex);
        
        ProblemDetail problemDetail = ProblemDetail.builder()
            .type(PROBLEM_BASE_URL + "/internal-error")
            .title("Internal server error")
            .status(HttpStatus.INTERNAL_SERVER_ERROR.value())
            .detail("An unexpected error occurred")
            .instance(request.getRequestURI())
            .timestamp(Instant.now())
            .correlationId(org.slf4j.MDC.get("correlationId"))
            .errorCode(ErrorCode.GENERIC_ERROR.getCode())
            .build();
        
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(problemDetail);
    }

    @ExceptionHandler(CallNotPermittedException.class)
    public ResponseEntity<ProblemDetail> handleCircuitBreakerOpen(CallNotPermittedException ex, HttpServletRequest request) {
        log.warn("Circuit breaker is OPEN. Request blocked: {}", ex.getMessage());
        return genericServiceUnavailable(request.getRequestURI());
    }

    @ExceptionHandler(RequestNotPermitted.class)
    public ResponseEntity<ProblemDetail> handleRateLimitExceeded(RequestNotPermitted ex, HttpServletRequest request) {
        log.warn("Rate limit exceeded. Request blocked: {}", ex.getMessage());

        ProblemDetail problemDetail = ProblemDetail.builder()
                .type(PROBLEM_BASE_URL + "/too-many-requests")
                .title("Too Many Requests")
                .status(HttpStatus.TOO_MANY_REQUESTS.value())
                .detail("You have exceeded the allowed number of requests. Please slow down and try again later.")
                .instance(request.getRequestURI())
                .timestamp(Instant.now())
                .correlationId(org.slf4j.MDC.get("correlationId"))
                .errorCode(ErrorCode.RATE_LIMIT_EXCEEDED.getCode())
                .build();

        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(problemDetail);
    }

    @ExceptionHandler(ServiceUnavailableException.class)
    public ResponseEntity<ProblemDetail> handleServiceUnavailable(ServiceUnavailableException ex, HttpServletRequest request) {

        List<ServiceUnavailableException.ProviderError> providerErrors = ex.getProviderErrors();
        if (!providerErrors.isEmpty()) {
            providerErrors.forEach(error -> log.warn(
                    "[GlobalExceptionHandler] Provider {} failed [status={}, code={}]: {}",
                    error.provider(),
                    error.status(),
                    error.code(),
                    error.message()));
        } else {
            log.error("[GlobalExceptionHandler] All providers failed: {}", ex.getMessage());
        }

        boolean allClientErrors = !providerErrors.isEmpty()
                && providerErrors.stream()
                        .allMatch(error -> error.status() != null && error.status() >= 400 && error.status() < 500);

        if (!allClientErrors) {
            return genericServiceUnavailable(request.getRequestURI());
        }

        String systemicErrorCode = resolveProviderErrorCode(providerErrors, ErrorCode.VALIDATION_ERROR.getCode());
        String detail = resolveProviderDetail(providerErrors, ex.getMessage());

        ProblemDetail.ProblemDetailBuilder builder = ProblemDetail.builder()
                .type(PROBLEM_BASE_URL + "/validation-error")
                .title("Validation failed")
                .status(HttpStatus.BAD_REQUEST.value())
                .detail(detail)
                .instance(request.getRequestURI())
                .timestamp(Instant.now())
                .correlationId(org.slf4j.MDC.get(CORRELATION_ID_KEY))
                .errorCode(systemicErrorCode)
                .errors(null);

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(builder.build());
    }

    private static ResponseEntity<ProblemDetail> genericServiceUnavailable(String instance) {
        ProblemDetail problemDetail = ProblemDetail.builder()
                .type(PROBLEM_BASE_URL + "/service-unavailable")
                .title("Service Unavailable")
                .status(HttpStatus.SERVICE_UNAVAILABLE.value())
                .detail(GENERIC_SERVICE_UNAVAILABLE_DETAIL)
                .instance(instance)
                .timestamp(Instant.now())
                .correlationId(org.slf4j.MDC.get(CORRELATION_ID_KEY))
                .errorCode(ErrorCode.SERVICE_UNAVAILABLE.getCode())
                .errors(null)
                .build();
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(problemDetail);
    }

    private static List<ProblemDetail.FieldError> errorsOrNull(List<ProblemDetail.FieldError> fieldErrors) {
        return fieldErrors == null || fieldErrors.isEmpty() ? null : fieldErrors;
    }

    private static boolean isProviderScopedError(Exception exception) {
        return exception instanceof BaseException baseEx && baseEx.getDetails().containsKey("provider");
    }

    private static boolean isCircuitBreakerBlocked(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof CallNotPermittedException) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private static void logProviderBusinessError(Exception exception) {
        if (exception instanceof BaseException baseEx) {
            log.warn(
                    "[GlobalExceptionHandler] Provider {} business error [{}]: {}",
                    baseEx.getDetails().get("provider"),
                    baseEx.getErrorCode().getCode(),
                    exception.getMessage());
        }
    }

    private static String resolveProviderDetail(
            List<ServiceUnavailableException.ProviderError> providerErrors,
            String fallback) {
        if (providerErrors.isEmpty()) {
            return fallback;
        }
        if (providerErrors.size() == 1) {
            return providerErrors.get(0).message();
        }
        List<String> uniqueMessages = providerErrors.stream()
                .map(ServiceUnavailableException.ProviderError::message)
                .distinct()
                .toList();
        if (uniqueMessages.size() == 1) {
            return uniqueMessages.get(0);
        }
        return String.join("; ", uniqueMessages);
    }

    private static String resolveProviderErrorCode(
            List<ServiceUnavailableException.ProviderError> providerErrors,
            String fallback) {
        if (providerErrors.isEmpty()) {
            return fallback;
        }
        List<String> uniqueCodes = providerErrors.stream()
                .map(ServiceUnavailableException.ProviderError::code)
                .filter(code -> code != null && !code.isBlank())
                .distinct()
                .toList();
        return uniqueCodes.size() == 1 ? uniqueCodes.get(0) : fallback;
    }
    
    private ProblemDetail.FieldError createFieldError(FieldError fieldError) {
        return ProblemDetail.FieldError.builder()
            .field(fieldError.getField())
            .rejectedValue(scalarOrNull(fieldError.getRejectedValue()))
            .message(fieldError.getDefaultMessage())
            .code(fieldError.getCode())
            .build();
    }

    private static Object scalarOrNull(Object value) {
        if (value instanceof String || value instanceof Number || value instanceof Boolean) {
            return value;
        }
        return null;
    }


    //TODO: Needs to be in GlobalException Handler - Generic EH are discouraged

    /**
     * Extracts clean message payloads from external provider error JSON strings.
     */
    public static Object extractCleanMessage(String rawJson) {
        if (rawJson == null || rawJson.isBlank()) {
            return "Validation failed at external provider";
        }
        return rawJson.length() > 250 ? rawJson.substring(0, 250) + "..." : rawJson;
    }


    /**
     * Maps manual try-catch exceptions within controllers directly into the uniform ProblemDetail response architecture.
     * Extracts system error codes dynamically based on the exception properties.
     */
    public static ResponseEntity<ProblemDetail> handleException(String operationScope, Exception exception) {
        if (isCircuitBreakerBlocked(exception)) {
            log.warn("Circuit breaker blocked operation [{}]: {}", operationScope, exception.getMessage(), exception);
            return genericServiceUnavailable(operationScope);
        }

        log.error("Manual fallback handler intercepted exception during operation [{}]: {}",
                operationScope, exception.getMessage(), exception);

        HttpStatus status;
        if (exception instanceof BaseException baseEx) {
            status = baseEx.getErrorCode().getHttpStatus();
        } else if (exception instanceof HttpStatusCodeException httpEx) {
            status = HttpStatus.valueOf(httpEx.getStatusCode().value());
        } else {
            status = HttpStatus.INTERNAL_SERVER_ERROR;
        }

        String detailMessage;
        if (exception instanceof BaseException baseEx) {
            detailMessage = baseEx.getMessage();
        } else if (exception instanceof HttpClientErrorException ex) {
            Object allDescriptions = extractCleanMessage(ex.getResponseBodyAsString());
            if (allDescriptions instanceof List<?>) {
                detailMessage = ((List<?>) allDescriptions).stream()
                        .map(Object::toString)
                        .collect(Collectors.joining(", "));
            } else {
                detailMessage = String.valueOf(allDescriptions);
            }
        } else {
            detailMessage = exception.getMessage() != null ? exception.getMessage() : "Execution pipeline process error";
        }

        String title = "Application Execution Error";
        String systemicErrorCode = ErrorCode.GENERIC_ERROR.getCode();

        try {
            ErrorCode mappedCode = ErrorCode.fromHttpStatus(status);
            if (mappedCode != null) {
                title = mappedCode.getMessage();
                systemicErrorCode = mappedCode.getCode();
            }
        } catch (Exception ignored) {
            // Default safe tracking strings remain active
        }

        if (exception instanceof BaseException baseEx) {
            systemicErrorCode = baseEx.getErrorCode().getCode();
        }

        List<ProblemDetail.FieldError> fieldErrors = null;
        if (isProviderScopedError(exception)) {
            logProviderBusinessError(exception);
        } else {
            fieldErrors = toExecutionFieldErrors(exception, status.value(), detailMessage, systemicErrorCode);
        }

        ProblemDetail.ProblemDetailBuilder builder = ProblemDetail.builder()
                .type(PROBLEM_BASE_URL + "/controller-execution-error")
                .title(title)
                .status(status.value())
                .detail(detailMessage)
                .instance(operationScope)
                .timestamp(Instant.now())
                .correlationId(org.slf4j.MDC.get("correlationId"))
                .errorCode(systemicErrorCode)
                .errors(errorsOrNull(fieldErrors));

        return ResponseEntity.status(status).body(builder.build());
    }

    /**
     * Logs the real exception server-side and returns a generic 500 body with no
     * {@code errors} field and no exception message in {@code detail}.
     */
    public static ResponseEntity<ProblemDetail> handleExceptionAsGeneric(String operationScope, Exception exception) {
        if (isCircuitBreakerBlocked(exception)) {
            log.warn("Circuit breaker blocked operation [{}]: {}", operationScope, exception.getMessage(), exception);
            return genericServiceUnavailable(operationScope);
        }

        log.error("Manual fallback handler intercepted exception during operation [{}]: {}",
                operationScope, exception.getMessage(), exception);

        ProblemDetail problemDetail = ProblemDetail.builder()
                .type(PROBLEM_BASE_URL + "/internal-error")
                .title(ErrorCode.GENERIC_ERROR.getMessage())
                .status(HttpStatus.INTERNAL_SERVER_ERROR.value())
                .detail(ErrorCode.GENERIC_ERROR.getMessage())
                .instance(operationScope)
                .timestamp(Instant.now())
                .correlationId(org.slf4j.MDC.get(CORRELATION_ID_KEY))
                .errorCode(ErrorCode.GENERIC_ERROR.getCode())
                .errors(null)
                .build();

        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(problemDetail);
    }

    private static List<ProblemDetail.FieldError> toExecutionFieldErrors(
            Exception exception,
            int statusCode,
            String message,
            String code) {
        if (exception instanceof HttpClientErrorException ex) {
            Object allDescriptions = extractCleanMessage(ex.getResponseBodyAsString());
            if (allDescriptions instanceof List<?> list && !list.isEmpty()) {
                return list.stream()
                        .map(item -> ProblemDetail.FieldError.builder()
                                .field("request")
                                .rejectedValue(statusCode)
                                .message(String.valueOf(item))
                                .code(code)
                                .build())
                        .toList();
            }
        }

        return List.of(ProblemDetail.FieldError.builder()
                .field("request")
                .rejectedValue(statusCode)
                .message(message)
                .code(code)
                .build());
    }

}