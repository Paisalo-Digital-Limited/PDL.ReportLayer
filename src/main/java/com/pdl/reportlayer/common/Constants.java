package com.pdl.reportlayer.common;

/**
 * Central constants repository for the enterprise Spring Boot template.
 * All string literals, configuration keys, and magic values should be defined here.
 */
public final class Constants {

    private Constants() {
        throw new IllegalStateException("Constants class - do not instantiate");
    }

    // ======================== Security & JWT ========================
    public static final class Security {
        public static final String AUTHORIZATION_HEADER = "Authorization";
        public static final String BEARER_PREFIX = "Bearer ";
        public static final String TOKEN_TYPE = "Bearer";

        public static final String CLAIM_TYPE = "type";
        public static final String CLAIM_ROLES = "roles";
        public static final String CLAIM_PERMISSIONS = "permissions";
        public static final String CLAIM_IAT = "iat";
        public static final String CLAIM_REFRESH_TOKEN_ID = "refreshTokenId";
        public static final String CLAIM_KONG_CONSUMER_ID = "kongConsumerId";
        public static final String CLAIM_EMAIL = "email";
        public static final String CLAIM_SCOPE = "scope";

        public static final String TOKEN_TYPE_ACCESS = "access";
        public static final String TOKEN_TYPE_REFRESH = "refresh";

        public static final String ROLE_PREFIX = "ROLE_";
        public static final String ROLE_USER = "ROLE_USER";
        public static final String ROLE_ADMIN = "ROLE_ADMIN";
        public static final String ROLE_MANAGER = "ROLE_MANAGER";

        private Security() {
        }
    }

    // ======================== Kong Gateway ========================
    public static final class Kong {
        public static final String KONG_JWT_HEADER = "X-Kong-JWT";
        public static final String KONG_CONSUMER_ID = "X-Consumer-ID";
        public static final String KONG_CONSUMER_USERNAME = "X-Consumer-Username";
        public static final String KONG_CONSUMER_CUSTOM_ID = "X-Consumer-Custom-ID";
        public static final String KONG_ANONYMOUS_CONSUMER = "X-Anonymous-Consumer";

        private Kong() {
        }
    }

    // ======================== MDC & Logging ========================
    public static final class Logging {
        public static final String MDC_CORRELATION_ID = "correlationId";
        public static final String MDC_USER_ID = "userId";
        public static final String MDC_REQUEST_ID = "requestId";
        public static final String MDC_TRACE_ID = "traceId";
        public static final String MDC_SPAN_ID = "spanId";
        public static final String MDC_KONG_CONSUMER_ID = "kongConsumerId";
        public static final String MDC_KONG_USERNAME = "kongUsername";

        public static final String EVENT_LOGIN_ATTEMPT = "login_attempt";
        public static final String EVENT_LOGIN_SUCCESS = "login_success";
        public static final String EVENT_LOGIN_FAILED = "login_failed";
        public static final String EVENT_JWT_GENERATED = "jwt_generated";
        public static final String EVENT_JWT_VALIDATED = "jwt_validated";
        public static final String EVENT_JWT_INVALID = "jwt_invalid";
        public static final String EVENT_JWT_EXPIRED = "jwt_expired";
        public static final String EVENT_AUTHENTICATION_SUCCESS = "authentication_success";
        public static final String EVENT_AUTHENTICATION_ERROR = "authentication_error";
        public static final String EVENT_DOUBLE_VERIFICATION_START = "double_verification_start";
        public static final String EVENT_KONG_VALIDATION_FAILED = "kong_validation_failed";
        public static final String EVENT_RATE_LIMIT_EXCEEDED = "rate_limit_exceeded";
        public static final String EVENT_CIRCUIT_BREAKER_OPEN = "circuit_breaker_open";

        private Logging() {
        }
    }

    // ======================== HTTP Headers ========================
    public static final class Headers {
        public static final String CORRELATION_ID = "X-Correlation-Id";
        public static final String REQUEST_ID = "X-Request-Id";
        public static final String TOTAL_COUNT = "X-Total-Count";
        public static final String API_VERSION = "X-API-Version";
        public static final String RATE_LIMIT_REMAINING = "X-RateLimit-Remaining";
        public static final String RATE_LIMIT_RESET = "X-RateLimit-Reset";
        public static final String CONTENT_TYPE_JSON = "application/json";

        private Headers() {
        }
    }

    // ======================== API Paths ========================
    public static final class ApiPaths {
        public static final String API_PREFIX = "/api";
        public static final String API_V1_PREFIX = "/api/v1";

        public static final String AUTH_BASE = "/api/auth";
        public static final String AUTH_LOGIN = "/api/auth/login";
        public static final String AUTH_LOGOUT = "/api/auth/logout";
        public static final String AUTH_REFRESH = "/api/auth/refresh";
        public static final String AUTH_VALIDATE = "/api/auth/validate";

        public static final String ADMIN_BASE = "/api/admin";
        public static final String MANAGEMENT_BASE = "/api/management";

        public static final String ACTUATOR_BASE = "/actuator";
        public static final String ACTUATOR_HEALTH = "/actuator/health";
        public static final String ACTUATOR_METRICS = "/actuator/metrics";
        public static final String ACTUATOR_PROMETHEUS = "/actuator/prometheus";

        public static final String SWAGGER_UI = "/swagger-ui";
        public static final String API_DOCS = "/api-docs";

        private ApiPaths() {
        }
    }

    // ======================== Cache Names ========================
    public static final class Cache {
        public static final String USERS = "users";
        public static final String PERMISSIONS = "permissions";
        public static final String TOKENS = "tokens";
        public static final String RATE_LIMITS = "rate_limits";
        public static final String KONG_VALIDATION = "kong_validation";

        private Cache() {
        }
    }

    // ======================== Error Messages ========================
    public static final class ErrorMessages {
        public static final String INVALID_CREDENTIALS = "Invalid username or password";
        public static final String USER_NOT_FOUND = "User not found";
        public static final String USER_ALREADY_EXISTS = "User already exists";
        public static final String INVALID_TOKEN = "Invalid or expired token";
        public static final String ACCESS_DENIED = "Access denied";
        public static final String INSUFFICIENT_PERMISSIONS = "Insufficient permissions";
        public static final String RATE_LIMIT_EXCEEDED = "Rate limit exceeded";
        public static final String SERVICE_UNAVAILABLE = "Service temporarily unavailable";
        public static final String VALIDATION_FAILED = "Validation failed";
        public static final String KONG_VALIDATION_FAILED = "Kong Gateway validation failed";

        private ErrorMessages() {
        }
    }

    // ======================== Configuration Keys ========================
    public static final class ConfigKeys {
        public static final String JWT_SECRET = "application.security.jwt.secret";
        public static final String JWT_EXPIRATION = "application.security.jwt.expiration";
        public static final String JWT_REFRESH_EXPIRATION = "application.security.jwt.refresh-expiration";
        public static final String JWT_ISSUER = "application.security.jwt.issuer";
        public static final String JWT_AUDIENCE = "application.security.jwt.audience";

        public static final String KONG_ENABLED = "application.security.kong.enabled";
        public static final String KONG_GATEWAY_URL = "application.security.kong.gateway-url";
        public static final String KONG_ADMIN_URL = "application.security.kong.admin-url";
        public static final String KONG_HEADER_NAME = "application.security.kong.header-name";
        public static final String KONG_BYPASS_PATHS = "application.security.kong.bypass-paths";

        public static final String AUTH0_DOMAIN = "auth0.domain";
        public static final String AUTH0_AUDIENCE = "auth0.audience";
        public static final String AUTH0_CLIENT_ID = "auth0.client-id";
        public static final String AUTH0_CLIENT_SECRET = "auth0.client-secret";

        public static final String CORS_ALLOWED_ORIGINS = "application.security.cors.allowed-origins";
        public static final String CORS_ALLOWED_METHODS = "application.security.cors.allowed-methods";
        public static final String CORS_ALLOWED_HEADERS = "application.security.cors.allowed-headers";
        public static final String CORS_EXPOSED_HEADERS = "application.security.cors.exposed-headers";
        public static final String CORS_ALLOW_CREDENTIALS = "application.security.cors.allow-credentials";
        public static final String CORS_MAX_AGE = "application.security.cors.max-age";

        private ConfigKeys() {
        }
    }

    // ======================== Metrics ========================
    public static final class Metrics {
        public static final String HTTP_REQUEST_DURATION = "http.request.duration";
        public static final String HTTP_REQUEST_TOTAL = "http.request.total";
        public static final String JWT_VALIDATION_TOTAL = "jwt.validation.total";
        public static final String JWT_VALIDATION_FAILED = "jwt.validation.failed";
        public static final String KONG_VALIDATION_TOTAL = "kong.validation.total";
        public static final String KONG_VALIDATION_FAILED = "kong.validation.failed";
        public static final String RATE_LIMIT_HITS = "rate.limit.hits";
        public static final String CIRCUIT_BREAKER_STATE = "circuit.breaker.state";

        private Metrics() {
        }
    }

    // ======================== Database ========================
    public static final class Database {
        public static final String SCHEMA_VERSION_TABLE = "schema_version";
        public static final String AUDIT_TABLE = "audit_log";
        public static final String RATE_LIMIT_TABLE = "rate_limit_cache";

        private Database() {
        }
    }

    // ======================== Profiles ========================
    public static final class Profiles {
        public static final String LOCAL = "local";
        public static final String DEV = "dev";
        public static final String TEST = "test";
        public static final String PROD = "prod";

        private Profiles() {
        }
    }

    // ======================== Defaults ========================
    public static final class Defaults {
        public static final long JWT_EXPIRATION_MS = 3600000L;
        public static final long JWT_REFRESH_EXPIRATION_MS = 86400000L;
        public static final int RATE_LIMIT_PER_MINUTE = 50000;
        public static final int RATE_LIMIT_PER_HOUR = 500000;
        public static final int CONNECTION_TIMEOUT_MS = 5000;
        public static final int READ_TIMEOUT_MS = 5000;
        public static final int CACHE_TTL_SECONDS = 300;
        public static final int MAX_RETRY_ATTEMPTS = 3;

        private Defaults() {
        }
    }
}
