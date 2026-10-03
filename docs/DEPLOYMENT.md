# Deployment Guide

Rent & Build deploys as three parts:

| Part | Default (recommended) | Free alternative |
|---|---|---|
| React frontend (static) | Vercel | Vercel |
| Spring Boot API (Docker) | Railway Hobby | Render free web service |
| MySQL 8 | Railway MySQL | Aiven free MySQL |

**Option A (Railway)** is the default for the public demo. The Hobby plan is $5/month plus usage (expect roughly $8–12/month for this setup), and the API never sleeps, so the first visitor gets a fast response.

**Option B (Render + Aiven)** costs nothing, but Render's free service sleeps when idle. Measured locally with the free instance's limits, the API took about 4.5–5 minutes to start again (see [Option B](#option-b-vercel--render--aiven-free-alternative)). That is too slow for a demo someone opens once, so Option B is documented for development and for anyone who wants a free setup.

You need a GitHub account with this repository, plus accounts on Vercel and Railway (or Render and Aiven for Option B). A Moyasar account is optional and only needed for sandbox payments.

Railway's and Aiven's documentation couldn't be reached while this guide was written, so their console labels below are described as they were known at the time. If a menu name differs, look for the same setting nearby.

---

## Environment variables

| Variable | Where | Example / notes |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | API | `demo` (seeds demo data and enables demo protections) |
| `SPRING_DATASOURCE_URL` | API | Railway: `jdbc:mysql://${{MySQL.MYSQLHOST}}:${{MySQL.MYSQLPORT}}/${{MySQL.MYSQLDATABASE}}`. Aiven: `jdbc:mysql://HOST:PORT/defaultdb?sslMode=REQUIRED` |
| `SPRING_DATASOURCE_USERNAME` | API | Railway: `${{MySQL.MYSQLUSER}}`. Aiven: `avnadmin` |
| `SPRING_DATASOURCE_PASSWORD` | API | Railway: `${{MySQL.MYSQLPASSWORD}}`. Aiven: from the console |
| `JWT_SECRET` | API | at least 32 characters, e.g. `openssl rand -base64 48` |
| `FRONTEND_URL` | API | your Vercel URL, e.g. `https://rent-build.vercel.app` (used for CORS, no trailing slash) |
| `DEMO_MODE` | API | `true` on the public demo |
| `PAYMENT_PROVIDER` | API | `mock` (default) or `moyasar` |
| `MOYASAR_SECRET_KEY` | API | `sk_test_...` (only when `PAYMENT_PROVIDER=moyasar`) |
| `MOYASAR_PUBLISHABLE_KEY` | API | `pk_test_...` |
| `MOYASAR_WEBHOOK_SECRET` | API | any random string; the same value goes in the Moyasar dashboard |
| `JAVA_TOOL_OPTIONS` | API | Railway: `-Xmx384m -XX:+UseSerialGC -Xss512k -XX:+ExitOnOutOfMemoryError` (see step 3 of Option A) |
| `PORT` | API | set by the host automatically; the API listens on `${PORT:8080}` |
| `VITE_API_URL` | Vercel | `https://<your-api-host>/api` |

Secrets only ever go into the hosting dashboards. Never commit them.

---

## Option A: Vercel + Railway (default)

### 1. MySQL on Railway
1. In Railway, create a new project. Add a database with **+ New → Database → MySQL**. The service is named `MySQL` by default; the variable references below use that name.
2. Open the MySQL service's **Variables** tab and check that `MYSQLHOST`, `MYSQLPORT`, `MYSQLDATABASE`, `MYSQLUSER` and `MYSQLPASSWORD` are present.
3. Check the MySQL version in the service's logs or settings. The app is tested on MySQL 8.4 (CI uses Testcontainers with `mysql:8.4`), so an 8.x version is the safe choice.
4. You don't need to create tables: Flyway runs the migrations on the API's first start.

### 2. API service
1. In the same project, choose **+ New → GitHub Repo** and select this repository.
2. In the service's **Settings**, set **Root Directory** to `backend`. Railway finds `backend/Dockerfile` and builds the image from it.

### 3. API variables
In the API service's **Variables** tab, add the following. Railway replaces each `${{...}}` reference with the MySQL service's value, and connects over Railway's private network:
```
SPRING_PROFILES_ACTIVE=demo
SPRING_DATASOURCE_URL=jdbc:mysql://${{MySQL.MYSQLHOST}}:${{MySQL.MYSQLPORT}}/${{MySQL.MYSQLDATABASE}}
SPRING_DATASOURCE_USERNAME=${{MySQL.MYSQLUSER}}
SPRING_DATASOURCE_PASSWORD=${{MySQL.MYSQLPASSWORD}}
JWT_SECRET=<output of: openssl rand -base64 48>
FRONTEND_URL=https://example.com
DEMO_MODE=true
PAYMENT_PROVIDER=mock
JAVA_TOOL_OPTIONS=-Xmx384m -XX:+UseSerialGC -Xss512k -XX:+ExitOnOutOfMemoryError
```
- If you renamed the MySQL service, use its name in the references instead of `MySQL`.
- `FRONTEND_URL` is a placeholder until step 7.
- Don't set `PORT`. Railway sets it, and the API reads it.
- `JAVA_TOOL_OPTIONS` caps the heap at 384 MB. Railway bills by usage: the plan includes $5 of usage, and RAM beyond that costs $10 per GB per month. Without a cap, the JVM sizes its heap from all the memory it can see, so the cap directly limits cost. The cap matches a measured run: under a 512 MB limit, the API peaked at 357 MiB with demo data and 310 warmup requests.

### 4. Networking, health check and sleeping
1. **Settings → Networking → Generate Domain** gives the API a public URL such as `https://rent-build-api.up.railway.app`.
2. **Settings → Deploy → Healthcheck Path**: `/api/actuator/health`. Railway waits for this to return 200 before switching traffic to a new deploy.
3. Make sure **app sleeping (serverless)** is **off** for the API service, so it never has a cold start.

### 5. Deploy and check
1. Deploy. When the logs show `Started RentBuildApplication` and `Demo data seeded`, open `https://<railway-domain>/api/actuator/health`. It should return `{"status":"UP"}`.
2. Swagger UI is at `https://<railway-domain>/api/swagger-ui.html`.

### 6. Set a usage limit
Railway Hobby includes $5 of usage per month and bills the rest by resource use, so set a limit before sharing the demo:
1. In the Railway workspace settings, open **Usage** and set a custom usage limit, for example an email alert at $10 and a hard limit at $15.
2. When the hard limit is reached, Railway stops the project's services. The demo stays offline until you raise the limit or the next billing cycle starts, so set the hard limit above the expected $8–12.
3. Check the usage page after the first week, and adjust the limit to the real numbers.

### 7. Frontend on Vercel, then connect them
1. In Vercel, choose **Add New → Project**, import this repository, and set the **Root Directory** to `frontend`. Vercel detects Vite. `frontend/vercel.json` adds the SPA rewrite and long-lived caching for hashed assets.
2. Add the environment variable `VITE_API_URL=https://<railway-domain>/api`, and deploy. Note the URL (e.g. `https://rent-build.vercel.app`).
3. Back in Railway, set `FRONTEND_URL` to the Vercel URL (no trailing slash). Railway redeploys the API. The API only accepts browser requests from this origin.
4. Open the Vercel URL and log in with a demo account (see the README).

### 8. Payments (optional)
To use Moyasar sandbox payments instead of test mode, follow [Moyasar sandbox payments](#moyasar-sandbox-payments-optional) and set the variables on the Railway API service. The webhook URL is:
```
https://<railway-domain>/api/payments/webhook/moyasar
```

### 9. Auto-deploy and branch protection
- Railway and Vercel both redeploy on every push to `main` once the repository is connected.
- In GitHub, go to **Settings → Branches → Add rule for `main`**. Turn on **Require status checks to pass** and select the `backend`, `frontend` and `e2e` CI jobs. A red build then can't reach `main`, so it can't reach the demo either.

---

## Option B: Vercel + Render + Aiven (free alternative)

### Cold start, measured
Render's free web service sleeps after about 15 minutes without traffic, and the next request waits while the API starts again. Measured locally with the free instance's limits (`docker run --cpus=0.1 --memory=512m`, demo profile, fresh MySQL 8.4):

| | First deploy | Restart with existing data |
|---|---|---|
| Time until health returns `UP` | 277.4 s | 283.0 s |
| Peak memory | 354–357 MiB of 512 MiB | – |

So expect **about 4.5–5 minutes** for the first request after a sleep. Render's own wake-up (routing and starting the container) adds to that, so the real time on Render may differ. Memory fits, with no out-of-memory kills. Lazy initialization was tried and made no difference (see [DECISIONS.md](DECISIONS.md#railway-for-the-public-demo-after-measuring-the-free-tier)).

### 1. Database on Aiven
1. Create a free **MySQL** service in Aiven (any region close to your users).
2. When it is running, open **Overview → Connection information** and note the host, port, user (`avnadmin`), password and database (`defaultdb`).
3. Your JDBC URL is `jdbc:mysql://HOST:PORT/defaultdb?sslMode=REQUIRED`. Aiven requires SSL.
4. You don't need to create tables: Flyway runs the migrations on the API's first start. Aiven enables `sql_require_primary_key`, and every table (including Flyway's history table) has a primary key.

#### If Aiven has powered off the database
Aiven can power off a free service that has been idle for a while (their free-plan docs give the exact rules). The data is kept, but the API can't connect: its logs show `Communications link failure`, and `/api/actuator/health` reports `DOWN`. To bring it back:
1. Open the [Aiven Console](https://console.aiven.io), select your project, then **Services**, and open the MySQL service. Its status shows as powered off.
2. Click **Power on**. With the Aiven CLI, run `avn service update <service-name> --power-on`.
3. Wait until the status is **Running**. This usually takes a few minutes.
4. The host, port and credentials stay the same, so nothing changes on Render. The API's connection pool reconnects by itself on the next request. If health still says `DOWN` after a minute, choose **Manual Deploy → Restart service** in Render.

### 2. API on Render
1. In Render, choose **New → Blueprint** and select this repository. Render reads `render.yaml` and creates the `rent-build-api` Docker web service from `backend/Dockerfile`.
2. Fill in the variables marked *sync: false*:
   - `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` from step 1
   - `FRONTEND_URL`: use `https://example.com` for now; you'll update it in step 4
   - leave the Moyasar variables empty for now
3. `JWT_SECRET` is generated by Render. `PAYMENT_PROVIDER=mock`, `DEMO_MODE=true` and the JVM settings come preset.
4. Deploy. When the logs show `Started RentBuildApplication` and `Demo data seeded`, open `https://rent-build-api.onrender.com/api/actuator/health`. It should return `{"status":"UP"}`. The health check path is set in `render.yaml`.
5. Swagger UI is at `https://rent-build-api.onrender.com/api/swagger-ui.html`.

### 3. Frontend on Vercel
1. Import the repository in Vercel with **Root Directory** `frontend`, as in Option A.
2. Add the environment variable `VITE_API_URL=https://rent-build-api.onrender.com/api`, deploy, and note the URL.

### 4. Connect them
1. In Render, set `FRONTEND_URL` to the Vercel URL (no trailing slash) and redeploy.
2. Open the Vercel URL and log in with a demo account. Expect the first request after a sleep to take several minutes.

Render (`autoDeploy: true`) and Vercel both redeploy on every push to `main`. Branch protection works the same as in Option A.

---

## Moyasar sandbox payments (optional)

1. Create a Moyasar account and open the dashboard in **test mode**.
2. Copy the **test** publishable key (`pk_test_...`) and secret key (`sk_test_...`).
3. In the API service, set:
   ```
   PAYMENT_PROVIDER=moyasar
   MOYASAR_PUBLISHABLE_KEY=pk_test_...
   MOYASAR_SECRET_KEY=sk_test_...
   MOYASAR_WEBHOOK_SECRET=<random string>
   ```
   The API refuses to start in Moyasar mode if either key is missing.
4. In the Moyasar dashboard, go to **Settings → Webhooks** and add:
   - URL: `https://<your-api-host>/api/payments/webhook/moyasar` (on Option A, the Railway domain)
   - Secret token: the same value as `MOYASAR_WEBHOOK_SECRET`
   - Events: `payment_paid` and `payment_failed`
5. Pay for an approved booking with one of the cards from Moyasar's official test-card list: https://docs.moyasar.com/guides/card-payments/test-cards
6. After 3-D Secure, Moyasar redirects to `/payments/callback`. The API then fetches the payment from Moyasar and confirms the booking. The webhook confirms it too if the browser was closed before the redirect.

**Webhooks on the free option (Render).** On Option B, the API sleeps when idle, so a Moyasar webhook can arrive during a cold start and time out before the API is up. In the normal flow this doesn't lose a booking: the renter's browser returns to `/payments/callback`, which calls `POST /api/payments/verify`, and the API fetches the payment from Moyasar and confirms it. The webhook is only a safety net.

The one gap is when the renter closes the tab before the redirect *and* the webhook hits a cold start. Then nothing confirms the payment until a webhook gets through. Check Moyasar's webhook settings for its retry behaviour; it couldn't be verified while writing this guide. To avoid the gap, use Option A (Railway), where the API never sleeps. On Option B, keep the API awake during demos and tests with a free uptime monitor that calls `/api/actuator/health` every 10 minutes.

Never put live keys (`pk_live_...` / `sk_live_...`) on the public demo.

---

## Running the end-to-end test against a deployment

```bash
cd e2e
npm ci
npx playwright install chromium
BASE_URL=https://rent-build.vercel.app API_URL=https://<railway-domain>/api npx playwright test
```

The test creates its own listing, booking and messages each run, so it can be repeated. On the public demo, the nightly reset at 03:00 Riyadh time (`DemoResetJob`) clears this data.

---

## Troubleshooting

| Symptom | Likely cause |
|---|---|
| Browser console shows a CORS error | `FRONTEND_URL` doesn't exactly match the Vercel origin (check `https`, no trailing slash) |
| API exits at start with `JWT_SECRET must be at least 32 bytes long` | Set a longer secret |
| Railway: `Communications link failure` or `Unknown database` | A `${{MySQL...}}` reference doesn't match the MySQL service's name, or the MySQL service isn't running yet |
| Railway: `Public Key Retrieval is not allowed` | MySQL 8's default login needs either SSL or permission to fetch the server's key. Append `?allowPublicKeyRetrieval=true&useSSL=false` to `SPRING_DATASOURCE_URL`. This is fine on Railway's private network, but never use it over the public internet |
| Railway deploy never becomes healthy | Check the healthcheck path is `/api/actuator/health` (with the `/api` prefix), and the logs for startup errors |
| Option B: `Communications link failure` in the API logs | Wrong host or port, the Aiven service is powered off (see above), or `?sslMode=REQUIRED` is missing |
| Option B: first request takes several minutes | Render free service waking from sleep (expected; measured locally at 0.1 CPU: about 4.5–5 minutes to healthy) |
| Payment page says it could not load the payment form | `cdn.moyasar.com` is blocked by a network or browser extension |
