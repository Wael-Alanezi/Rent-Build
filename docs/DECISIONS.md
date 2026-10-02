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

## M1: Authentication and roles

### Stateless JWT (HS256) with a custom filter
- **Chosen:** Login returns a 60-minute HS256 JWT that holds only the user id and role. `JwtAuthFilter` validates it and loads the user from the database on every request.
- **Why:** The server keeps no session, so any number of backend instances can serve any request, which covers the horizontal-scaling NFR. Loading the user on each request means a deactivated account is locked out right away instead of when its token expires.
- **Rejected:** Server-side HTTP sessions, which need sticky sessions or a shared session store to scale. Also rejected: Spring's OAuth2 resource server, which is more configuration than a single-issuer app needs.

### Token stored in localStorage
- **Chosen:** The SPA keeps the token in `localStorage` and sends it as a `Bearer` header.
- **Why:** The frontend (Vercel) and backend (Render) run on different domains. Cross-site httpOnly cookies would need `SameSite=None`, CSRF tokens and stricter CORS. The risk of XSS reading the token is reduced by the short expiry, React's output escaping, and loading no third-party scripts except Moyasar's payment form.
- **Rejected:** httpOnly cookies. They are the better choice when frontend and backend share a domain behind one reverse proxy, and they're the first change to make if that ever happens.

### Roles as three enums, checked in two layers
- **Chosen:** The document's Admin / Operator / Client map to `ADMIN` / `OWNER` / `RENTER` (the class diagram's names). `SecurityConfig` URL rules decide which role reaches each route group (`/api/owner/**`, `/api/admin/**` and so on). Services then check record ownership.
- **Why:** URL rules give a single, readable map of who can reach what, and `SecurityIT` tests it as a table. Ownership ("is this your vehicle?") needs data, so it belongs in the service layer.
- **Rejected:** `@PreAuthorize` annotations on every method. They're flexible, but the rules end up spread across many files.

### In-memory login rate limit
- **Chosen:** `LoginAttemptService` allows 5 failed logins per email and IP within 15 minutes, then returns 429.
- **Why:** It blocks password guessing with no extra infrastructure, and the window is easy to test with an injected clock.
- **Rejected:** Redis or Bucket4j. The trade-off is that the in-memory counter only works on a single instance; running several instances would need a shared store like Redis.

### Same error for an unknown email and a wrong password
- **Chosen:** Both return 401 "Email or password is incorrect". The deactivated-account message is only shown after the password is correct.
- **Why:** The login form can't be used to discover which emails are registered.
