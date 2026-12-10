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
| `User` | `id`, `fullName`, `email` (unique), `passwordHash` (bcrypt), `role` (`CUSTOMER` \| `MERCHANT` \| `ADMIN`), `tenantId`, `tier`, `loyaltyPoints`, `acceptedTermsVersion`, `acceptedPrivacyVersion`, `consentAcceptedAt`, `marketingOptIn`, `savedAddress`, `defaultCardLast4` | User identity, legal consent records, loyalty balance, and RBAC role |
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
| `catalog:all` | `300s` (JSON String) | Cached `GET /api/products` payload; invalidated on new product or checkout |
| `email-notifications` | BullMQ Queue | Dispatches `welcome-email` and `shipment-alert` jobs (`backend/src/worker.ts`) |
| `sales-reports` | BullMQ Queue | Aggregates 24-hour order counts and revenue totals (`backend/src/worker.ts`) |

---

## 4. Android Room Database (`VerveDatabase`, Version 4)

Defined in `/app/src/main/java/com/example/data/local/Entities.kt` and `VerveDaos.kt`:

- **`users`**: Stores salted `PBKDF2WithHmacSHA256` password hashes (`<16-byte hex salt>:<hash>`), role (`CUSTOMER`, `MERCHANT`, `ADMIN`), `tenantId`, `loyaltyPoints`, legal consent timestamps/versions (`acceptedTermsVersion`, `acceptedPrivacyVersion`, `consentAcceptedAt`, `marketingOptIn`), saved shipping address, and saved Stripe card metadata.
- **`tenants`**: Stores each merchant storefront's `subscriptionTier`, `maxSkuSlots`, `maxUnitCapacity`, and `status`.
- **`products`**: Tenant-scoped product catalog (`tenantId`, `stockCount`, pricing, highlights).
- **`cart_items`**: Active shopping bag lines (`productId`, `selectedColor`, `selectedSize`, clamped `quantity`).
- **`orders`**, **`order_timeline`**, **`support_messages`**: Order approval/refund state, payment brand (`Visa`, `MTN MoMo`, etc.), carrier telemetry stages, and concierge messages.
- **`wishlist`**, **`user_activity`**, **`product_reviews`**: Drives `RecommendationEngine` affinity scoring, Recently Viewed history, and saved items.
- **`audit_logs`**: Records `TENANT_PROVISIONED`, `SUBSCRIPTION_UPGRADED`, `LEGAL_CONSENT_ACCEPTED`, `TRANSACTION_APPROVED`, `TRANSACTION_REFUNDED`, `TENANT_SUSPENDED`, and `TENANT_ACTIVATED`.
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
