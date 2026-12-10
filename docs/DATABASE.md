# Verve Database, Caching & Backup Architecture

Verve uses three coordinated data stores:
1. **PostgreSQL 16 (via Prisma ORM)** — Authoritative backend store for multi-tenant storefronts, users, inventory, orders, and audit logs (`/backend/prisma/schema.prisma`).
2. **Redis 7** — Active JWT sessions, catalog caching, and BullMQ background job queues.
3. **Android Room (`verve.db`, schema v4)** + **DataStore** — Offline-first local persistence on Android (`/app/src/main/java/com/example/data/local/`).

---

## 1. Backend PostgreSQL Schema (Prisma)

### Entity Relationships
- **User 1 ── \* Tenant** (`ownedTenants`): A `MERCHANT` owns a tenant store (`Tenant.ownerUserId -> User.id`).
- **Tenant 1 ── \* Product** (`products`): Every SKU belongs to a tenant store (`Product.tenantId -> Tenant.id`).
- **User 1 ── \* Order** & **Tenant 1 ── \* Order**: Orders track both the buyer (`userId`) and store (`tenantId`).
- **Order 1 ── \* OrderEvent** & **Order 1 ── \* SupportMessage**: Shipment timeline milestones and concierge chat history.
- **AuditLog**: Immutable trail of admin approvals, refunds, tenant suspensions, and storage upgrades.

### Tables & Key Columns

| Model / Table | Key Columns | Purpose |
| --- | --- | --- |
| `User` | `id`, `fullName`, `email` (unique), `passwordHash` (bcrypt), `role` (`CUSTOMER` \| `MERCHANT` \| `ADMIN`), `tenantId`, `authProvider`, `googleSubjectId` (unique), `emailVerified`, `ownershipVerified`, `trustedDeviceFingerprint`, `failedLoginAttempts`, `lockedUntil`, `fraudRiskScore`, `accountLocked`, `tokenVersion` | Identity, Google OAuth binding, ownership verification, brute-force/fraud locks, consent & RBAC |
| `OtpChallenge` | `id`, `userId`, `email`, `purpose`, `salt`, `codeHash`, `expiresAt`, `attempts`, `verified` | Expiring salted SHA-256 6-digit ownership verification challenges |
| `EmailDispatch` | `id`, `userId`, `recipientEmail`, `eventType` (`SIGNUP` \| `SIGNIN` \| `OTP` \| `ORDER_CONFIRMATION` \| `ORDER_ARRIVAL` \| `FRAUD_ALERT`), `subject`, `bodyPlain`, `bodyHtml`, `deliveryStatus` | Branded escaped HTML + text custom email audit & delivery log |
| `FraudAlert` | `id`, `userId`, `email`, `eventType`, `severity`, `riskScore`, `description`, `deviceFingerprint`, `resolved` | Security alerts & automated fraud lock timeline |
| `Tenant` | `id`, `ownerUserId`, `storeName`, `slug` (unique), `subscriptionTier` (`STARTER` \| `PRO` \| `ENTERPRISE`), `maxSkuSlots`, `maxUnitCapacity`, `monthlyFeeUsd`, `status` (`ACTIVE` \| `SUSPENDED`) | Multi-tenant store workspace & storage limits |
| `Product` | `id`, `tenantId`, `name`, `brand`, `category`, `price`, `originalPrice`, `rating`, `stockCount`, `tags[]` | Tenant-scoped catalog inventory |
| `Order` | `id`, `orderNumber` (unique), `userId`, `tenantId`, `totalAmount`, `status`, `approvalStatus` (`PENDING_APPROVAL` \| `APPROVED` \| `REFUNDED`), `approvedByAdminId`, `refundReason`, `refundedAt`, `paymentMethod` (`STRIPE_CARD` \| `MOBILE_MONEY`), `paymentBrand`, `paymentLast4`, `trackingCode`, `stripePaymentIntentId` (unique), `shippingAddress` | Order ledger, payment audit, approval & refund state |
| `OrderEvent` | `id`, `orderId`, `stage`, `title`, `location`, `description`, `createdAt` | Shipment tracking milestones |
| `SupportMessage` | `id`, `orderId`, `sender` (`USER` \| `AGENT` \| `SYSTEM`), `message`, `createdAt` | Per-order live support messages |
| `AuditLog` | `id`, `actorUserId`, `action`, `targetId`, `details`, `createdAt` | Security & admin governance log |
| `PasswordResetToken` | `id`, `userId`, `codeHash`, `expiresAt`, `used` | Expiring password reset codes |

---

## 2. Storage Subscription Tiers

| Tier | Monthly Fee | Max SKU Slots | Max Total Units | Initial Provisioning |
| --- | --- | --- | --- | --- |
| `STARTER` | `$0` | `5` | `50` | Auto-provisioned on Merchant signup with 2 starter SKUs |
| `PRO` | `$29` | `25` | `500` | Unlocked via Stripe or Mobile Money subscription |
| `ENTERPRISE` | `$99` | `100` | `5,000` | Unlocked via Stripe or Mobile Money subscription |

---

## 3. Redis Keys & BullMQ Queues

| Key / Queue | TTL / Type | Purpose |
| --- | --- | --- |
| `session:<userId>` | `7 days` (String) | Active JWT session token per logged-in user |
| `revoked:<userId>` | `24h–7d` (String) | Immediate session revocation flag on emergency freeze / fraud lock |
| `rl:<bucket>:<ip>` | `60s` (Counter) | Sliding rate-limit counters on login, Google OAuth, OTP, and checkout |
| `catalog:all` | `300s` (JSON String) | Cached `GET /api/products` payload; invalidated on new product or checkout |
| `email-notifications` | BullMQ Queue | Dispatches custom Verve HTML/plain emails across all 6 lifecycle & security events (`backend/src/worker.ts`) |
| `sales-reports` | BullMQ Queue | Aggregates 24-hour order counts and revenue totals (`backend/src/worker.ts`) |

---

## 4. Android Room Database (`VerveDatabase`, Version 5) & Cloud Firestore

Defined in `/app/src/main/java/com/example/data/local/Entities.kt` and `/firestore.rules`:

- **`users`**: Stores `PBKDF2WithHmacSHA256` (`120,000` iterations, `pbkdf2$120000$<salt>$<hash>`) password hashes, `googleSubjectId`, `emailVerified`, `ownershipVerified`, `trustedDeviceFingerprint`, `failedLoginAttempts`, `lockedUntil`, `fraudRiskScore`, `accountLocked`, legal consent timestamps, and loyalty balance.
- **`email_outbox`**, **`otp_challenges`**, **`security_events`**: Persists custom HTML/plain emails (`SIGNUP`, `SIGNIN`, `OTP`, `ORDER_CONFIRMATION`, `ORDER_ARRIVAL`, `FRAUD_ALERT`), `SecureRandom` salted OTP verification state, and fraud alerts.
- **`tenants`**, **`products`**, **`cart_items`**, **`orders`**, **`order_timeline`**, **`support_messages`**, **`wishlist`**, **`user_activity`**, **`product_reviews`**, **`audit_logs`**: Multi-tenant storefront, checkout, telemetry, and governance records.
- **Cloud Firestore (`ai-studio-android-verve-d82fa219-d300-4d77-ac3f-324aedb3a7ca`)**: Zero-trust `/users/{userId}` and subcollections (`security_events`, `email_outbox`) gated behind Firebase Authentication + Google Sign-In (`CredentialManager`).
- **DataStore (`PreferencesManager`)**: Persists `loggedInUserId`, `themeMode` (`DARK` / `LIGHT` / `SYSTEM`), push alert flags, personalized recommendations opt-in, biometric toggle, and currency (`USD`, `GHS`, `EUR`, `GBP`).

---

## 5. Automated Backups & Manual Restore (PostgreSQL)

`backend/docker-compose.yml` runs a dedicated `db-backup` container executing `/backend/scripts/backup-db.sh` every 24 hours:
- Dumps `verve` database with `pg_dump` + `gzip` to `/backend/backups/verve_<YYYYMMDD_HHMMSS>.sql.gz`.
- Automatically prunes backups older than 14 days.

### Run a Manual Backup
```bash
cd backend
docker compose exec db-backup /usr/local/bin/backup-db.sh
```

### Restore from a Backup Archive
```bash
cd backend
gunzip -c backups/verve_YYYYMMDD_HHMMSS.sql.gz | docker compose exec -T postgres psql -U verve -d verve
```
