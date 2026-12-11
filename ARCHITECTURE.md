# Java + Spring Boot Microservice Framework Architecture Blueprint

## 1. Design Philosophy & Module Split

The framework separates **platform cross-cutting concerns** from **business domain services** via a multi-module Maven layout:

- **`framework-core`** (Platform Auto-Configuration Library):
  - Zero business logic; imported as a single Maven dependency (`com.platform.microservice:framework-core`).
  - Auto-configures via `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` using conditional guards so test slices (`@WebMvcTest`, `@DataJpaTest`) stay fast and isolated.
- **`service-template`** (Reference Microservice — `order-service`):
  - Demonstrates the standardized package structure, persistence, resilience, messaging, security, observability, and testing pyramid.

---

## 2. Clean Layered Package Structure (Inside Each Service)

```text
com.platform.<service>/
├── api/             # REST Controllers, Request/Response DTOs, Bean Validation, OpenAPI tags
├── application/     # Use-case orchestration, TransactionTemplate boundaries, domain events, outbound ports
├── domain/          # JPA Entities (extending BaseAuditableEntity), Domain Exceptions, Repository interfaces
└── infrastructure/  # Outbound HTTP RestClient + Resilience4j, Kafka Consumers, Outbox Relay, Config
```

### Dependency Rules
1. `api` calls `application` and maps domain models to immutable response records (`OrderResponse`). Entities are **never** serialized directly from controllers.
2. `application` orchestrates business rules and owns transaction boundaries (`TransactionTemplate` / `@Transactional`). External HTTP I/O runs **outside** database transactions so HikariCP connections are never held during remote calls.
3. `domain` encapsulates invariants (e.g., `Order.cancel()` throws `ConflictException` if already cancelled) and inherits UTC auditing + optimistic locking (`@Version`) from `BaseAuditableEntity`.
4. `infrastructure` implements outbound ports (`InventoryGateway`) and handles asynchronous Kafka relaying/consumption.

---

## 3. Standardized API & Error Contract (RFC 9457)

All services inherit `GlobalExceptionHandler` and `CorrelationIdFilter` from `framework-core`:

- **Correlation Propagation**: `CorrelationIdFilter` extracts or generates `X-Correlation-Id`, binds it to SLF4J `MDC` (`correlationId`), and echoes it on the HTTP response and outbound `RestClient` / Kafka headers.
- **Problem Details (`application/problem+json`)**:
  - `DomainException` subclasses (`ResourceNotFoundException`, `ConflictException`) map cleanly to HTTP status codes with `errorCode`, `timestamp`, `instance`, and `correlationId`.
  - Bean Validation (`@Valid`) and constraint violations emit structured field-level `errors[]` (`ValidationErrorDetail`).
  - `JwtSecurityAutoConfiguration` registers `SecurityExceptionHandler` for `AccessDeniedException` (403) only when Spring Security is on the classpath.

---

## 4. Persistence, Migrations & Transactional Outbox

- **Schema Management**: `spring.jpa.hibernate.ddl-auto: validate` + **Flyway** SQL migrations (`db/migration/V1__*.sql`). Hibernate never mutates production schemas.
- **Open-Session-In-View Disabled**: `spring.jpa.open-in-view: false` prevents lazy-loading N+1 queries during HTTP serialization.
- **Transactional Outbox Pattern**:
  - `OrderService` persists the `Order` and an `OutboxEvent` (`PENDING`) inside the **same ACID database transaction**.
  - `OutboxRelayScheduler` polls `PENDING` events in batches, publishes to Kafka with `eventType`, `eventId`, and `X-Correlation-Id` headers, and marks them `PUBLISHED` (or `FAILED` after `max-retries`).
  - `OrderEventConsumer` demonstrates non-blocking Kafka retries (`@RetryableTopic`) and Dead-Letter Topic (`@DltHandler`) routing.

---

## 5. Resilience & Fault Tolerance

Outbound synchronous calls (`HttpInventoryGateway`) use Spring `RestClient` configured with explicit connect/read timeouts (`RestClientConfig`) and Resilience4j decorators:

- `@Retry(name = "inventoryService")`: Retries transient network/5xx errors with configured backoff.
- `@CircuitBreaker(name = "inventoryService", fallbackMethod = "fallbackStockCheck")`: Opens the circuit when failure rate crosses `50%` over the sliding window and fails fast via fallback.

---

## 6. Security Model (Stateless OAuth2 Resource Server)

- `JwtSecurityAutoConfiguration` configures stateless sessions (`SessionCreationPolicy.STATELESS`), disables CSRF for token-based APIs, and validates JWTs via `spring.security.oauth2.resourceserver.jwt.jwk-set-uri`.
- Health probes (`/actuator/health/**`), `/actuator/info`, `/actuator/prometheus`, and OpenAPI docs (`/v3/api-docs/**`, `/swagger-ui/**`) are permitted by default; additional public routes can be added via `framework.security.public-paths`.
- Local development without an Identity Provider can toggle `framework.security.enabled: false` (configured in `application-local.yml`).

---

## 7. Observability (Logs, Metrics, Traces)

1. **Structured Logging**: `logback-spring.xml` renders readable console logs under `local`/`default` profiles and JSON logs (`LogstashEncoder`) in deployed environments, automatically including `service`, `correlationId`, `traceId`, and `spanId`.
2. **Metrics**: Spring Boot Actuator + Micrometer Prometheus registry (`/actuator/prometheus`) plus custom domain counters (`orders.created.total`).
3. **Distributed Tracing**: `micrometer-tracing-bridge-otel` + `opentelemetry-exporter-otlp` export spans over OTLP HTTP to Jaeger (`http://localhost:4318/v1/traces`).
4. **Probes & Graceful Shutdown**: Kubernetes liveness/readiness probes (`/actuator/health/liveness`, `/actuator/health/readiness`) and `server.shutdown: graceful`.

---

## 8. Testing Pyramid

| Layer | Annotation | Scope | Execution Plugin |
| :--- | :--- | :--- | :--- |
| **Unit** | `@ExtendWith(MockitoExtension.class)` | Domain invariants & `OrderService` orchestration | `maven-surefire-plugin` |
| **Web Slice** | `@WebMvcTest` | Serialization, validation, RFC 9457 errors, JWT 401/200 | `maven-surefire-plugin` |
| **Integration** | `@SpringBootTest` + `@Testcontainers` | Real PostgreSQL + Flyway + Kafka + Outbox (`*IntegrationTest.java`) | `maven-failsafe-plugin` |

---

## 9. Checklist to Bootstrap a New Microservice

1. Copy `service-template/` to `<new-service>/` and add `<module><new-service></module>` to root `pom.xml` (or depend on published `framework-core` coordinates).
2. Update `<artifactId>`, `spring.application.name`, and `framework.openapi.*` metadata.
3. Replace `Order` domain/API/Flyway migration `V1__*.sql` with your service's aggregate and tables (keep `outbox_events` if publishing domain events).
4. Configure `JWT_JWK_SET_URI`, `DB_URL`, `KAFKA_BOOTSTRAP_SERVERS`, and `OTEL_EXPORTER_OTLP_ENDPOINT` per environment.
5. Add unit, `@WebMvcTest`, and `@Testcontainers` integration tests before merging.
