# Engineering Decisions

A short record of the main technical choices in Rent & Build: what was chosen, why, and which alternative was rejected.

## M0: Project foundation

### Spring Boot 4.1 on Java 21
- **Chosen:** Spring Boot 4.1.1 (Spring Framework 7, Spring Security 7, Hibernate 7, Jackson 3) on Java 21 LTS.
- **Why:** The Phase 3 design fixes the stack as Spring Boot and MySQL. Using the current major version shows that the project is current, and Java 21 records keep DTOs short.
- **Rejected:** Spring Boot 3.5. It is stable, but it is the previous generation, and new projects should start on the current one.

### Flyway migrations with `ddl-auto=validate`
- **Chosen:** Every schema change is a versioned SQL file in `db/migration`. Hibernate only checks that the entities match the schema.
- **Why:** Reviewers can read the exact DDL, including CHECK constraints and indexes. The same scripts run in tests, CI and production, and Hibernate cannot silently change a production table.
- **Rejected:** `ddl-auto=update`. It is convenient, but it cannot express CHECK constraints or generated columns, and it never removes or renames anything safely.

### Everything under `/api`
- **Chosen:** Business endpoints, Actuator (`/api/actuator/health`) and OpenAPI (`/api/docs`, `/api/swagger-ui.html`) all live under one `/api` prefix.
- **Why:** The nginx container, the Vite dev server and Vercel each need a single proxy rule. Health checks and Swagger then work the same way locally and in production.
- **Rejected:** The default `/actuator` and `/swagger-ui` paths, which need extra proxy rules and CORS entries.

### One error format
- **Chosen:** `GlobalExceptionHandler` turns every error into `{status, error, message, fieldErrors}`. Unexpected exceptions are logged and return a generic message.
- **Why:** The UI can show `message` in an alert and `fieldErrors` under each input without special cases, which covers the "clear error messages" NFR. Stack traces never reach the client.
- **Rejected:** Spring's default `ProblemDetail` responses. They have a different shape for each kind of error and no per-field map.

### Injected `Clock` in the Asia/Riyadh time zone
- **Chosen:** A `Clock` bean set to Asia/Riyadh. Services ask the clock for "today" instead of calling `LocalDate.now()`.
- **Why:** Booking rules depend on dates (a booking cannot start in the past, payment windows expire). Tests pass a fixed clock and never depend on the real date. Riyadh time keeps "today" correct for Saudi users, whatever time zone the server uses.
- **Rejected:** Calling `LocalDate.now()` directly, which makes date tests flaky and ties correctness to the server's time zone.

### Tests on real MySQL through Testcontainers
- **Chosen:** Integration tests (`*IT`) share one MySQL 8.4 container. Unit tests run without a database.
- **Why:** The double-booking guarantee depends on InnoDB row locks, and the schema uses MySQL-specific features. H2 behaves differently in both areas.
- **Rejected:** H2 in MySQL compatibility mode. It is faster to start, but it can pass tests that would fail in production.
