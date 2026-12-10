# Verve Backend API & Real-Time Socket Reference

- **Base URL (local):** `http://localhost:4000`
- **Content-Type:** `application/json` (except Stripe webhooks which require raw JSON body)
- **Authentication:** Bearer JWT (`Authorization: Bearer <token>`), signed with `JWT_SECRET` (7-day expiry).
- **CORS:** Restricted to origins listed in `ALLOWED_ORIGINS`.

---

## 1. Health Check

### `GET /health`
Public liveness check.

**Response `200 OK`**
```json
{
  "status": "ok",
  "service": "verve-api",
  "timestamp": "2026-12-10T03:50:00.000Z"
}
```

---

## 2. Authentication & Admin Bootstrap

### `POST /api/auth/register`
Registers a new **Customer** or **Merchant** account. Self-registration strictly ignores any client-supplied `role` field and never grants `ADMIN`. If `registerAsMerchant: true`, a `Tenant` storefront on the `STARTER` tier (`5` SKUs / `50` units) plus 2 starter products are provisioned atomically.

**Request Body**
```json
{
  "fullName": "Kai Tanaka",
  "email": "kai@studiok.shop",
  "password": "StrongPassword99!",
  "registerAsMerchant": true,
  "storeName": "Atelier Kai",
  "acceptedTerms": true,
  "acceptedPrivacy": true,
  "marketingOptIn": false
}
```
Validation rules: `fullName` (2–80 chars), `email` (valid email), `password` (min 8 chars), `acceptedTerms` (`true` required), `acceptedPrivacy` (`true` required), `storeName` (3–48 chars, required when `registerAsMerchant` is `true`).

**Response `201 Created`**
```json
{
  "user": {
    "id": "clx...",
    "fullName": "Kai Tanaka",
    "email": "kai@studiok.shop",
    "role": "MERCHANT",
    "tenantId": "clx_tenant...",
    "loyaltyPoints": 250,
    "acceptedTermsVersion": "2026.1",
    "acceptedPrivacyVersion": "2026.1",
    "marketingOptIn": false
  },
  "tenant": {
    "id": "clx_tenant...",
    "storeName": "Atelier Kai",
    "subscriptionTier": "STARTER",
    "maxSkuSlots": 5,
    "maxUnitCapacity": 50
  },
  "token": "<jwt>"
}
```
Errors: `400` validation or missing policy consent error, `409` email already registered.

---

### `POST /api/auth/consent`
**Auth:** Required (`Bearer <token>`).  
Updates the authenticated user's accepted Privacy Policy & Terms version (`2026.1`) and optional marketing opt-in preference, logging a `LEGAL_CONSENT_ACCEPTED` entry in `AuditLog`.

**Request Body**
```json
{
  "acceptedTerms": true,
  "acceptedPrivacy": true,
  "marketingOptIn": true
}
```

---

### `POST /api/auth/login`
Authenticates an existing user and stores the active JWT in Redis (`session:<userId>`).

**Request Body**
```json
{
  "email": "kai@studiok.shop",
  "password": "StrongPassword99!"
}
```

**Response `200 OK`**
```json
{
  "user": {
    "id": "clx...",
    "fullName": "Kai Tanaka",
    "email": "kai@studiok.shop",
    "role": "MERCHANT",
    "tenantId": "clx_tenant..."
  },
  "token": "<jwt>"
}
```
Errors: `400` missing/invalid fields, `401` invalid credentials.

---

### `POST /api/auth/google`
Authenticates or registers a user via a verified Google ID token (`https://oauth2.googleapis.com/tokeninfo`). Validates `email_verified === true`, binds `googleSubjectId` (locking the account and emailing a `FRAUD_ALERT` if mismatched), requires `acceptedTerms` & `acceptedPrivacy` on first sign-up, and issues a 6-digit ownership OTP challenge (`GOOGLE_OWNERSHIP`) on new signups or unrecognized devices.

**Request Body**
```json
{
  "idToken": "<google_id_token>",
  "registerAsMerchant": false,
  "acceptedTerms": true,
  "acceptedPrivacy": true,
  "marketingOptIn": false
}
```
Errors: `400` invalid input / missing consent, `401` invalid Google token, `403` unverified email or Google subject mismatch.

---

### `POST /api/auth/otp/request` & `POST /api/auth/otp/verify`
**Auth:** Required (`Bearer <token>`).  
Issues or verifies a 6-digit salted SHA-256 OTP (`5-minute` TTL, `5` attempts max before 15-minute lockout + `FRAUD_ALERT` email) using `crypto.timingSafeEqual`. Confirms `ownershipVerified = true` and binds `trustedDeviceFingerprint`.

---

### `GET /api/security/emails` & `GET /api/security/alerts` & `POST /api/auth/emergency-lock`
**Auth:** Required (`Bearer <token>`).  
Retrieves custom dispatched Verve HTML/plain-text notifications (`SIGNUP`, `SIGNIN`, `OTP`, `ORDER_CONFIRMATION`, `ORDER_ARRIVAL`, `FRAUD_ALERT`) and active `FraudAlert` records for the authenticated user (or platform-wide for `ADMIN`), or immediately freezes the caller's account and revokes Redis tokens.

---

### `POST /api/admin/users/:userId/unlock`
**Auth:** Required (`ADMIN`). Cleared fraud lockouts, resets failed attempt counters, and records an `ADMIN_UNLOCKED_ACCOUNT` audit entry.

---

### `POST /api/admin/claim`
One-time atomic setup endpoint to create the first `ADMIN` user. Disabled unless `ADMIN_BOOTSTRAP_PASSCODE` is set in environment variables and returns `409` once any `ADMIN` row exists.

**Request Body**
```json
{
  "passcode": "<ADMIN_BOOTSTRAP_PASSCODE>",
  "fullName": "Platform Admin",
  "email": "admin@verve.shop",
  "password": "StrongAdminPassword2026!"
}
```
Validation: `passcode` (min 8 chars, timing-safe verified), `password` (min 10 chars).

**Response `201 Created`**
```json
{
  "id": "clx_admin...",
  "email": "admin@verve.shop",
  "role": "ADMIN"
}
```
Errors: `403` disabled or wrong passcode, `409` admin already claimed.

---

## 3. Catalog & Server-Verified Checkout

### `GET /api/products`
Public catalog list. Reads from Redis cache (`catalog:all`, 5-minute TTL) or queries PostgreSQL.

**Response `200 OK`** — Array of `Product` objects.

---

### `POST /api/orders`
**Auth:** Required (`Bearer <token>`).  
Places an order using **Stripe Card** (`STRIPE_CARD`) or **Mobile Money** (`MOBILE_MONEY`). Totals and discounts are computed exclusively server-side from PostgreSQL `Product.price` values inside an atomic transaction that also checks store `status == ACTIVE` and decrements `stockCount`. All new orders enter `approvalStatus = "PENDING_APPROVAL"`.

**Request Body (Mobile Money Example)**
```json
{
  "items": [
    { "productId": "prod_aura_anc", "quantity": 1 }
  ],
  "shippingAddress": "418 Mercer St, Apt 6B, New York, NY 10013",
  "promoCode": "VERVE15",
  "paymentMethod": "MOBILE_MONEY",
  "mobileMoneyProvider": "MTN_MOMO",
  "mobileMoneyPhoneLast4": "9910"
}
```
Allowed `paymentMethod`: `STRIPE_CARD` | `MOBILE_MONEY`.  
Allowed `currency`: `USD` (default) | `GHS` (Ghanaian Cedis `GH₵`) | `EUR` | `GBP`.  
Allowed `mobileMoneyProvider`: `MTN_MOMO` | `TELECEL_CASH` | `AIRTELTIGO` | `MPESA`.  
Valid `promoCode` values: `VERVE15` (15% off), `WELCOME10` (10% off), `LOYAL10` ($10 off when redeeming 500 loyalty points).

**Response `201 Created`** — Created `Order` record (`orderNumber`, `totalAmount`, `approvalStatus: "PENDING_APPROVAL"`, `trackingCode`).  
Errors: `400` insufficient stock / suspended store / invalid input, `401` unauthenticated.

---

### `POST /api/webhooks/stripe`
**Headers:** `Stripe-Signature: ...` (raw JSON body).  
Verifies webhook signature using `STRIPE_WEBHOOK_SECRET` and handles `payment_intent.succeeded`. Returns `503` if Stripe webhook secret is not configured, `400` on signature mismatch.

---

## 4. Multi-Tenant Merchant Endpoints

### `POST /api/tenants/:tenantId/products`
**Auth:** Required (`Bearer <token>`). Caller must own `tenantId` (`tenant.ownerUserId === user.sub`) or have role `ADMIN`.  
Creates a new SKU if the tenant is `ACTIVE` and within `maxSkuSlots` and `maxUnitCapacity`. Invalidates Redis `catalog:all`.

**Request Body**
```json
{
  "name": "Atelier Studio Monitor",
  "category": "Audio",
  "price": 349.0,
  "stockCount": 12
}
```
**Response `201 Created`** — Created `Product`.  
Errors: `401` unauthenticated, `403` not tenant owner / store suspended / SKU or unit storage quota exceeded, `404` tenant not found.

---

### `POST /api/tenants/:tenantId/subscribe`
**Auth:** Required (`Bearer <token>`). Caller must own `tenantId` or be `ADMIN`.  
Upgrades tenant storage limits to a paid tier.

**Request Body**
```json
{
  "plan": "PRO"
}
```
Allowed `plan` values:
- `PRO` — `25` SKUs / `500` units (`$29/mo`)
- `ENTERPRISE` — `100` SKUs / `5000` units (`$99/mo`)

**Response `200 OK`** — Updated `Tenant` object.  
Errors: `400` invalid plan, `401` unauthenticated, `403` forbidden, `404` store not found.

---

## 5. Platform Admin Endpoints

All endpoints below require `Authorization: Bearer <token>` with `role === "ADMIN"` (returns `401` if unauthenticated, `403` if non-admin).

### `POST /api/admin/transactions/:orderNumber/approve`
Approves a pending transaction, sets `approvalStatus = "APPROVED"`, advances status from `PLACED` to `PACKED`, writes an `AuditLog`, and emits `tracking:update` over Socket.IO.

**Response `200 OK`** — Updated `Order`.  
Errors: `404` order not found, `409` order already refunded.

---

### `POST /api/admin/transactions/:orderNumber/refund`
Atomically issues a refund using an idempotent conditional update (`approvalStatus != "REFUNDED"`), calls `stripe.refunds.create` for Stripe orders when configured, and logs `TRANSACTION_REFUNDED` to `AuditLog`.

**Request Body**
```json
{
  "reason": "Customer requested cancellation"
}
```
**Response `200 OK`** — Refunded `Order`.  
Errors: `400` missing reason, `409` already refunded or not found.

---

### `POST /api/orders/:orderNumber/advance`
Advances fulfillment stage and queues a shipment notification email via BullMQ (`email-notifications`).

**Request Body**
```json
{
  "stage": "IN_TRANSIT",
  "title": "In Transit",
  "location": "Newark Regional Hub, NJ",
  "description": "Departed sorting facility"
}
```
Allowed `stage`: `PACKED` | `IN_TRANSIT` | `OUT_FOR_DELIVERY` | `DELIVERED`.

**Response `200 OK`** — Updated `Order`.

---

### `PATCH /api/admin/tenants/:tenantId/status`
Suspends or reactivates a merchant tenant store and records an `AuditLog`.

**Request Body**
```json
{
  "status": "SUSPENDED"
}
```
Allowed `status`: `ACTIVE` | `SUSPENDED`.

**Response `200 OK`** — Updated `Tenant`.

---

## 6. Real-Time Socket.IO Events

Connect with a valid JWT in the Socket.IO auth handshake:

```ts
import { io } from 'socket.io-client';
const socket = io('http://localhost:4000', {
  auth: { token: '<jwt>' }
});
```

Unauthenticated handshakes are rejected (`Unauthorized: JWT token required`). Room joins and chat messages enforce ownership (`userId`, `tenant.ownerUserId`, or `ADMIN`).

| Direction | Event | Payload | Behavior |
| --- | --- | --- | --- |
| Client -> Server | `join:order` | `"VRV-88412"` | Joins `order:VRV-88412` room if authorized |
| Client -> Server | `support:message` | `{ "orderNumber": "VRV-88412", "message": "Update address" }` | Saves message (`AGENT` if admin else `USER`) and broadcasts to room |
| Server -> Client | `tracking:update` | `{ "orderNumber": "...", "stage": "...", "title": "...", "location": "..." }` | Live shipment or approval state change |
| Server -> Client | `support:message` | Saved `SupportMessage` record | Live concierge chat message |
