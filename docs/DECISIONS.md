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

## M2: Vehicle listings

### Photos stored in MySQL instead of on local disk
- **Chosen:** Each photo is a `MEDIUMBLOB` row in `vehicle_photos`, served by `GET /api/photos/{id}` with a 30-day `immutable` cache header.
- **Why:** The backend keeps nothing on its own disk, so any number of instances can run, and free hosts like Render wipe the disk on every deploy anyway. Photo ids never change, so browsers and CDNs cache them aggressively. Limits (6 photos of 2 MB each) keep the free 1 GB database far from full.
- **Rejected:** Saving files to the server's disk, which breaks with more than one instance and on hosts with temporary disks. S3 or another object store is the better choice at real scale, but it adds an account and credentials to a demo. It's listed as a next step.

### File type checked from the bytes, not the file name
- **Chosen:** `PhotoService.detectContentType` reads the first bytes of the file (JPEG `FF D8 FF`, PNG `89 50 4E 47…`, WEBP `RIFF….WEBP`) and ignores the extension and the browser's `Content-Type`.
- **Why:** Both the name and the declared type are set by the client and are easy to fake. Checking the real file header stops someone from uploading a script renamed to `.png`. The type stored and served comes from the bytes, not from the request.

### Photo bytes never loaded with vehicle data
- **Chosen:** `Vehicle` has no photo collection. A single `select new PhotoRef(vehicleId, photoId)` query fetches only photo ids for a whole page of vehicles. Owners are loaded with `@EntityGraph`.
- **Why:** A search page of 20 vehicles runs 2 queries, not 1 + 20 + 20, and never pulls megabytes of image data into memory.
- **Rejected:** A `@OneToMany List<VehiclePhoto>` on `Vehicle`, which makes it far too easy to load every image by accident.

### Separate flags for "deleted by owner" and "hidden by admin"
- **Chosen:** `deleted_at` (owner soft delete) and `active` (admin moderation) are two different columns.
- **Why:** An owner should still see a listing that an admin hid, with a "Hidden by admin" badge, but not one they deleted themselves. Soft deletes keep past bookings pointing at a real row.
- **Rejected:** One `status` column. It mixes two people's decisions, so an admin re-enabling a listing could bring back one the owner had deleted.

### Fixed lists for city and vehicle type
- **Chosen:** Enums with display labels, enforced again by CHECK constraints in the database and exposed through `GET /api/meta` so the forms and filters build their dropdowns from one source.
- **Why:** The location filter must match exactly ("Riyadh" vs "riyadh " vs "Riyad"). Free text for the district (`area`) keeps listings descriptive.
- **Rejected:** Free-text location, which makes filtering unreliable.

## M3: Search, details and compare

### JPA Specifications for optional filters
- **Chosen:** `VehicleSpecifications` has one small predicate per filter (type, city, min and max price, bookable), combined with `Specification.allOf`. Spring Data handles paging and sorting.
- **Why:** Each filter is optional, and Specifications skip the ones not set without string concatenation. Adding the date filter in M4 is one more predicate.
- **Rejected:** One `@Query` with `(:type IS NULL OR v.type = :type)` clauses for every filter. It's harder to read, and the optimizer often can't use indexes with that pattern.

### A fixed set of sort options and a page-size cap
- **Chosen:** `sort` accepts only `NEWEST`, `PRICE_ASC` or `PRICE_DESC`, each with `id` as a tiebreaker. `size` is capped at 50.
- **Why:** Clients can't sort on unindexed or internal columns, or ask for 10,000 rows in one request. The tiebreaker keeps page order stable, so a vehicle never shows up on two pages.
- **Rejected:** Passing Spring's `Pageable` straight through, which accepts any property name.

### Search only returns bookable vehicles
- **Chosen:** Search only returns vehicles that are active, not deleted and AVAILABLE. The details page still opens for a listing the owner marked unavailable (it shows a badge), but returns 404 for deleted or admin-hidden listings.
- **Why:** Renters shouldn't page through machines they can't book, but a shared link to a temporarily unavailable machine should still work.

### Filters kept in the URL
- **Chosen:** The search page reads its filters, sort and page from the query string and writes changes back with `useSearchParams`. Results are stored together with the query they belong to, so the loading state comes from comparing the two instead of being set in an effect.
- **Why:** A search can be bookmarked or shared, and the browser back button works as expected. It also satisfies React's newer hooks lint rules (no synchronous setState in effects).
- **Rejected:** Keeping filters only in component state, which loses them on refresh.

### Compare list on the client, check on the server
- **Chosen:** The vehicles picked for comparison (up to 4) are saved in localStorage. `GET /api/vehicles/compare?ids=` checks for 2 to 4 distinct ids and returns 404 if any listing has been removed since.
- **Why:** Comparing works without logging in and survives a page reload. The server still enforces the rule, and the result can be shared as a URL.

## M4: Booking workflow and double-booking prevention

### Vehicle row lock + READ COMMITTED + overlap check, all in one transaction
- **Chosen:** `create`, `approve`, `reject`, `cancel` and `expireIfOverdue` each run in a `@Transactional(isolation = READ_COMMITTED)` method. Each one first runs `SELECT … FOR UPDATE` on the vehicle row (`findByIdForUpdate`), then loads the booking and checks for overlap (`start <= otherEnd AND otherStart <= end` against APPROVED/CONFIRMED), then writes.
- **Why the lock:** Every change to the bookings of one vehicle goes through the same row lock, so they run one at a time. Different vehicles never wait on each other.
- **Why READ COMMITTED:** MySQL's default REPEATABLE READ gives each transaction a snapshot taken at its first read. A transaction that waited for the lock would still read the old booking statuses from that snapshot and approve anyway. With READ COMMITTED, each statement after the lock sees the winner's commit.
- **Measured, not assumed.** I ran `BookingConcurrencyIT` (10 threads approving 10 overlapping requests at the same moment, 5 repetitions) against real MySQL 8.4 in three setups:

  | Setup | Result |
  |---|---|
  | Lock + REPEATABLE READ (default) | Failed all 5 runs: **10 of 10** approvals succeeded, a 10-way double booking |
  | READ COMMITTED, no lock | Failed all 5 runs: InnoDB **deadlocks** (`CannotAcquireLockException`), shown to users as errors |
  | Lock + READ COMMITTED (shipped) | Passes every run: exactly **1 APPROVED, 9 REJECTED** |

- **Rejected:** A `booking_days` table with `UNIQUE(vehicle_id, day)`. It gives a pure database guarantee, but it stores one row per rented day and makes range queries and partial cancellations awkward. Also rejected: optimistic locking with `@Version` on the vehicle, which turns a busy vehicle into a retry storm and still needs the same overlap check.

### Only APPROVED and CONFIRMED bookings block dates
- **Chosen:** A PENDING request doesn't reserve anything. Approving one request automatically rejects every overlapping PENDING request in the same transaction, with an audit row for each.
- **Why:** Renters can't block a machine just by sending requests. The owner chooses, and approving one request settles the competing ones at once.

### Approval holds the dates for 24 hours
- **Chosen:** Approval sets `approved_until = now + 24h`. `BookingExpiryJob` runs every 10 minutes and marks unpaid approvals EXPIRED. Each booking is expired under the same vehicle lock, so expiry and payment can't overwrite each other.
- **Why:** An approved but unpaid booking shouldn't hold a machine forever. Payment verification (M5) also checks the window itself, so correctness doesn't depend on how often the job runs.

### Price snapshot on the booking
- **Chosen:** `bookings.price_per_day` and `total_cost` are copied when the request is made.
- **Why:** If the owner changes the price later, existing requests keep the price the renter agreed to.

### Audit rows in the same transaction as the action
- **Chosen:** `AuditService.record` uses `Propagation.MANDATORY`, so it throws if called outside a transaction. It's always called from inside the business method.
- **Why:** A booking change and its audit record are committed together or rolled back together. There can never be an approval with no audit row, or an audit row for an approval that was rolled back.

### Inclusive whole-day bookings
- **Chosen:** `days = end - start + 1`. A booking from the 5th to the 8th and one from the 8th to the 9th overlap (they share the 8th), while the 8th and the 9th are adjacent and free.
- **Why:** Equipment is handed over per day. Unit tests cover the boundaries, and `BookingIT` covers the adjacent case against MySQL.
