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

## M5: Payments (Moyasar sandbox + mock gateway)

### A small `PaymentGateway` interface with two implementations
- **Chosen:** `PaymentGateway { name(); publishableKey(); fetchPayment(id) }`, implemented by `MoyasarPaymentGateway` (Spring `RestClient`, Basic auth with the secret key) and `MockPaymentGateway` (in-memory). `PAYMENT_PROVIDER=moyasar|mock` picks one with `@ConditionalOnProperty`. The mock-pay endpoint only exists in mock mode.
- **Why:** The app runs end to end with no keys (CI, local demo, reviewers), while the code path that confirms bookings is the same for both providers. Moyasar mode refuses to start if its keys are missing.
- **Rejected:** Calling Moyasar directly from the service, which makes the payment flow impossible to test without the network.

### Never trust the browser: the server fetches the payment again
- **Chosen:** After the 3-D Secure redirect, the frontend only sends `{bookingId, paymentId}`. The backend fetches the payment from Moyasar and checks: status `paid`, currency `SAR`, amount equal to `total_cost × 100` (halalas), the booking id from `metadata.booking_id` (or the description `Rent & Build booking #id` as a fallback), that the booking belongs to this renter, and that it is APPROVED and still inside its payment window.
- **Why:** The redirect's query string (`?status=paid`) is controlled by the user. Only the provider's own record of the payment counts.

### Card data never touches our servers
- **Chosen:** Moyasar's hosted form (`cdn.moyasar.com/mpf/1.15.0`) collects card details and sends them straight to Moyasar. We store only the provider's payment id, the amount, the currency and the status.
- **Why:** It keeps the app out of PCI-DSS scope, and the "sensitive data protected" NFR is met by not holding the data at all.

### Network call outside the transaction; result recorded even on failure
- **Chosen:** `PaymentService.verify` calls the provider first, outside any transaction. A `TransactionTemplate` at READ COMMITTED then takes the same vehicle row lock as the booking code and applies the result. Failures are saved as FAILED payments, with an audit row, and committed before the 409 goes back to the user.
- **Why:** No database lock is held while waiting on a slow HTTP call. Throwing inside the transaction would roll back the evidence of a failed or suspicious payment.

### Exactly-once confirmation, enforced three ways
1. `UNIQUE(provider_payment_id)`: the same payment can't be recorded twice. A replayed callback or webhook finds the existing PAID row and does nothing.
2. Generated column `paid_booking_id = IF(status='PAID', booking_id, NULL)` with `UNIQUE`: MySQL allows any number of FAILED attempts but only one PAID payment per booking. `PaymentIT` proves the database rejects a second one.
3. The vehicle row lock serializes payment confirmation with expiry and cancellation, so a booking can't be expired and confirmed at the same moment.

### Webhook as a safety net
- **Chosen:** `POST /api/payments/webhook/moyasar` compares `secret_token` with `MessageDigest.isEqual` (constant time), ignores the payload's amounts and status, fetches the payment from Moyasar by id, and runs the same verification.
- **Why:** If the renter closes the tab after paying, the booking is still confirmed. A forged webhook can't confirm anything, because the data comes from Moyasar's API, not from the request.

### Timestamps sent with their offset
- **Chosen:** Responses send times as `OffsetDateTime` in Asia/Riyadh (`2026-10-03T01:59:28+03:00`).
- **Why:** Found while testing the payment countdown: a plain `LocalDateTime` was read by the browser in its own time zone and was 3 hours off.

## M6: Messaging, notifications and admin

### One conversation per (vehicle, renter), enforced by the database
- **Chosen:** `conversations` has `UNIQUE(vehicle_id, renter_id)`. Only renters can start a conversation (`POST /api/conversations` returns the existing one if there is one), and both participants can then send messages. If two "start" requests race, the second hits the unique key and simply reads the row the first one created.
- **Why:** This matches the class diagram's renter ↔ owner communication without tying messages to a booking, since renters ask questions *before* booking. Owners can only reply; they can't contact renters out of the blue.
- **Rejected:** Linking messages to `bookingId` as in the class diagram, which would make it impossible to ask anything before booking.

### Polling instead of WebSockets
- **Chosen:** The open chat polls every 5 s, the inbox every 15 s, and the navbar badges every 30 s (plus on each navigation). Unread state is a `read_at` timestamp, set in one bulk `UPDATE` when a thread is opened.
- **Why:** It is simple, works through any proxy or free host, keeps the backend stateless (no sticky WebSocket sessions), and is fast enough for a rental conversation.
- **Rejected:** STOMP/WebSockets. They are better for real-time chat, but need sticky sessions or a message broker to scale horizontally. This would be the upgrade path.

### Notification badges from one summary endpoint
- **Chosen:** `GET /api/summary` returns `{unreadMessages, pendingRequests, awaitingPayment}` using three indexed `COUNT` queries.
- **Why:** It covers the activity diagram's "notify owner" step inside the app (owners see a Requests badge right after a renter books) with one cheap request.
- **Rejected:** Email or SMS notifications, which need a provider account. Listed as a next step.

### Deactivation takes effect immediately and cascades to listings
- **Chosen:** Deactivating a user makes their next request return 401 (the JWT filter reloads the user). A deactivated owner's listings stop being "listed": `Vehicle.isListed()` and the search Specification both require `owner.active`. Admins can't deactivate themselves or other admins. Every change is audited.
- **Why:** Moderation has to be immediate. Hiding a banned owner's machines is the expected behaviour, and nothing is deleted, so reactivating restores everything.

### Demo mode protects the shared demo accounts
- **Chosen:** With `DEMO_MODE=true`, seeded accounts are `demo_protected` and can't be deactivated. The admin console shows them with a "demo" tag, and the error suggests registering a fresh account to try the feature.
- **Why:** On a public demo, one visitor shouldn't be able to lock the next visitor out of the recruiter-facing accounts.

## M7: Docker, end-to-end tests and deployment

### Multi-stage images, non-root runtime
- **Chosen:** The backend builds with `eclipse-temurin:21-jdk` and runs on `eclipse-temurin:21-jre-alpine` as an unprivileged `app` user, with `-XX:MaxRAMPercentage=75` so the JVM sizes its heap from the container's memory limit. The frontend builds with `node:22-alpine` and is served by `nginx:1.29-alpine`, which also reverse-proxies `/api`.
- **Why:** The runtime images contain no compiler, Maven or Node, which makes them smaller (backend 415 MB, frontend 93 MB) and gives them less attack surface. The memory flag stops the JVM from being killed on 512 MB free hosts.
- **Rejected:** Running the jar as root on a full JDK image, which is simpler but larger and less safe.

### Compose with health-gated startup
- **Chosen:** `mysql` → `backend` → `frontend`, where each `depends_on` waits for `service_healthy`. MySQL data lives on a named volume, every service has `restart: unless-stopped`, and `JWT_SECRET` must be set (`${JWT_SECRET:?…}`), so the stack won't start with a missing secret.
- **Why:** `cp .env.example .env && docker compose up --build` works on the first try, with no race where the API connects before MySQL accepts connections.

### nginx details worth knowing
- `try_files $uri /index.html` makes deep links like `/vehicles/3` work after a refresh.
- `/assets/*` files are hashed by Vite, so they get `immutable` one-year caching, while `index.html` is `no-cache`.
- nginx's `add_header` inside a `location` **replaces** the server-level headers instead of adding to them. That's why the security headers are repeated in each static location, and why `/api` relies on Spring Security's own headers (otherwise every API response would carry them twice). I found this by checking the headers with `curl -I`.

### One golden-path E2E test, not many
- **Chosen:** A single Playwright test drives the real UI through the core story:
  1. An owner lists a vehicle with a photo.
  2. A renter filters, gets a quote, books and messages the owner.
  3. The owner replies and approves.
  4. The renter pays.
  5. A second renter sees "already booked" and gets a 409 from the API.
  6. The admin sees the audit trail.

  It uses unique data each run, so it can be repeated on the same database.
- **Why:** The unit and integration suites already cover the edge cases. The E2E test proves the pieces (nginx, the SPA, the API, MySQL) work together, and it runs in CI against the real `docker compose` stack.
- **Rejected:** A large E2E suite. Browser tests are slow and the most likely to be flaky, so they should be few and high-value.

### Free hosting by default, with honest trade-offs
- **Chosen:** Vercel (static) + Render free (Docker) + Aiven free MySQL. Railway is documented as the paid alternative with no cold starts. Render reads `render.yaml`, so the service is defined in code.
- **Why:** The demo costs nothing to keep online. The README tells visitors about the cold start up front instead of hiding it.
- **Update (M8):** superseded. After measuring the free tier's cold start, the public demo moved to Railway. See [Railway for the public demo](#railway-for-the-public-demo-after-measuring-the-free-tier).

### Nightly demo reset
- **Chosen:** When `DEMO_MODE=true`, `DemoResetJob` runs at 03:00 Riyadh time. In one transaction, it deletes all rows in foreign-key order and reseeds the demo data with dates relative to "today".
- **Why:** Visitors can approve, pay and deactivate things freely, and the next day the demo is back to a clean, realistic state with upcoming dates.

## M8: Performance evidence

All numbers below come from [PERFORMANCE.md](PERFORMANCE.md): 100,000 vehicles and 200,000 bookings, k6 at 20 and 40 virtual users, with k6, the API and MySQL all on the **same 4-core VM**.

### Search indexes chosen from EXPLAIN, not from the original plan
- **Chosen:** V6 adds `(type, city, price_per_day)`, `(city, price_per_day)`, `(price_per_day)` and `(created_at)`. EXPLAIN on a type + city search went from a full scan of about 99k rows plus a filesort to a range scan of 726 rows.
- **Why not the planned `(active, …)` indexes:** a leading `active` column matches about 98% of rows, so it doesn't narrow the search, and MySQL didn't choose those indexes in EXPLAIN.
- **How:** the indexes were added in a separate migration after measuring without them, so the "before" numbers are real. V1–V5 were not edited after their first commit.

### Capped result count (API change)
- **Chosen:** vehicle search counts matches with `SELECT id … LIMIT 1001` instead of an exact `COUNT(*)`. Above 1,000, the response has `totalElements: 1000` and `approximate: true`, and the UI shows "1,000+".
- **API change:** every page response now has two extra fields:
  - `approximate`: only vehicle search can set it to true.
  - `hasNext`: search fetches `size + 1` rows to know whether another page exists, so it never guesses from the count.

  Pagination has no "last page" button when the total is approximate. Both fields are documented in Swagger.
- **Why:** `EXPLAIN ANALYZE` showed the page query for "newest first" took 0.2 ms, while the exact count took 189 ms. Under load, those counts queued on the CPU. With indexes alone, `newest` still had a p95 of 2,888 ms at 20 VUs. Indexes plus the cap brought the whole search mix from 2,743 ms (no indexes) to 259 ms at 20 VUs.
- **Rejected:** caching exact counts (stale, and one entry per filter combination), and keeping exact counts with indexes alone (too slow, as measured above).

### Recovery measured from real crashes only
- **Chosen:** recovery time is measured after `kill -9` on the Java process inside the backend container (and on `mysqld` inside the MySQL container). The signal is sent from the host to the process's host PID, and the timer stops when `/api/actuator/health` through nginx returns `UP`.
- **Why:**
  - `docker kill` is a *manual* stop, and Docker's restart policies (`unless-stopped`) don't apply after it, so the container never comes back. My first attempt "never recovered" for exactly this reason.
  - `docker exec … kill -9 1` doesn't work either, because the kernel ignores signals sent to PID 1 from inside its own PID namespace.
  - A real crash is the process dying on its own, and that is what the restart policy is for.

### Load generator on the same machine
- **Chosen:** k6 ran on the same 4-core VM as the API and MySQL, and every published number says so.
- **Why:** this was the only machine available. Sharing the CPU makes the results conservative, and every before/after comparison used the same dataset, VUs and machine, with only the named change between them.

### The perf profile only runs against a local database
- **Chosen:** `PerfDataGenerator` exists only under the `perf` profile and refuses to start unless the datasource host is exactly `localhost`, `127.0.0.1` or `perf-mysql`. A missing or unparseable host (multi-host or `loadbalance` URLs, malformed URLs) is refused too, which `PerfDataGeneratorTest` covers.
- **Why:** it bulk-inserts 100,000 vehicles and 200,000 bookings. Pointing it at the hosted demo database by mistake would wreck the demo, so the code rejects it instead of relying on care.

### Railway for the public demo, after measuring the free tier
- **Measured:** a dry run with Render free's limits (`docker run --cpus=0.1 --memory=512m`, demo profile, fresh MySQL 8.4) took **277.4 s** to become healthy on a first deploy and **283.0 s** on a restart with existing data. All four runs, including the lazy-init ones below, fell between 275 and 283 s. Seeding isn't the cost. The startup log shows the time spread across class loading, Hibernate and Tomcat setup on a tenth of a CPU. Memory was fine: peak 354–357 MiB of 512 MiB, with no out-of-memory kills.
- **Tried:** `spring.main.lazy-initialization=true`. It gave 282.7 s and 274.8 s, so no gain. It would also have disabled the `@Scheduled` jobs (booking expiry and the nightly demo reset), because lazy beans that nothing requests are never created. It wasn't committed.
- **Chosen:** Railway Hobby ($5/month plus usage, roughly $8–12/month for this setup) for the API and MySQL. The API never sleeps, so a recruiter opening the demo once gets an immediate response. Its heap is capped with `-Xmx384m`, which matches the measured peak.
- **Kept:** Render + Aiven stays documented as the free alternative, with the measured 4.5–5 minute cold start. `render.yaml` stays in the repository.
- **Rejected for now:** startup work such as Spring AOT, class data sharing or a native image. It might cut the cold start, but it adds build complexity for a hosting problem that roughly $8–12 per month solves.
