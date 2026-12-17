# Enterprise Spring Boot Starter Template

Production-ready Spring Boot 3.3.5 starter template with Java 21 and enterprise-grade infrastructure pre-wired. Clone it, rename the package, replace the example Task domain with your business entities, and start building.

## Features

- **Auth0 JWT Authentication** with JWKS caching
- **Kong Gateway Integration** for API gateway security
- **RBAC Authorization** with `@RequiresRole` / `@RequiresPermission`
- **Idempotency Support** via Redis-backed request deduplication
- **Structured Logging** with correlation IDs, MDC, JSON (Logstash encoder)
- **Exception Handling** with RFC 7807 Problem Details
- **Dual-layer Caching** (Redis + Caffeine)
- **Resilience Patterns** via Resilience4j (Circuit Breaker, Retry, Rate Limiter)
- **Observability** via OpenTelemetry (metrics + traces pushed to OTEL Collector)
- **Database** PostgreSQL with HikariCP, Flyway migrations, JSONB support
- **Kubernetes Ready** with liveness/readiness probes, HPA, and OTEL Collector sidecar

---

## Using This Template

### Step 1: Clone the Repository

```bash
git clone <this-repo-url> my-service
cd my-service
rm -rf .git
git init
```

### Step 2: Rename the Package

The template uses `com.enterprise.starter` as the base package. Rename it to match your organization and service (e.g., `com.acme.orderservice`).

#### 2a. Rename the Java source directories

```bash
# Define your new package path
# Example: com.acme.orderservice -> com/acme/orderservice
OLD_PKG_PATH="com/enterprise/starter"
NEW_PKG_PATH="com/acme/orderservice"   # <-- change this

# Move main sources
mkdir -p src/main/java/${NEW_PKG_PATH}
cp -r src/main/java/${OLD_PKG_PATH}/* src/main/java/${NEW_PKG_PATH}/
rm -rf src/main/java/com/enterprise

# Move test sources
mkdir -p src/test/java/${NEW_PKG_PATH}
cp -r src/test/java/${OLD_PKG_PATH}/* src/test/java/${NEW_PKG_PATH}/
rm -rf src/test/java/com/enterprise
```

#### 2b. Find-and-replace the package name in all Java files

```bash
OLD_PKG="com.enterprise.starter"
NEW_PKG="com.acme.orderservice"   # <-- change this

# macOS
find src -name "*.java" -exec sed -i '' "s/${OLD_PKG}/${NEW_PKG}/g" {} +

# Linux
find src -name "*.java" -exec sed -i "s/${OLD_PKG}/${NEW_PKG}/g" {} +
```

#### 2c. Rename the main application class

Rename `StarterApplication.java` to match your service:

```bash
NEW_APP_CLASS="OrderServiceApplication"   # <-- change this

mv src/main/java/${NEW_PKG_PATH}/StarterApplication.java \
   src/main/java/${NEW_PKG_PATH}/${NEW_APP_CLASS}.java

# macOS
sed -i '' "s/StarterApplication/${NEW_APP_CLASS}/g" \
  src/main/java/${NEW_PKG_PATH}/${NEW_APP_CLASS}.java

# Linux
sed -i "s/StarterApplication/${NEW_APP_CLASS}/g" \
  src/main/java/${NEW_PKG_PATH}/${NEW_APP_CLASS}.java
```

#### 2d. Update configuration files

The following files reference the package name or artifact name and must be updated:

| File | What to change |
|------|----------------|
| `pom.xml` | `<groupId>`, `<artifactId>`, `<name>`, `<description>` |
| `src/main/resources/application.yml` | `spring.application.name`, `logging.level.com.enterprise.starter`, `springdoc.packages-to-scan`, `application.security.jwt.issuer` |
| `src/main/resources/application-local.yml` | `logging.level.com.enterprise.starter` |
| `src/main/resources/application-prod.yml` | `logging.level.com.enterprise.starter`, `logging.file.name` path |
| `src/test/resources/application-test.yml` | `logging.level.com.enterprise.starter` |
| `src/main/resources/logback-spring.xml` | `defaultValue` in `springProperty`, all `<logger name="com.enterprise.starter...">` entries (5 occurrences) |
| `docker-compose.yml` | Container names, DB name/user (`starter_db` / `starter_user`), volume names |
| `k8s-deployment.yaml` | Deployment name, labels, image name, service name, HPA name |
| `CLAUDE.md` | Package references in examples and structure docs |

Quick sed for config files:

```bash
OLD_PKG="com.enterprise.starter"
NEW_PKG="com.acme.orderservice"
OLD_NAME="enterprise-starter"
NEW_NAME="order-service"          # <-- change this

# macOS
find . -name "*.yml" -o -name "*.yaml" -o -name "*.xml" | \
  xargs sed -i '' -e "s/${OLD_PKG}/${NEW_PKG}/g" -e "s/${OLD_NAME}/${NEW_NAME}/g"

# Linux
find . -name "*.yml" -o -name "*.yaml" -o -name "*.xml" | \
  xargs sed -i -e "s/${OLD_PKG}/${NEW_PKG}/g" -e "s/${OLD_NAME}/${NEW_NAME}/g"
```

Update `pom.xml` manually:

```xml
<groupId>com.acme.orderservice</groupId>
<artifactId>order-service</artifactId>
<version>1.0.0-SNAPSHOT</version>
<name>Order Service</name>
<description>Order management service</description>
```

#### 2e. Verify the rename

```bash
# Should return no matches
grep -r "com.enterprise.starter" src/ --include="*.java" --include="*.yml" --include="*.xml"
grep -r "enterprise-starter" . --include="*.yml" --include="*.yaml" --include="*.xml"

# Build
mvn clean compile -DskipTests
```

### Step 3: Replace the Example Domain

The template ships with a `Task` entity as an example. Replace it with your business domain:

1. Delete the example files:
   - `model/Task.java`, `model/enums/TaskStatus.java`, `model/enums/TaskPriority.java`
   - `repository/TaskRepository.java`
   - `service/TaskService.java`, `service/TaskServiceImpl.java`
   - `dto/request/CreateTaskRequest.java`, `dto/request/UpdateTaskRequest.java`
   - `dto/response/TaskResponse.java`
   - `mapper/TaskMapper.java`
   - `controller/TaskController.java`
   - `src/test/.../service/TaskServiceTest.java`

2. Replace the Flyway migration `V1__initial_schema.sql` with your own schema (keep the `set_updated_at()` trigger function — it's used by `BaseEntity`).

3. Create your own entities following the same pattern. See `CLAUDE.md` for the full step-by-step guide.

### Step 4: Configure Infrastructure

Update `docker-compose.yml` database credentials and `application-local.yml` to match:

```yaml
# docker-compose.yml
environment:
  POSTGRES_DB: your_db
  POSTGRES_USER: your_user
  POSTGRES_PASSWORD: your_pass

# application-local.yml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/your_db
    username: your_user
    password: your_pass
```

### Step 5: Run

```bash
docker-compose up -d
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

---

## Quick Start (Without Renaming)

If you just want to try the template as-is:

```bash
# Start infrastructure (Postgres, Redis, OTEL Collector, Jaeger, Grafana)
docker-compose up -d

# Run the application
mvn spring-boot:run -Dspring-boot.run.profiles=local

# Build JAR
mvn clean package -DskipTests
java -jar target/enterprise-starter-1.0.0-SNAPSHOT.jar --spring.profiles.active=local
```

### Access Points

| Service | URL |
|---------|-----|
| API | http://localhost:8082/api/v1/tasks |
| Swagger UI | http://localhost:8082/swagger-ui.html |
| Health | http://localhost:8082/actuator/health |
| Jaeger (Traces) | http://localhost:16686 |
| Grafana | http://localhost:3000 (admin/admin) |

---

## Project Structure

```
src/main/java/com/enterprise/starter/
├── controller/        # REST controllers
├── dto/
│   ├── request/       # Request DTOs with Jakarta validation
│   └── response/      # ApiResponse, PagedData, ResponseBuilder
├── mapper/            # MapStruct mappers
├── service/           # Business services (BaseService, BaseServiceImpl)
├── model/             # JPA entities (BaseEntity)
│   └── enums/         # Domain enums
├── repository/        # JPA repositories (BaseRepository)
├── exception/         # Exception hierarchy, GlobalExceptionHandler, ErrorCode
├── config/            # Spring configurations (Redis, Resilience, WebClient, OTEL, etc.)
├── security/          # Auth0, RBAC, Kong
│   ├── auth0/         # JWT validation, JWKS, Auth0Principal
│   ├── rbac/          # @RequiresRole, @RequiresPermission, aspects
│   └── kong/          # Kong Gateway validator
├── logging/           # StructuredLogger, CorrelationIdFilter, @Loggable
├── interceptor/       # Rate limiting, performance monitoring, request logging
├── idempotency/       # @Idempotent annotation, Redis-backed deduplication
├── health/            # Custom health indicators
└── common/            # Constants
```

---

## Observability

All telemetry is pushed to an OpenTelemetry Collector via OTLP. No Prometheus scrape endpoint is exposed.

### Metrics Pipeline

```
App (Micrometer OTLP Registry) --HTTP:4318/v1/metrics--> OTEL Collector
```

Spring Boot auto-instruments the following metrics:
- JVM (memory, GC, threads, classloading)
- HTTP server requests (latency percentile histograms, status codes)
- HikariCP connection pool (active, idle, pending)
- Caffeine/Redis cache (hit rate, evictions)
- Custom counters (JWT validation, Kong validation)

### Traces Pipeline

```
App (OTEL SDK gRPC) --gRPC:4317--> OTEL Collector --OTLP--> Jaeger
```

### Configuration

Defaults in `application.yml` (override via env vars):

```yaml
management:
  otlp:
    metrics:
      export:
        url: ${OTEL_EXPORTER_OTLP_HTTP_ENDPOINT:http://otel-collector:4318}/v1/metrics
        step: 60s                    # Push interval
    tracing:
      endpoint: ${OTEL_EXPORTER_OTLP_HTTP_ENDPOINT:http://otel-collector:4318}/v1/traces
```

For local development, `application-local.yml` overrides to `http://localhost:4318`.

### Adding Custom Metrics

Inject `MeterRegistry` and record counters/timers — they automatically flow to the OTEL Collector:

```java
@Service
@RequiredArgsConstructor
public class OrderServiceImpl {
    private final MeterRegistry meterRegistry;

    public Order placeOrder(OrderRequest request) {
        // ... business logic ...
        meterRegistry.counter("orders.placed", "type", request.getType()).increment();
        return order;
    }
}
```

---

## Security

### Auth0 JWT

```yaml
auth0:
  domain: ${AUTH0_DOMAIN:your-tenant.auth0.com}
  audience: ${AUTH0_AUDIENCE:https://your-api.example.com}
```

Disable for local development via `application.security.auth-enabled: false` (already set in `application-local.yml`).

### RBAC

```java
@RequiresRole(Role.ADMIN)
public void adminOnly() { ... }

@RequiresPermission(Permission.WRITE)
public void writeOp() { ... }
```

---

## Resilience

Configured in `application.yml` under `application.resilience`:

- **Circuit Breaker**: 50% failure threshold, 10s wait in open state
- **Retry**: 3 max attempts for IOException/SocketTimeoutException
- **Rate Limiter**: 100 requests/second (configurable)

---

## Configuration

### Environment Variables

```bash
# Database
DB_URL=jdbc:postgresql://localhost:5432/starter_db
DB_USERNAME=starter_user
DB_PASSWORD=starter_pass

# Auth0
AUTH0_DOMAIN=your-tenant.auth0.com
AUTH0_AUDIENCE=https://your-api.example.com
AUTH0_CLIENT_ID=your-client-id
AUTH0_CLIENT_SECRET=your-client-secret

# OTEL
OTEL_ENABLED=true
OTEL_EXPORTER_OTLP_HTTP_ENDPOINT=http://otel-collector:4318
OTEL_EXPORTER_OTLP_GRPC_ENDPOINT=http://otel-collector:4317

# Kong Gateway
KONG_ENABLED=true
KONG_GATEWAY_URL=http://kong:8000

# Redis
REDIS_HOST=localhost
REDIS_PORT=6379

# PromptService (KYC OCR / document verify / GCS wrappers under /api/v1/*)
PROMPT_BASE_URL=https://api.paisalo.net/prompt
PROMPT_BEARER_TOKEN=

# Idempotency
IDEMPOTENCY_ENABLED=true
IDEMPOTENCY_TTL=86400
```

Add to gitignored `application.yml` / `application-local.yml`:

```yaml
prompt:
  base-url: ${PROMPT_BASE_URL:https://api.paisalo.net/prompt}
  bearer-token: ${PROMPT_BEARER_TOKEN:}   # optional outbound Auth0 JWT to PromptService
```

Integration Layer exposes PromptService (except Sample) at `/api/v1/verify/*`, `/api/v1/kyc/*`, and `/api/v1/audit/*`. Responses are passed through unchanged from PromptService.
### Profiles

| Profile | Description |
|---------|-------------|
| `local` | Local dev, debug logging, auth disabled, OTEL to localhost |
| `dev` | Development environment |
| `test` | Testing with H2 |
| `prod` | JSON logging, Redis cache, Swagger disabled, OTEL to collector service |

---

## Testing

```bash
mvn test                    # Unit tests
mvn verify                  # Integration tests
mvn test jacoco:report      # Coverage report
```

---

## Docker & Kubernetes

### Local Development

```bash
# Start infrastructure
docker-compose up -d

# Services started: Postgres, Redis, OTEL Collector, Jaeger, Grafana
```

### Build & Deploy

```bash
# Build image
docker build -t my-service:latest .

# Kubernetes
kubectl apply -f k8s-deployment.yaml
```

The `k8s-deployment.yaml` includes:
- App Deployment (3 replicas) with liveness/readiness probes
- OTEL Collector Deployment + Service
- HPA (CPU 70%, Memory 80%, scales 2-10)
- ConfigMap with `OTEL_EXPORTER_OTLP_ENDPOINT` pointing to the collector service

---

## License

MIT
