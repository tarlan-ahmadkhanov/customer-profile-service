# customer-profile-service — Project Plan

Customer profile service. Hexagonal architecture (domain / application / adapter). Stack: Spring Boot 4.2, WebFlux, R2DBC, PostgreSQL, Flyway, Kafka, Java 25.

**Key domain rules**
- A customer is identified by **email** (unique, case-insensitive).
- **PIN** is optional but unique. Format: 7 characters `[A-Z0-9]`.
- Email, PIN and names are personal data and must not appear in logs; in logs a customer is referenced by `customerId` only.

Legend: `[x]` — done, `[ ]` — to do.

---

### 1.1 Domain model and business logic
- [x] **`Pin`** — value object, format validation (7 characters `A-Z0-9`).
- [x] **`Email`** — value object, format validation and normalization (trim + lower-case) so that uniqueness does not depend on letter case.
- [x] **`Customer`** — aggregate: `ACTIVE`/`INACTIVE` status, `deactivate()`, `changeEmail()`, `assignPin()`, `restore()` factory for loading from the DB. PIN is optional (`Optional<Pin>`).
- [x] **Domain exceptions** — `DomainException`, `EmailAlreadyExistsException`, `PinAlreadyExistsException`.
- [x] **`CreateCustomer` use case** (`CreateCustomerService`) — duplicate check by email, then by PIN (if provided), then save; an empty PIN is treated as "not provided".
- [x] Ports: `CreateCustomerUseCase`, `CreateCustomerCommand`, `CustomerRepository` (`save`, `findById`, `findByEmail`, `findByPin`).

### 1.2 Persistence
- [x] **Flyway** connected (over JDBC, configured separately from R2DBC).
- [x] **Migrations**
  - `V1` — `customers` table, CHECK constraints on PIN format and status;
  - `V2` — `UNIQUE (pin)`;
  - `V3` — `UNIQUE (email)`, redundant index dropped;
  - `V4` — `pin` made nullable (uniqueness is kept, `NULL` values do not conflict).
- [x] **`CustomerPersistenceAdapter`** built on `DatabaseClient`: lookup by id/email/PIN, upsert, translation of `DuplicateKeyException` into domain exceptions.
- [x] **`CustomerRowMapper`** — maps an R2DBC row to `Customer`.
- [x] `r2dbc-postgresql` driver added to the dependencies.

### 1.3 Environment and infrastructure
- [x] **`docker-compose.yaml`**: PostgreSQL 17, Kafka (KRaft), Kafka UI, `grafana/otel-lgtm`, Fluent Bit.
- [x] **`application.yaml`**: R2DBC, Flyway, Kafka, port, actuator and tracing settings.
- [x] `pom.xml` cleanup: duplicate dependencies and empty tags removed, `name` and `description` filled in.

### 1.4 Observability
- [x] **Metrics**: Actuator + Micrometer Prometheus (`/actuator/prometheus`), `application` tag, liveness/readiness probes.
- [x] **Business metrics**: `customer_created_total{pin}`, `customer_create_rejected_total{reason}`.
- [x] **Logs**: JSON in Logstash format (`prod` profile — stdout), logging in the service and adapter without personal data.
- [x] **Tracing**: Micrometer Tracing + OpenTelemetry, traces exported over OTLP to Tempo, `traceId`/`spanId` in logs, `spring.reactor.context-propagation=auto`.
- [x] **Local stack**: Prometheus scrapes the app, Fluent Bit ships logs to Loki, everything is visible in Grafana (`http://localhost:3000`). The `observability` profile enables traces and writes JSON logs to `./logs`.

### 1.5 Quality and tests
- [x] **Spotless** (Google Java Format) is bound to the `verify` phase, code is formatted.
- [x] Tests moved to the `az.tarlan.customerprofile` package so that `@SpringBootTest` can find the application.
- [x] **Unit tests** (no Spring, no DB): `PinTest`, `EmailTest`, `CustomerTest`, `CreateCustomerServiceTest` (Mockito + StepVerifier, including metric checks).
- [x] **Integration tests** (Testcontainers, real PostgreSQL): `CustomerPersistenceAdapterTests` — lookups, duplicate email and PIN, multiple customers without a PIN, upsert.
- [x] `ObservabilityTests` — `/actuator/prometheus` and probes.
- [x] `contextLoads` passes. 51 tests before the web layer, 76 with it.


### 2.1 Web layer
- [x] REST controller `POST /api/v1/customers` (create customer) with request/response DTOs and input validation. The PIN is never returned, only `hasPin`.
- [x] Unified error handler (`@RestControllerAdvice`) producing RFC 9457 Problem Details: `EmailAlreadyExistsException`/`PinAlreadyExistsException` → 409, validation and malformed input → 400 (field errors, submitted values are not echoed), unexpected errors → 500 without details.
- [x] Controller tests (`WebTestClient`, `@WebFluxTest`) and end-to-end API tests on PostgreSQL; `traceId` is present in access-log lines.
- [x] Request access log (method, path, status, duration; no query string or body) and HTTP metrics (`http_server_requests_seconds`).
- [x] OpenAPI contract written by hand in `src/main/resources/static/openapi/customer-profile-api.yaml` (served at `/openapi/customer-profile-api.yaml`, Swagger UI at `/swagger-ui.html` reads it). `OpenApiContractTest` guards it against drift from the DTOs and domain enums.
- [ ] Optional: Postman collection for the API.

### 2.2 Remaining customer scenarios
- [ ] Get a customer by email and by id (`GET`).
- [ ] Change email (`changeEmail`) with a uniqueness check.
- [ ] Assign a PIN (`assignPin`) with a uniqueness check.
- [ ] Deactivate a customer (`deactivate`) and define behavior for inactive customers.
- [ ] Decide whether deletion/anonymization is needed (personal data).
- [ ] Tests for `CustomerRowMapper` and the new use cases.

### 2.3 Kafka
- [ ] Define the events (e.g. `CustomerCreated`, `CustomerEmailChanged`, `CustomerDeactivated`), the format (JSON/Avro) and topic names.
- [ ] Outbound port and Kafka adapter for publishing events.
- [ ] Consistency between the DB write and event publication (transactional outbox) — decide whether it is needed.
- [ ] Integration tests with a Kafka container.

### 2.4 Data
- [ ] Consider a unique index on `lower(email)` at the DB level — currently letter case is normalized only in the application.
- [ ] Define behavior for concurrent creation of the same customer (race between the check and the write — currently the DB `UNIQUE` constraint covers it).
- [ ] Migration strategy for environments where `V1`–`V3` are already applied (further changes — only as new versions).

### 2.5 Observability (follow-ups)
- [ ] Jump from a log line to a trace in Grafana (derived field on `traceId`).
- [ ] Move actuator to a separate management port once a public API appears.
- [ ] Prometheus alerts and a dashboard (customer creation errors, latency).
- [ ] A test that logs contain no email or PIN.
- [ ] Decide how logs are collected in production (stdout + infrastructure collector vs. file + Fluent Bit).

### 2.6 Security
- [ ] API authentication and authorization (Spring Security / OAuth2).
- [ ] Secrets (DB password etc.) — move out of configuration into a secure store for non-local environments.
- [ ] Consider whether the PIN should be encrypted or masked at rest.

### 2.7 Delivery and operations
- [ ] Dockerfile / image build (e.g. `spring-boot:build-image`).
- [ ] CI pipeline: `./mvnw verify` (tests + Spotless), image build.
- [ ] Per-environment configuration profiles (dev/test/prod), parameters moved to environment variables.
- [ ] Put the project under Git (it is not under version control at the moment).
- [ ] README: how to run, environment variables, architecture overview.

### 2.8 Technical debt
- [ ] Fill in the remaining `pom.xml` metadata (organization, license, scm) or leave it out.
- [ ] Docker: the full stack (Kafka + otel-lgtm + Kafka UI) needs enough memory; when it runs short, containers die with exit code 137.
