# Performance and Reliability Evidence

Every number below was measured. Nothing is estimated. The scripts are in [`perf/`](../perf), the data generator is [`PerfDataGenerator`](../backend/src/main/java/com/rentbuild/seed/PerfDataGenerator.java), and the migration that added the indexes is [`V6__search_indexes.sql`](../backend/src/main/resources/db/migration/V6__search_indexes.sql).

## Test machine and setup

| Item | Value |
|---|---|
| Machine | 4 vCPU Intel Xeon @ 2.80 GHz, 15 GB RAM (a single cloud VM) |
| Database | MySQL 8.4 in Docker, default settings |
| API | Spring Boot 4.1.1 on Java 21, Hikari pool of 20 connections |
| Load generator | k6 2.3.0 (Docker, `--network host`), **on the same machine** as the API and the database |
| Dataset | **100,000 vehicles**, **200,000 bookings** (80k CONFIRMED, 20k APPROVED, 40k PENDING, the rest rejected, cancelled or expired), 50 owners, 500 renters |

The load generator, API and database share the same 4 cores, so the numbers are conservative. In production they would run on separate machines.

**Fair comparisons:** each before/after pair below used the same dataset, the same number of VUs and the same machine, with only the named change between them.

How to reproduce it:

```bash
docker run -d --name perf-mysql -p 127.0.0.1:3307:3306 -e MYSQL_ROOT_PASSWORD=root \
  -e MYSQL_DATABASE=perf -e MYSQL_USER=perf -e MYSQL_PASSWORD=perf mysql:8.4
java -jar backend/target/rent-build-backend-1.0.0.jar --spring.profiles.active=perf --server.port=8081 \
  "--spring.datasource.url=jdbc:mysql://127.0.0.1:3307/perf?rewriteBatchedStatements=true" \
  --spring.datasource.username=perf --spring.datasource.password=perf
# generates the dataset on first start (about 18 s), then:
docker run --rm --network host -v $PWD/perf:/scripts -e VUS=20 grafana/k6 run /scripts/search.js
docker run --rm --network host -v $PWD/perf:/scripts -e VUS=20 grafana/k6 run /scripts/booking.js
```

The `perf` profile must never be pointed at the hosted demo database.

---

## 1. Search over 100,000 listings

`search.js` sends a realistic mix of four searches, each 25% of traffic:

| Tag | Request |
|---|---|
| `newest` | no filters, newest first, pages 1–3 |
| `type_city` | vehicle type + city |
| `city_price` | city + 1,500 SAR price window, sorted by price |
| `type_dates` | vehicle type + 3-day date range (`NOT EXISTS` against approved/confirmed bookings) |

Each run lasted 45 s at a constant number of virtual users (VUs) against the 100,000-vehicle / 200,000-booking dataset, with k6 on the same 4-core VM. **40 VUs is 2× the 20-VU baseline**, which tests the "2× concurrent users" requirement.

### Step 1: no search indexes (only primary and foreign keys)

`EXPLAIN` of the real query Hibernate generates for a filtered search:

```
| table | type   | key                               | rows  | Extra                                |
| v1_0  | ALL    | NULL                              | 99072 | Using where; Using filesort          |
| o1_0  | eq_ref | PRIMARY                           | 1     | Using where                          |
| b1_0  | ref    | idx_bookings_vehicle_status_dates | 1     | Using where; Not exists; Using index |
```

Every search did a **full table scan of about 99k rows plus a filesort**. The `NOT EXISTS` date check already used the booking index added in V3.

| VUs | Throughput | p50 | **p95** | p99 | Errors |
|---|---|---|---|---|---|
| 20 | 14.7 req/s | 1,025 ms | **2,743 ms** | 3,043 ms | 0% |
| 40 | 16.6 req/s | 2,128 ms | **3,819 ms** | 4,378 ms | 0% |

### Step 2: add `V6__search_indexes.sql`

```sql
CREATE INDEX idx_vehicles_type_city_price ON vehicles (type, city, price_per_day);
CREATE INDEX idx_vehicles_city_price ON vehicles (city, price_per_day);
CREATE INDEX idx_vehicles_price ON vehicles (price_per_day);
CREATE INDEX idx_vehicles_created ON vehicles (created_at);
```

Same dataset, VUs and machine; only V6 added. The same query now does a **range scan of 726 rows** on `idx_vehicles_type_city_price`, and its `COUNT` dropped from 59 ms to 10 ms. Filtered searches got about 3× faster (`type_city` p95 went from 1,025 to 311 ms at 20 VUs). Two searches stayed slow:

| Query (20 VUs) | p95 |
|---|---|
| `newest` | 2,888 ms |
| `type_dates` | 1,285 ms |

`EXPLAIN ANALYZE` showed why. The **page** queries were already fast (0.2 ms for `newest`, 1.1 ms for `type_dates`). The time went into Spring Data's **exact `COUNT(*)`** for the page total: 189 ms to count all 93,118 matching vehicles, and 85 ms for `type_dates`. Under load, those counts queued on the CPU.

### Step 3: count only up to 1,000

Same dataset, VUs and machine as step 2; only the count changed. Search now counts with `SELECT id … LIMIT 1001`, which stops early. Totals above 1,000 come back as `{"totalElements": 1000, "approximate": true}`, and the UI shows "1,000+ vehicles found". Smaller result sets keep exact totals. A `hasNext` field (from fetching `size + 1` rows) tells the UI whether another page exists, so there is no "last page" button when the total is approximate.

| VUs | Throughput | p50 | **p95** | p99 | Errors |
|---|---|---|---|---|---|
| 20 | 136.0 req/s | 139 ms | **259 ms** | 333 ms | 0% |
| 40 (2×) | 164.5 req/s | 230 ms | **426 ms** | 548 ms | 0% |

p95 by query at 40 VUs (same dataset, same VM): `newest` 365 ms · `type_city` 433 ms · `city_price` 410 ms · `type_dates` 478 ms.

### Summary (100,000 vehicles, 200,000 bookings; k6 on the same 4-core VM)

| | No indexes | Final | Change |
|---|---|---|---|
| p95 at 20 VUs | 2,743 ms | 259 ms | **10.6× faster** |
| p95 at 40 VUs (2×) | 3,819 ms | 426 ms | **9.0× faster** |
| Throughput at 40 VUs | 16.6 req/s | 164.5 req/s | **9.9× more** |
| Errors | 0% | 0% | |

Doubling the users from 20 to 40 VUs raised p95 from 259 ms to 426 ms with no errors.

---

## 2. Booking write path under load

Same dataset (100,000 vehicles, 200,000 bookings) and same 4-core VM, with k6 on it. `booking.js` logs in 40 renters. Each iteration checks availability for a random vehicle and date range, then sends `POST /api/bookings`. Every create takes the vehicle row lock (`SELECT … FOR UPDATE`) and runs the overlap check at READ COMMITTED.

| VUs | Requests | Throughput | Availability p95 | **Create p95** | Checks passed |
|---|---|---|---|---|---|
| 20 | 10,206 | 208.8 req/s | 98 ms | **242 ms** | 100% |
| 40 | 13,620 | 280.0 req/s | 176 ms | **335 ms** | 100% |

These two runs created 11,319 booking requests. Every response was either 201 or a clear 409, with no 500s and no lock timeouts. Correctness under contention (exactly one winner among 10 simultaneous overlapping approvals) is proven separately by `BookingConcurrencyIT` on real MySQL in CI.

---

## 3. Recovery after a crash (target: back within 7 minutes)

Only real crashes are reported. Each test sends `kill -9` from the host to the host PID of the process running *inside* the container (the Java process in `backend`, `mysqld` in `mysql`), so the process dies the way it would on an out-of-memory kill or a segfault. The timer runs from the kill until `GET /api/actuator/health` through nginx returns `UP`. For MySQL it also waits for a real search request to return 200. Setup: the `docker compose` stack with `restart: unless-stopped`, on the same 4-core VM, with nothing else running.

| What was killed | How | Back after (3 runs) |
|---|---|---|
| API (JVM) | `kill -9 <host PID of java>` | **11.3 s, 12.1 s, 11.6 s** |
| MySQL | `kill -9 <host PID of mysqld>` | **10.8 s, 2.1 s, 1.7 s** (Hikari reconnected by itself) |

An earlier set of JVM runs took 16.9–18.0 s while the 100k-vehicle perf stack was also running on the VM. The table shows the later runs, which had the machine to themselves.

Before and after every MySQL crash there were **3 CONFIRMED bookings and 3 PAID payments**. Nothing committed was lost, because InnoDB's redo log replays committed transactions on restart.

Why not `docker kill`: Docker treats `docker kill <container>` as a *manual* stop, and restart policies (`unless-stopped`) don't apply after it, so the container never comes back. My first attempt "never recovered" for exactly this reason. `docker exec <container> kill -9 1` doesn't work either, because the kernel ignores signals sent to PID 1 from inside its own namespace. That's why the kill comes from the host.

---

## 4. Time to book for a first-time user (target: under 4 minutes)

- **Scripted lower bound:** a Playwright script that logs in, filters by type, opens a vehicle, picks dates, waits for the live quote and requests the booking took **1.3–1.4 s** (3 runs). The flow is 6 actions from login to "Request sent".
- **The study with first-time users has not been run yet.** The requirement is about first-time human users, which a script can't stand in for. Protocol to run with 3–5 people who have never seen the app:
  1. Give them the URL and a demo renter login, and say: *"Book any excavator in Riyadh for three days next month."*
  2. Start a timer when the home page loads. Stop it when "Request sent" appears. Don't help them.
  3. Record each time and any place they hesitated. Report the median, and fix the biggest hesitation point.

---

## 5. Test suite and coverage

| Suite | Count | Runs against |
|---|---|---|
| Unit (JUnit 6 + Mockito, fixed `Clock`) | 91 | in memory |
| Integration (`@SpringBootTest` + MockMvc) | 96 | real MySQL 8.4 via Testcontainers |
| Concurrency (`BookingConcurrencyIT`, part of the integration count) | 11 runs × 10 threads | real MySQL 8.4 |
| End to end (Playwright golden path) | 1 | full `docker compose` stack |

JaCoCo line coverage, merged from the unit and integration runs of `./mvnw verify`:

| Package | Lines | Branches |
|---|---|---|
| `service` | **94.0%** | 82.0% |
| `security` | 100% | 95.0% |
| `controller` | 95.9% | 75.0% |
| `payment` | 95.6% | 68.8% |
| **All code** | **90.9%** | 78.0% |

**JaCoCo exclusions: none.** Every class counts, including configuration, DTOs, entities, the seeders (`PerfDataGenerator` only runs under the `perf` profile, so most of it is uncovered) and `RentBuildApplication.main`.

## What is not claimed

- **100,000 real visitors** or **99% monthly uptime**. These depend on the hosting plan. The free tier sleeps when idle, and no long-running uptime monitoring was done.
- Results from separate machines. Everything above ran on one 4-core VM.
- A median human booking time. It still needs the protocol in section 4.
