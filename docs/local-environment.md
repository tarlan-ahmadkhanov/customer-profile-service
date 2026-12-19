# Local environment notes

Quick guide to running customer-profile-service locally and looking around. Local development only: the credentials below are not meant for any shared or production environment.

## Credentials and URLs

| What | URL / address | Login | Password |
|---|---|---|---|
| Application API | http://localhost:8080 | – | – |
| Swagger UI | http://localhost:8080/swagger-ui.html | – | – |
| Grafana | http://localhost:3000 | `admin` | `Ab123456` |
| PostgreSQL | `localhost:5432`, database `customer_profile` | `customer_profile` | `customer_profile` |
| Kafka UI | http://localhost:8090 | – | – |
| Kafka broker | `localhost:9092` | – | – |
| OTLP (traces) | `localhost:4318` (HTTP), `localhost:4317` (gRPC) | – | – |

Where the passwords come from:
- Grafana: `GRAFANA_ADMIN_PASSWORD` in `docker-compose.yaml` (default `Ab123456`). Override it with an environment variable before `docker compose up`.
- PostgreSQL: `CUSTOMER_PROFILE_DB_PASSWORD` (default `customer_profile`), used by both the container and the application.

Notes:
- The Grafana image (`grafana/otel-lgtm`) also allows anonymous access with the Admin role, so the login form can usually be skipped.
- Grafana keeps its data in the `otel-lgtm-data` volume. If you change the password after the volume was created and it does not take effect, run `docker compose down -v` (this wipes all local data).

## Start

```
docker compose up -d postgres otel-lgtm fluent-bit
SPRING_PROFILES_ACTIVE=observability ./mvnw spring-boot:run
```

- Requires Docker and JDK 21.
- The application does not need Kafka yet. `docker compose up -d` starts everything, but the full stack needs plenty of Docker memory (containers killed with exit code 137 mean it ran out).
- Flyway applies the migrations on startup.
- Ready when `http://localhost:8080/actuator/health/readiness` returns `UP`.
- The `observability` profile turns on trace export and writes JSON logs to `./logs`, which Fluent Bit ships to Loki.

## Try the API

1. Open http://localhost:8080/swagger-ui.html.
2. `POST /api/v1/customers` → **Try it out** → pick an example → **Execute**.
3. Things to try:
   - send the same request again → `409` (duplicate email);
   - the same email in a different letter case → `409`;
   - a different email with the same `pin` → `409`;
   - `"email": "abc"` or `"pin": "abc"` → `400` with a list of invalid fields;
   - several customers without a `pin` → all `201`.

The contract lives in `src/main/resources/static/openapi/customer-profile-api.yaml` and is also served at http://localhost:8080/openapi/customer-profile-api.yaml.

## Look at the database

```
docker exec -it customer-profile-postgres psql -U customer_profile -d customer_profile \
  -c "select customer_id, email, pin, status, created_at from customers;"
```

Tables: `customers`, `flyway_schema_history` (applied migrations). Any GUI client works with the address and credentials above.

## Look at observability

Open Grafana → **Explore** and pick a data source:

| Data source | Query | Shows |
|---|---|---|
| Loki | `{job="customer-profile-service"}` | JSON logs; narrow down with e.g. `{job="customer-profile-service", level="WARN"}` |
| Tempo | Search → `service.name = customer-profile-service` | traces of HTTP requests |
| Prometheus | `customer_created_total`, `customer_create_rejected_total`, `http_server_requests_seconds_count` | metrics |

Data shows up 5–15 seconds after a request.

Without Grafana:
- raw metrics: http://localhost:8080/actuator/prometheus;
- health: http://localhost:8080/actuator/health;
- logs: `logs/customer-profile-service.log`.

## Stop

- Stop the application with `Ctrl+C`.
- `docker compose down` stops the containers and keeps the data; `docker compose down -v` also wipes the volumes.

## Run the tests

```
./mvnw test
```

Integration tests start PostgreSQL and Kafka with Testcontainers, so Docker must be running.
