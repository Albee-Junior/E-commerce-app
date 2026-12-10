# Verve — Multi-Tenant E-Commerce Platform

Verve is a multi-tenant e-commerce system built with an **Android Jetpack Compose** client (`/app`), a **Node.js + Express + Prisma + PostgreSQL + Redis + Socket.IO + BullMQ** backend (`/backend`), and a **React Native** client export (`/react-native-export`).

---

## Documentation Index

- **[API Reference](./docs/API.md)** — REST endpoints, JWT & RBAC headers, Mobile Money & Stripe payloads, Admin approval/refund endpoints, and Socket.IO events.
- **[Database & Caching Architecture](./docs/DATABASE.md)** — PostgreSQL/Prisma models, Android Room v3 schema, Redis keys, storage tier quotas, and automated backups.

---

## 1. Prerequisites for Local Execution

Install the following tools before running everything locally:

| Component | Required Tools / Versions |
| --- | --- |
| **Android App** | JDK 17+, Android SDK (`compileSdk 36`, `minSdk 24`), Gradle Wrapper (`./gradlew`) |
| **Backend API & Worker** | Node.js 20+ and npm 10+ **or** Docker Desktop / Docker Compose v2 |
| **Databases (if not using Docker)** | PostgreSQL 16+ and Redis 7+ |
| **Optional (Stripe Webhooks)** | Stripe CLI (`stripe listen --forward-to localhost:4000/api/webhooks/stripe`) |

---

## 2. Environment Variables, API Keys & Passwords

### A. Android App (`/.env` or AI Studio Secrets Panel)

The Android project reads secrets via the **Secrets Gradle Plugin** into `BuildConfig` using `/.env` (template in `/.env.example`).

| Variable | Required? | Purpose | Example / Default |
| --- | --- | --- | --- |
| `STRIPE_PUBLISHABLE_KEY` | Yes (for card checkout) | Client-side Stripe PaymentIntent tokenization (`BuildConfig.STRIPE_PUBLISHABLE_KEY`). | `pk_test_...` (sandbox default in `.env.example`) |
| `GEMINI_API_KEY` | No (unused) | Left commented in `/.env.example` so APK builds do not require Gemini credentials. | Leave commented out |

> **AI Studio Note:** Configure `STRIPE_PUBLISHABLE_KEY` in the **Secrets panel** in AI Studio (or create `/.env` locally by copying `/.env.example` — do **not** use `local.properties`).

---

### B. Backend Service (`/backend/.env`)

Copy `/backend/.env.example` to `/backend/.env` before starting the backend:

```bash
cp backend/.env.example backend/.env
```

| Variable | Required? | Purpose | How to Generate / Value |
| --- | --- | --- | --- |
| `PORT` | Optional | HTTP + Socket.IO server port. | `4000` (default) |
| `DATABASE_URL` | **Yes** | PostgreSQL connection string for Prisma. | `postgresql://verve:YOUR_DB_PASS@localhost:5432/verve` |
| `REDIS_URL` | **Yes** | Redis connection string for sessions, catalog cache, and BullMQ. | `redis://localhost:6379` |
| `POSTGRES_PASSWORD` | Docker only | Password used by `docker-compose.yml` for `postgres`, `api`, `worker`, and `db-backup`. | Any strong password (defaults to `verve_secure_pw` in Compose) |
| `JWT_SECRET` | **Recommended** | Signs/verifies 7-day JWTs. If omitted, an ephemeral random 256-bit key is generated on startup (tokens invalidate on restart). | `openssl rand -hex 32` |
| `ALLOWED_ORIGINS` | **Recommended** | Comma-separated CORS allowlist for browser & Socket.IO origins. | `http://localhost:3000,http://localhost:8081` |
| `STRIPE_SECRET_KEY` | Yes (live/test Stripe) | Server-side Stripe `PaymentIntent` and refund creation. If unset, card checkout simulates `pi_*` IDs without calling Stripe API. | `sk_test_...` from Stripe Dashboard |
| `STRIPE_WEBHOOK_SECRET` | Yes (for webhooks) | Verifies `Stripe-Signature` on `POST /api/webhooks/stripe` (`503` if unset). | `whsec_...` from Stripe Dashboard or `stripe listen` |
| `MOMO_API_KEY` | Production MoMo only | API credential for external Mobile Money gateway integration. | Provider sandbox/live key |
| `ADMIN_BOOTSTRAP_PASSCODE` | First-run Admin only | One-time passcode enabling `POST /api/admin/claim` when zero `ADMIN` users exist in PostgreSQL (`403` if unset). | `openssl rand -base64 24` |

---

### C. Pre-Seeded Android Demo Accounts & Passwords

When the Android app starts locally (`VerveRepository.ensureSeeded()`), three role-isolated demo accounts are pre-populated in Room (also accessible via 1-tap chips on the **Sign In** screen):

| Role | Email | Password | Store / Capabilities |
| --- | --- | --- | --- |
| **Customer** | `alex.morgan@verve.shop` | `Verve2026!` | Shop catalog, Stripe & Mobile Money checkout, Wishlist, Order Tracking |
| **Merchant** | `merchant@verve.shop` | `Merchant2026!` | Owns **Studio Kuro** (`STARTER` plan: 5 SKUs / 50 units, 2 pre-seeded SKUs), inventory management, storage subscriptions |
| **Platform Admin** | `admin@verve.shop` | `VerveAdmin2026!` | Full access to **Platform Admin Console** (approve `PENDING_APPROVAL` payments, issue refunds, suspend/reactivate stores, view audit logs) |

Pre-seeded orders in Android Room:
- `VRV-88412` — Stripe (`APPROVED`, `IN_TRANSIT`)
- `VRV-88509` — MTN MoMo (`PENDING_APPROVAL`, `PLACED`) — ready for Admin approval testing.

Quick promo codes valid in Checkout: `VERVE15` (15% off), `WELCOME10` (10% off).

---

## 3. How to Execute the Code Locally

### Option 1: Android App & Tests

1. **Build Debug APK**
   ```bash
   ./gradlew :app:assembleDebug
   ```
   Output APK: `app/build/outputs/apk/debug/app-debug.apk`.

2. **Install onto an Emulator or Connected Device**
   ```bash
   ./gradlew :app:installDebug
   ```

3. **Run Unit + Robolectric Security & UI Tests**
   ```bash
   ./gradlew :app:testDebugUnitTest
   ```
   Includes:
   - `VerveEngineRobolectricTest` — recommendation engine, Stripe/MoMo validation, multi-tenant quota & storage upgrades, plus 6 exploit-prevention PoC tests (RBAC enforcement, cross-tenant IDOR prevention, double-refund idempotency, negative quantity & promo tampering defense, WebSocket JSON injection & TLS checks).
   - `VerveUiNavigationTest` — Jetpack Compose navigation, dark/light mode toggle, Wishlist, and Merchant Dashboard navigation.

---

### Option 2: Backend Full Stack via Docker Compose (Recommended)

Starts **PostgreSQL 16**, **Redis 7**, **Express + Socket.IO API** (`:4000`), **BullMQ Worker**, and **daily automated `pg_dump` backups**:

```bash
cd backend
cp .env.example .env
# Edit .env and set JWT_SECRET, POSTGRES_PASSWORD, STRIPE_SECRET_KEY, etc.

docker compose up --build -d
```

Apply the Prisma schema to PostgreSQL inside the running container:

```bash
docker compose exec api npx prisma migrate deploy
# Or for initial local prototyping without migration history:
docker compose exec api npx prisma db push
```

Verify the server is healthy:

```bash
curl http://localhost:4000/health
```

Claim the initial Platform Admin account (only works if `ADMIN_BOOTSTRAP_PASSCODE` is set in `backend/.env` and no admin exists yet):

```bash
curl -X POST http://localhost:4000/api/admin/claim \
  -H "Content-Type: application/json" \
  -d '{
    "passcode": "YOUR_ADMIN_BOOTSTRAP_PASSCODE",
    "fullName": "Platform Admin",
    "email": "admin@verve.shop",
    "password": "StrongAdminPassword2026!"
  }'
```

---

### Option 3: Backend Standalone (Node.js without Docker)

Ensure PostgreSQL and Redis are running locally, then:

```bash
cd backend
cp .env.example .env
npm install
npx prisma generate
npx prisma db push
```

Run the API server (terminal 1) and BullMQ worker (terminal 2):

```bash
# Terminal 1 — API + Socket.IO on http://localhost:4000
npm run dev

# Terminal 2 — Email & sales report background worker
npm run worker
```

Run backend API & RBAC Jest tests:

```bash
cd backend
npm test
```

---

### Option 4: React Native Export

Located in `/react-native-export/` (`AppNavigator.tsx`, screens, and Stripe/Socket.IO dependencies):

```bash
cd react-native-export
npm install
npx react-native run-android   # or npx react-native run-ios
```

---

### Option 5: Mobile-First React.js + Tailwind CSS Web App

Located in `/web/` (Vite + React 18 + TypeScript + Tailwind CSS with Obsidian Dark & Alabaster Light themes, multi-tenant storefront filtering, Stripe & Mobile Money checkout, Loyalty Points, Digital Receipts, Merchant Dashboard, Admin Console, and Privacy Policy & Terms consent):

```bash
cd web
npm install
npm run dev       # Starts web storefront on http://localhost:3000
npm run build     # Type-checks and builds production bundle into web/dist/
npm test          # Runs Vitest commerce & security engine tests
```

