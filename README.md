# Rent & Build

**A marketplace for renting construction equipment in Saudi Arabia.** Owners list excavators, cranes and loaders. Renters search, compare, book, pay and message the owner, and double bookings are prevented even when requests arrive at the same moment.

Built by **Wael Alanezi**, a Software Engineering student at Prince Sultan University, from a design made by a six-person SE201 team.

[![CI](https://github.com/Wael-Alanezi/Rent-Build/actions/workflows/ci.yml/badge.svg)](https://github.com/Wael-Alanezi/Rent-Build/actions/workflows/ci.yml)
![Coverage](https://img.shields.io/badge/coverage-91%25%20lines-brightgreen)
![Java](https://img.shields.io/badge/Java-21-orange?logo=openjdk)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1-6DB33F?logo=springboot&logoColor=white)
![React](https://img.shields.io/badge/React-19-61DAFB?logo=react&logoColor=black)
![MySQL](https://img.shields.io/badge/MySQL-8.4-4479A1?logo=mysql&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-compose-2496ED?logo=docker&logoColor=white)
![Playwright](https://img.shields.io/badge/E2E-Playwright-2EAD33?logo=playwright&logoColor=white)

**Live demo:** _pending deployment. Setup steps are in [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md)._

![Rent & Build home page](docs/screenshots/home.png)

<p align="center"><img src="docs/demo.gif" alt="Renter books an excavator, owner approves, renter pays" width="900"></p>

---

## Try it

| Role | Email | Password |
|---|---|---|
| Renter | `renter1@rentbuild.sa` | `Password123!` |
| Owner | `owner1@rentbuild.sa` | `Password123!` |
| Admin | `admin@rentbuild.sa` | `Password123!` |

The login page has one-click buttons for each role. Payments run in **test mode** by default, so no card is charged and the server still verifies every payment. **Payment status:** the payment flow is verified against a mocked Moyasar API; a live sandbox test is pending deployment. To set up Moyasar sandbox payments, see [DEPLOYMENT.md](docs/DEPLOYMENT.md#moyasar-sandbox-payments-optional). The interactive API docs are at `/api/swagger-ui.html`.

## Features

| Renters | Owners | Admins |
|---|---|---|
| Search by type, city, price range and **available dates** | List vehicles with up to 6 photos | Paged lists of users, vehicles and bookings |
| Compare 2–4 vehicles side by side | Edit price and details, toggle availability | Deactivate users (locked out immediately) |
| Live total cost before booking | Approve or decline requests | Hide or restore listings |
| Pay online (Moyasar: mada, Visa, Mastercard) | Overlapping requests auto-declined on approval | Full audit log of critical actions |
| Message the owner before booking | Reply to renters in the inbox | Demo accounts protected on the public demo |
| Unread and awaiting-payment badges | Pending-request badge and dashboard stats | |

## Technical highlights

- **Double booking is impossible, and there's a test that proves it.** Each booking write locks the vehicle row (`SELECT … FOR UPDATE`), runs at `READ COMMITTED`, checks for overlap, and writes in one transaction. `BookingConcurrencyIT` fires 10 simultaneous approvals for overlapping dates at real MySQL and asserts exactly one wins, 5 times in a row in CI. Removing either safeguard makes the test fail: under MySQL's default REPEATABLE READ, **10 of 10** approvals succeeded, and without the lock InnoDB deadlocked ([details](docs/DECISIONS.md#m4-booking-workflow-and-double-booking-prevention)).
- **JWT plus role-based access in two layers.** Stateless HS256 tokens. URL rules decide which role reaches `/api/owner/**`, `/api/admin/**` and so on, and services check ownership ("is this your booking?"). The JWT filter reloads the user on every request, so deactivating an account takes effect on the next call. Failed logins are rate-limited (429 after 5).
- **Payment integration that doesn't trust the browser.** Moyasar's hosted form keeps card data off our servers. After the redirect, the backend fetches the payment from Moyasar and checks status, currency, the amount in halalas, booking id, renter and payment window under the same row lock. A webhook (secret compared in constant time) covers closed tabs, and replays do nothing. A generated column plus a `UNIQUE` index lets **MySQL itself** allow only one PAID payment per booking. The flow is verified against a mocked Moyasar API; a live sandbox test is pending deployment.
- **Audit log in the same transaction.** Bookings created, approved, rejected, cancelled and expired, listings created and deleted, users deactivated and payments are all recorded through `AuditService` with `Propagation.MANDATORY`, so an audit row is committed or rolled back together with the action.
- **Measured performance.** On 100,000 vehicles and 200,000 bookings, with k6 on the same 4-core VM as the API and MySQL, indexes and a capped count brought search p95 at 20 VUs from **2,743 ms to 259 ms**. At 2× load (40 VUs) it is **426 ms with 0% errors**, and throughput went from 16.6 to **164.5 req/s**.
- **Tests at every level, in CI.** 91 unit tests, 96 integration tests on **real MySQL 8.4 via Testcontainers** (no H2), and a Playwright end-to-end test against the full `docker compose` stack. **90.9% line coverage** (94.0% on services), with no JaCoCo exclusions.
- **Schema as code.** Six Flyway migrations with CHECK constraints, foreign keys and indexes. Hibernate only validates.

## Architecture

```mermaid
flowchart LR
    subgraph Client["Presentation tier"]
        SPA["React 19 SPA<br/>Vite · React Router · Axios"]
    end
    subgraph Server["Business tier: Spring Boot 4"]
        C["Controllers<br/>(REST, validation)"] --> S["Services<br/>(rules, transactions,<br/>row locks, audit)"]
        S --> R["Repositories<br/>(Spring Data JPA,<br/>Specifications)"]
        S --> G["PaymentGateway<br/>Moyasar | Mock"]
        F["JWT filter + URL rules"] --> C
    end
    subgraph Data["Data tier"]
        DB[("MySQL 8.4<br/>Flyway V1–V6")]
    end
    SPA -- "HTTPS /api (JSON + Bearer JWT)" --> F
    R --> DB
    G -- "GET /v1/payments/{id}" --> M["Moyasar API"]
    M -. "webhook payment_paid" .-> C
```

```mermaid
erDiagram
    USERS ||--o{ VEHICLES : owns
    USERS ||--o{ BOOKINGS : rents
    VEHICLES ||--o{ VEHICLE_PHOTOS : has
    VEHICLES ||--o{ BOOKINGS : "is booked in"
    BOOKINGS ||--o{ PAYMENTS : "paid by"
    VEHICLES ||--o{ CONVERSATIONS : "is about"
    USERS ||--o{ CONVERSATIONS : "renter / owner"
    CONVERSATIONS ||--o{ MESSAGES : contains
    USERS ||--o{ AUDIT_LOGS : "actor of"
    USERS {
        bigint id PK
        varchar email UK
        varchar role
        bit active
    }
    VEHICLES {
        bigint id PK
        bigint owner_id FK
        varchar type
        varchar city
        decimal price_per_day
        varchar availability_status
        datetime deleted_at
    }
    BOOKINGS {
        bigint id PK
        bigint vehicle_id FK
        bigint renter_id FK
        date start_date
        date end_date
        decimal total_cost
        varchar status
        datetime approved_until
    }
    PAYMENTS {
        bigint id PK
        bigint booking_id FK
        varchar provider_payment_id UK
        bigint amount_halalas
        varchar status
        bigint paid_booking_id UK "generated, unique when PAID"
    }
    CONVERSATIONS {
        bigint id PK
        bigint vehicle_id FK
        bigint renter_id FK
        bigint owner_id FK
    }
    MESSAGES {
        bigint id PK
        bigint conversation_id FK
        varchar content
        datetime read_at
    }
```

Booking lifecycle: `PENDING → APPROVED (24 h to pay) → CONFIRMED`. A booking can also end as `REJECTED` (by the owner, or automatically when an overlapping request is approved), `CANCELLED` (by the renter) or `EXPIRED` (unpaid, or never decided). Only `APPROVED` and `CONFIRMED` bookings block dates.

## Non-functional requirements: evidence

| Requirement (SE201 design document) | How it is met | Evidence |
|---|---|---|
| Block double booking of the same equipment | Row lock + READ COMMITTED + overlap check | `BookingConcurrencyIT` on MySQL, in CI |
| Role-based access; users see only their own data | URL rules + ownership checks in services | `SecurityIT` (19 route/role cases) + 403 tests per resource |
| All critical actions recorded | Audit log in the same transaction | Integration tests assert audit rows; admin audit tab |
| Sensitive data protected | BCrypt, secrets in env vars only, HTTPS hosts, no card data stored | [DECISIONS.md](docs/DECISIONS.md) |
| 100,000 equipment records without breakdown | Indexes + capped count + paging | Search p95 **259 ms** at 20 VUs over 100,000 vehicles and 200,000 bookings, k6 on the same 4-core VM ([PERFORMANCE.md](docs/PERFORMANCE.md)) |
| 2× concurrent users | Stateless JWT, no server sessions | 20 → 40 VUs on the same dataset and VM: p95 259 → **426 ms**, 0% errors |
| Restore within 7 minutes | Health checks, `restart: unless-stopped` | Real crash (`kill -9` of the process inside the container), 3 runs each: JVM back in **11.3–12.1 s**, MySQL in **1.7–10.8 s** |
| No confirmed booking lost in a crash | InnoDB transactions, named volume | `kill -9 mysqld`, 3 runs: confirmed bookings 3 → 3, paid payments 3 → 3 |
| Clear error messages | One JSON error shape with per-field messages | Shown under each form field |
| Desktop and tablet | Responsive CSS, checked at 1280 and 768 px | [Screenshots](#screenshots) |
| Book within 4 minutes | 6 actions from login to request | **Not yet verified with users.** Only a scripted lower bound exists (1.3–1.4 s); the first-time-user study hasn't been run yet ([protocol](docs/PERFORMANCE.md#4-time-to-book-for-a-first-time-user-target-under-4-minutes)) |

Not claimed: 100,000 real visitors or 99% uptime, which depend on the hosting plan, or a human booking time, which still needs the user study.

## Engineering decisions

The full record, with the alternatives I rejected, is in [docs/DECISIONS.md](docs/DECISIONS.md). The most important ones:

1. **Locking strategy, chosen from measurements.** I tested the double-booking guarantee in three configurations on real MySQL and kept the only one that passed.
2. **Capped counts instead of exact totals.** `EXPLAIN ANALYZE` on the 100,000-vehicle dataset showed the page query took 0.2 ms but `COUNT(*)` took 189 ms, so totals above 1,000 are shown as "1,000+" (the GitHub approach). A `hasNext` flag drives the Next button.
3. **Photos stored in MySQL, not on disk.** This keeps the API stateless, so it can scale horizontally and survives free hosts that wipe the disk on every deploy. File types are checked from the bytes, not the file name.
4. **Server-side payment verification with three exactly-once guards:** unique provider id, unique paid booking, and the row lock.
5. **Testcontainers instead of H2.** The locking guarantee and the CHECK constraints only mean something on the real database.

## From design to code

The SE201 team's UML ([use case](docs/design/use-case-diagram.png), [sequence](docs/design/sequence-diagram.png), [class](docs/design/class-diagram.png), [activity](docs/design/activity-diagram.png), [architecture](docs/design/architecture.png)) was implemented as designed, except where the code needed something different:

| Class diagram | Implementation | Why |
|---|---|---|
| `hourlyRate`, `minRentalHours` | `price_per_day`, `min_rental_days` | Equipment is rented by the day |
| `startDateTime`, `endDateTime` | `start_date`, `end_date` (inclusive) | Whole-day bookings make overlap unambiguous |
| Booking linked only to User | Booking also references the Vehicle | A booking must say what it books |
| Communicate with `bookingId` | `conversations` + `messages` per vehicle and renter | Renters ask questions before booking |
| String statuses | Enums + CHECK constraints | Only valid values can be stored |
| `location` | `city` (fixed list) + `area` | Reliable location filter |
| Payment Gateway (sequence diagram) | `PaymentGateway` interface: Moyasar or Mock | Runs without keys; same verification path |

**Role mapping:** the document's *Admin / Operator / Client* map to **ADMIN / OWNER / RENTER** (the class diagram's names).

## Screenshots

| | |
|---|---|
| ![Search](docs/screenshots/search.png) | ![Vehicle details with live quote](docs/screenshots/details.png) |
| ![Compare](docs/screenshots/compare.png) | ![Payment](docs/screenshots/payment.png) |
| ![Owner dashboard](docs/screenshots/owner-dashboard.png) | ![Booking requests](docs/screenshots/owner-requests.png) |
| ![Messages](docs/screenshots/messages.png) | ![Admin audit log](docs/screenshots/admin-audit.png) |

Tablet (768 px):

| | | |
|---|---|---|
| ![Tablet search](docs/screenshots/tablet-search.png) | ![Tablet details](docs/screenshots/tablet-details.png) | ![Tablet requests](docs/screenshots/tablet-owner-requests.png) |

## Tech stack

| Layer | Technology (pinned version) |
|---|---|
| Backend | Java 21, Spring Boot 4.1.1 (Spring Framework 7.0.9, Spring Security 7.1.1, Hibernate 7.4.5), JJWT 0.13.0, springdoc-openapi 3.1.1 |
| Database | MySQL 8.4, Flyway 12.4.0 |
| Frontend | React 19.3.0, React Router 7.18.4, Vite 8.3.2, Axios 1.20.0, plain CSS with design tokens |
| Payments | Moyasar payment form 1.15.0 + REST API (sandbox) |
| Testing | JUnit 6.0.3, Mockito 5.23, Testcontainers 2.0.5, JaCoCo 0.8.15, Playwright 1.63.0, k6 2.3.0 |
| Runtime | Docker, docker compose, nginx 1.29, Eclipse Temurin 21 (Alpine JRE) |
| CI/CD | GitHub Actions (backend, frontend and E2E jobs); Vercel and Render deploy from `main` |

## Run it locally

**With Docker (one command):**

```bash
cp .env.example .env
docker compose up --build
```

Open http://localhost:3000. The API and Swagger UI are at http://localhost:3000/api/swagger-ui.html. Demo data is seeded on the first start.

**Without Docker** (Java 21, Node 22 and a MySQL 8 instance):

```bash
docker compose up -d mysql                      # or point SPRING_DATASOURCE_URL at your own MySQL
cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
cd frontend && npm install && npm run dev       # http://localhost:5173 (proxies /api to :8080)
```

**Tests:**

```bash
cd backend && ./mvnw verify                     # unit + integration (needs Docker for Testcontainers), JaCoCo report in target/site/jacoco
cd frontend && npm run lint && npm run build
cd e2e && npm ci && npx playwright install chromium && npx playwright test   # against a running stack on :3000
```

## API

42 REST operations, all documented in Swagger UI. The main groups:

| Group | Endpoints | Access |
|---|---|---|
| Auth | `POST /api/auth/register`, `POST /api/auth/login`, `GET /api/auth/me` | public / any |
| Vehicles | `GET /api/vehicles` (filters, sort, paging), `/{id}`, `/{id}/availability`, `/{id}/booked-ranges`, `/compare`, `GET /api/meta`, `GET /api/photos/{id}` | public |
| Owner | `/api/owner/vehicles` (CRUD, availability, photos), `/api/owner/bookings` (list, approve, reject) | OWNER |
| Renter | `POST /api/bookings`, `GET /api/bookings/my`, `/{id}`, `PATCH /{id}/cancel` | RENTER |
| Payments | `GET /api/payments/config`, `POST /api/payments/verify`, `POST /api/payments/webhook/moyasar` | public / RENTER / signed |
| Messaging | `/api/conversations` (list, start), `/{id}/messages` (read, send), `GET /api/summary` | OWNER, RENTER |
| Admin | `/api/admin/users`, `/vehicles`, `/bookings`, `/audit-logs`, activate and deactivate | ADMIN |

Errors always look like `{"status": 409, "error": "Conflict", "message": "...", "fieldErrors": {}}`.

## Deployment

Frontend on **Vercel**, API on **Render** (Docker, `render.yaml` blueprint), database on **Aiven** free MySQL, all on free tiers. Railway is documented as a paid alternative with no cold starts. The free API sleeps when idle, so **the first request after a sleep can take about 5 minutes**: under Render's free limits (0.1 CPU, 512 MB), simulated locally with `docker run --cpus=0.1 --memory=512m`, the API took 275–283 s to become healthy. Render's own wake-up adds to that. Step-by-step guide: [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md).

## What I would do next

- Refunds through the Moyasar API when an extra payment arrives or a confirmed booking is cancelled
- Email and SMS notifications (owner gets a new request, renter's booking is approved)
- Object storage (S3 or R2) and a CDN for photos once traffic justifies it
- WebSockets for chat, with a message broker so it can still scale horizontally
- Arabic and RTL support, and owner payouts
- Keyset pagination for deep result pages (offset paging slows down far past the first 1,000 results)

## Credits

**Original design (Phases 1–3: requirements, UML and architecture):** SE201 course project, supervised by **Prof. Mohammed Ladan**, by **Wael Alanezi, Wael Abo Shar, Abdulrahman Alharthi, Yazeed Althuyayb, Rayan Qurban and Nasser Abaaud**.

**Full-stack implementation (this repository):** **Wael Alanezi**, Software Engineering student at Prince Sultan University. Implemented with Claude Code as an AI pair programmer.

The vehicle illustrations are original SVG artwork made for this project.

## License

[MIT](LICENSE) © 2026 Wael Alanezi
