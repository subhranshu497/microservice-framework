# Java 17 + Spring Boot 3.x Microservice Framework

A production-ready multi-module framework and runnable starter template for building Java 17 + Spring Boot 3.4 microservices.

## Repository Structure

```text
microservice-framework/
├── pom.xml                        # Parent POM (Java 17, Spring Boot 3.4.1, BOM & Surefire/Failsafe)
├── framework-core/                # Reusable auto-configured platform starter library
├── service-template/              # Runnable reference microservice (order-service)
├── Dockerfile                     # Multi-stage non-root container build
├── docker-compose.yml             # Local Postgres, Kafka (KRaft), Jaeger (OTLP), Prometheus
├── infra/prometheus.yml           # Prometheus scrape config
├── .github/workflows/ci.yml       # GitHub Actions build, test, and Docker workflow
└── ARCHITECTURE.md                # Full architecture blueprint & new-service checklist
```

## Included Capabilities

- **REST API & Validation**: Jakarta Bean Validation, Swagger UI (`/swagger-ui.html`), OpenAPI 3 (`/v3/api-docs`), and centralized **RFC 9457 `ProblemDetail`** error responses.
- **Observability**: Spring Boot Actuator (`/actuator/health/liveness`, `/actuator/health/readiness`), Prometheus metrics (`/actuator/prometheus`), OpenTelemetry OTLP tracing, `X-Correlation-Id` MDC propagation, and profile-aware Logback (console locally, JSON in production).
- **Persistence & Migrations**: Spring Data JPA (`open-in-view: false`), `BaseAuditableEntity` (UTC timestamps + `@Version` optimistic locking), PostgreSQL, and Flyway migrations (`V1__init_orders_and_outbox.sql`).
- **Messaging & Resilience**: Transactional Outbox (`OutboxEvent` + `OutboxRelayScheduler`), Kafka consumer with `@RetryableTopic` + `@DltHandler`, and `RestClient` protected by Resilience4j `@CircuitBreaker` + `@Retry`.
- **Security**: Stateless OAuth2 Resource Server (JWT) via `framework-core`, toggleable for local development via `framework.security.enabled: false`.
- **Testing**: JUnit 5 + Mockito unit tests, `@WebMvcTest` slice tests, and `@SpringBootTest` + Testcontainers (`PostgreSQLContainer` & `KafkaContainer`) integration tests.

## Quickstart (Local Development)

### 1. Start Local Infrastructure
```bash
docker compose up -d
```

Services exposed locally:
- PostgreSQL: `localhost:5432` (`orders_db` / `postgres` / `postgres`)
- Kafka: `localhost:9092`
- Jaeger UI: `http://localhost:16686`
- Prometheus: `http://localhost:9090`

### 2. Run the Reference Service (`local` profile)
The `local` profile disables JWT enforcement and enables the inventory stub so you can test endpoints immediately:

```bash
mvn -pl service-template spring-boot:run -Dspring-boot.run.profiles=local
```

### 3. Try the API
Create an order:
```bash
curl -i -X POST http://localhost:8080/api/v1/orders \
  -H "Content-Type: application/json" \
  -H "X-Correlation-Id: demo-corr-001" \
  -d '{"customerId":"cust-100","sku":"WIDGET-1","quantity":2,"unitPrice":24.50}'
```

Inspect Swagger UI & Observability endpoints:
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- Health (Readiness): `http://localhost:8080/actuator/health/readiness`
- Prometheus Metrics: `http://localhost:8080/actuator/prometheus`

## Running Tests

Run unit & `@WebMvcTest` slice tests:
```bash
mvn test
```

Run full verification including Testcontainers `*IntegrationTest` (requires Docker running):
```bash
mvn verify
```
