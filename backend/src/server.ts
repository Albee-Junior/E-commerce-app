import crypto from 'crypto';
import http from 'http';
import express, { NextFunction, Request, Response } from 'express';
import cors from 'cors';
import helmet from 'helmet';
import Stripe from 'stripe';
import Redis from 'ioredis';
import bcrypt from 'bcryptjs';
import jwt from 'jsonwebtoken';
import { z } from 'zod';
import { Server as SocketIOServer } from 'socket.io';
import { PrismaClient } from '@prisma/client';
import { Queue } from 'bullmq';

export const prisma = new PrismaClient();
export const redis = new Redis(process.env.REDIS_URL || 'redis://localhost:6379', {
  lazyConnect: true,
  maxRetriesPerRequest: null
});

const stripeKey = process.env.STRIPE_SECRET_KEY || '';
const stripe = stripeKey ? new Stripe(stripeKey) : null;
const emailQueue = new Queue('email-notifications', { connection: redis });

// Ephemeral random secret fallback ensures no static secret is ever hardcoded
const JWT_SECRET = process.env.JWT_SECRET || crypto.randomBytes(32).toString('hex');

const ALLOWED_ORIGINS = (process.env.ALLOWED_ORIGINS || 'http://localhost:3000,http://localhost:8081')
  .split(',')
  .map((s) => s.trim())
  .filter(Boolean);

const STORAGE_PLANS = {
  STARTER: { maxSkus: 5, maxUnits: 50, monthlyFeeUsd: 0 },
  PRO: { maxSkus: 25, maxUnits: 500, monthlyFeeUsd: 29 },
  ENTERPRISE: { maxSkus: 100, maxUnits: 5000, monthlyFeeUsd: 99 }
} as const;

export const app = express();
const server = http.createServer(app);
export const io = new SocketIOServer(server, {
  cors: {
    origin: ALLOWED_ORIGINS,
    credentials: true
  }
});

app.use(helmet());
app.use(
  cors({
    origin: (origin, callback) => {
      if (!origin || ALLOWED_ORIGINS.includes(origin)) {
        callback(null, true);
      } else {
        callback(new Error('Origin not allowed by CORS'));
      }
    },
    credentials: true
  })
);

interface AuthPayload {
  sub: string;
  email: string;
  role: 'CUSTOMER' | 'MERCHANT' | 'ADMIN';
  tenantId: string | null;
}

interface AuthenticatedRequest extends Request {
  user?: AuthPayload;
}

function requireAuth(req: AuthenticatedRequest, res: Response, next: NextFunction) {
  const authHeader = req.headers.authorization;
  if (!authHeader || !authHeader.startsWith('Bearer ')) {
    return res.status(401).json({ error: 'Authentication token required' });
  }
  const token = authHeader.slice('Bearer '.length).trim();
  try {
    const decoded = jwt.verify(token, JWT_SECRET) as AuthPayload;
    req.user = decoded;
    return next();
  } catch {
    return res.status(401).json({ error: 'Invalid or expired authentication token' });
  }
}

function requireRole(role: AuthPayload['role']) {
  return (req: AuthenticatedRequest, res: Response, next: NextFunction) => {
    if (!req.user) {
      return res.status(401).json({ error: 'Authentication required' });
    }
    if (req.user.role !== role) {
      return res.status(403).json({ error: `Forbidden: ${role} privileges required` });
    }
    return next();
  };
}

// Stripe webhook requires raw body verification and configured secret
app.post('/api/webhooks/stripe', express.raw({ type: 'application/json' }), async (req, res) => {
  const webhookSecret = process.env.STRIPE_WEBHOOK_SECRET;
  const sig = req.headers['stripe-signature'] as string | undefined;
  if (!stripe || !webhookSecret || !sig) {
    return res.status(503).json({ error: 'Stripe webhook verification not configured' });
  }
  try {
    const event = stripe.webhooks.constructEvent(req.body, sig, webhookSecret);
    if (event.type === 'payment_intent.succeeded') {
      const intent = event.data.object as Stripe.PaymentIntent;
      await prisma.order.updateMany({
        where: { stripePaymentIntentId: intent.id, approvalStatus: 'PENDING_APPROVAL' },
        data: { status: 'PLACED' }
      });
    }
    return res.json({ received: true });
  } catch (err: unknown) {
    const msg = err instanceof Error ? err.message : 'Invalid signature';
    return res.status(400).send(`Webhook Error: ${msg}`);
  }
});

app.use(express.json({ limit: '256kb' }));

app.get('/health', (_req, res) => {
  res.json({ status: 'ok', service: 'verve-api', timestamp: new Date().toISOString() });
});

const registerSchema = z.object({
  fullName: z.string().trim().min(2).max(80),
  email: z.string().trim().email().max(120),
  password: z.string().min(8).max(128),
  registerAsMerchant: z.boolean().optional().default(false),
  storeName: z.string().trim().min(3).max(48).optional(),
  acceptedTerms: z.literal(true),
  acceptedPrivacy: z.literal(true),
  marketingOptIn: z.boolean().optional().default(false)
});

const LEGAL_POLICY_VERSION = '2026.1';

app.post('/api/auth/register', async (req, res) => {
  const parsed = registerSchema.safeParse(req.body);
  if (!parsed.success) {
    return res.status(400).json({
      error: 'Invalid registration input or Privacy Policy & Terms acceptance missing',
      issues: parsed.error.issues
    });
  }
  const { fullName, email, password, registerAsMerchant, storeName, marketingOptIn } = parsed.data;
  if (registerAsMerchant && !storeName) {
    return res.status(400).json({ error: 'storeName is required for merchant registration' });
  }

  const normalizedEmail = email.toLowerCase();
  const existing = await prisma.user.findUnique({ where: { email: normalizedEmail } });
  if (existing) {
    return res.status(409).json({ error: 'Email already registered' });
  }

  const passwordHash = await bcrypt.hash(password, 12);
  const acceptedAt = new Date();

  // Self-registration NEVER accepts a role from request body; only CUSTOMER or MERCHANT
  const created = await prisma.$transaction(async (tx) => {
    const user = await tx.user.create({
      data: {
        fullName,
        email: normalizedEmail,
        passwordHash,
        role: registerAsMerchant ? 'MERCHANT' : 'CUSTOMER',
        tier: registerAsMerchant ? 'STARTER STORE' : 'VERVE MEMBER',
        loyaltyPoints: 250,
        acceptedTermsVersion: LEGAL_POLICY_VERSION,
        acceptedPrivacyVersion: LEGAL_POLICY_VERSION,
        consentAcceptedAt: acceptedAt,
        marketingOptIn
      }
    });

    await tx.auditLog.create({
      data: {
        actorUserId: user.id,
        action: 'LEGAL_CONSENT_ACCEPTED',
        targetId: user.id,
        details: `Accepted Privacy & Terms v${LEGAL_POLICY_VERSION} at signup (marketingOptIn=${marketingOptIn})`
      }
    });

    if (!registerAsMerchant || !storeName) {
      return { user, tenant: null };
    }

    const slugBase = storeName.toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '') || 'store';
    const tenant = await tx.tenant.create({
      data: {
        ownerUserId: user.id,
        storeName,
        slug: `${slugBase}-${crypto.randomBytes(3).toString('hex')}`,
        subscriptionTier: 'STARTER',
        maxSkuSlots: STORAGE_PLANS.STARTER.maxSkus,
        maxUnitCapacity: STORAGE_PLANS.STARTER.maxUnits,
        monthlyFeeUsd: 0
      }
    });

    const updatedUser = await tx.user.update({
      where: { id: user.id },
      data: { tenantId: tenant.id }
    });

    await tx.product.createMany({
      data: [
        {
          tenantId: tenant.id,
          name: `${storeName} Desk Hub`,
          brand: storeName,
          category: 'Home Tech',
          price: 129.0,
          stockCount: 10,
          tags: ['starter', 'desk']
        },
        {
          tenantId: tenant.id,
          name: `${storeName} Edition Earphones`,
          brand: storeName,
          category: 'Audio',
          price: 165.0,
          stockCount: 8,
          tags: ['starter', 'audio']
        }
      ]
    });

    return { user: updatedUser, tenant };
  });

  const payload: AuthPayload = {
    sub: created.user.id,
    email: created.user.email,
    role: created.user.role as AuthPayload['role'],
    tenantId: created.user.tenantId
  };
  const token = jwt.sign(payload, JWT_SECRET, { expiresIn: '7d' });
  await redis.set(`session:${created.user.id}`, token, 'EX', 60 * 60 * 24 * 7);
  await emailQueue.add('welcome-email', { email: created.user.email, fullName: created.user.fullName });
  return res.status(201).json({
    user: {
      id: created.user.id,
      fullName: created.user.fullName,
      email: created.user.email,
      role: created.user.role,
      tenantId: created.user.tenantId,
      loyaltyPoints: created.user.loyaltyPoints,
      acceptedTermsVersion: created.user.acceptedTermsVersion,
      acceptedPrivacyVersion: created.user.acceptedPrivacyVersion,
      consentAcceptedAt: created.user.consentAcceptedAt,
      marketingOptIn: created.user.marketingOptIn
    },
    tenant: created.tenant,
    token
  });
});

app.post('/api/auth/consent', requireAuth, async (req: AuthenticatedRequest, res) => {
  const schema = z.object({
    acceptedTerms: z.literal(true),
    acceptedPrivacy: z.literal(true),
    marketingOptIn: z.boolean().optional().default(false)
  });
  const parsed = schema.safeParse(req.body);
  if (!parsed.success) {
    return res.status(400).json({ error: 'Must accept current Privacy Policy and Terms of Service' });
  }
  const updated = await prisma.user.update({
    where: { id: req.user!.sub },
    data: {
      acceptedTermsVersion: LEGAL_POLICY_VERSION,
      acceptedPrivacyVersion: LEGAL_POLICY_VERSION,
      consentAcceptedAt: new Date(),
      marketingOptIn: parsed.data.marketingOptIn
    }
  });
  await prisma.auditLog.create({
    data: {
      actorUserId: updated.id,
      action: 'LEGAL_CONSENT_ACCEPTED',
      targetId: updated.id,
      details: `Updated consent v${LEGAL_POLICY_VERSION} (marketingOptIn=${parsed.data.marketingOptIn})`
    }
  });
  return res.json({
    acceptedTermsVersion: updated.acceptedTermsVersion,
    acceptedPrivacyVersion: updated.acceptedPrivacyVersion,
    consentAcceptedAt: updated.consentAcceptedAt,
    marketingOptIn: updated.marketingOptIn
  });
});

app.post('/api/auth/login', async (req, res) => {
  const schema = z.object({ email: z.string().email(), password: z.string().min(1) });
  const parsed = schema.safeParse(req.body);
  if (!parsed.success) {
    return res.status(400).json({ error: 'Email and password required' });
  }
  const user = await prisma.user.findUnique({ where: { email: parsed.data.email.toLowerCase() } });
  if (!user || !(await bcrypt.compare(parsed.data.password, user.passwordHash))) {
    return res.status(401).json({ error: 'Invalid credentials' });
  }
  const payload: AuthPayload = {
    sub: user.id,
    email: user.email,
    role: user.role as AuthPayload['role'],
    tenantId: user.tenantId
  };
  const token = jwt.sign(payload, JWT_SECRET, { expiresIn: '7d' });
  await redis.set(`session:${user.id}`, token, 'EX', 60 * 60 * 24 * 7);
  return res.json({
    user: {
      id: user.id,
      fullName: user.fullName,
      email: user.email,
      role: user.role,
      tenantId: user.tenantId,
      loyaltyPoints: user.loyaltyPoints
    },
    token
  });
});

// First-run atomic admin bootstrap when ADMIN_BOOTSTRAP_PASSCODE is configured and no admin exists
app.post('/api/admin/claim', async (req, res) => {
  const configuredPasscode = process.env.ADMIN_BOOTSTRAP_PASSCODE || '';
  if (!configuredPasscode) {
    return res.status(403).json({ error: 'Admin bootstrap is disabled on this environment' });
  }
  const schema = z.object({
    passcode: z.string().min(8),
    fullName: z.string().trim().min(2),
    email: z.string().email(),
    password: z.string().min(10)
  });
  const parsed = schema.safeParse(req.body);
  if (!parsed.success) {
    return res.status(400).json({ error: 'Invalid admin setup payload' });
  }
  const suppliedBuf = Buffer.from(parsed.data.passcode);
  const expectedBuf = Buffer.from(configuredPasscode);
  if (suppliedBuf.length !== expectedBuf.length || !crypto.timingSafeEqual(suppliedBuf, expectedBuf)) {
    return res.status(403).json({ error: 'Invalid bootstrap passcode' });
  }

  const admin = await prisma.$transaction(async (tx) => {
    const adminCount = await tx.user.count({ where: { role: 'ADMIN' } });
    if (adminCount > 0) {
      return null;
    }
    const passwordHash = await bcrypt.hash(parsed.data.password, 12);
    return tx.user.create({
      data: {
        fullName: parsed.data.fullName,
        email: parsed.data.email.toLowerCase(),
        passwordHash,
        role: 'ADMIN',
        tier: 'PLATFORM ADMIN'
      }
    });
  });

  if (!admin) {
    return res.status(409).json({ error: 'Platform admin already claimed' });
  }
  return res.status(201).json({ id: admin.id, email: admin.email, role: admin.role });
});

app.get('/api/products', async (_req, res) => {
  const cached = await redis.get('catalog:all');
  if (cached) return res.json(JSON.parse(cached));
  const products = await prisma.product.findMany();
  await redis.set('catalog:all', JSON.stringify(products), 'EX', 300);
  return res.json(products);
});

// Server-computed order total from database product prices (eliminates client-side price tampering)
const orderCheckoutSchema = z.object({
  items: z
    .array(
      z.object({
        productId: z.string().min(1),
        quantity: z.number().int().min(1).max(50)
      })
    )
    .min(1),
  shippingAddress: z.string().trim().min(6).max(240),
  promoCode: z.string().trim().optional().default(''),
  currency: z.enum(['USD', 'GHS', 'EUR', 'GBP']).optional().default('USD'),
  paymentMethod: z.enum(['STRIPE_CARD', 'MOBILE_MONEY']),
  mobileMoneyProvider: z.enum(['MTN_MOMO', 'TELECEL_CASH', 'AIRTELTIGO', 'MPESA']).optional(),
  mobileMoneyPhoneLast4: z.string().regex(/^\d{4}$/).optional()
});

app.post('/api/orders', requireAuth, async (req: AuthenticatedRequest, res) => {
  const parsed = orderCheckoutSchema.safeParse(req.body);
  if (!parsed.success) {
    return res.status(400).json({ error: 'Invalid order payload', issues: parsed.error.issues });
  }
  const { items, shippingAddress, promoCode, currency, paymentMethod, mobileMoneyProvider, mobileMoneyPhoneLast4 } = parsed.data;
  if (paymentMethod === 'MOBILE_MONEY' && (!mobileMoneyProvider || !mobileMoneyPhoneLast4)) {
    return res.status(400).json({ error: 'Mobile Money provider and last 4 digits required' });
  }

  try {
    const order = await prisma.$transaction(async (tx) => {
      const productIds = items.map((i) => i.productId);
      const dbProducts = await tx.product.findMany({
        where: { id: { in: productIds } },
        include: { tenant: true }
      });
      const prodMap = new Map(dbProducts.map((p) => [p.id, p]));

      let subtotal = 0;
      for (const item of items) {
        const prod = prodMap.get(item.productId);
        if (!prod) throw new Error(`Product ${item.productId} not found`);
        if (prod.tenant.status !== 'ACTIVE') throw new Error(`Store ${prod.tenant.storeName} is suspended`);
        if (prod.stockCount < item.quantity) throw new Error(`Insufficient stock for ${prod.name}`);
        subtotal += prod.price * item.quantity;

        await tx.product.update({
          where: { id: prod.id },
          data: { stockCount: { decrement: item.quantity } }
        });
      }

      const normalizedPromo = promoCode.toUpperCase();
      let flatDiscount = 0;
      if (normalizedPromo === 'LOYAL10') {
        const redeemed = await tx.user.updateMany({
          where: { id: req.user!.sub, loyaltyPoints: { gte: 500 } },
          data: { loyaltyPoints: { decrement: 500 } }
        });
        if (redeemed.count === 0) {
          throw new Error('At least 500 loyalty points are required to redeem LOYAL10');
        }
        flatDiscount = 10;
      }

      const discountRate = normalizedPromo === 'VERVE15' ? 0.15 : normalizedPromo === 'WELCOME10' ? 0.1 : 0;
      const totalAmount = Math.max(1, Number((subtotal * (1 - discountRate) - flatDiscount).toFixed(2)));
      const primaryTenantId = dbProducts[0].tenantId;
      const orderNumber = `VRV-${crypto.randomInt(10000, 99999)}`;

      let paymentIntentId = `momo_${crypto.randomBytes(8).toString('hex')}`;
      if (paymentMethod === 'STRIPE_CARD' && stripe) {
        const rate = currency === 'GHS' ? 15.5 : currency === 'EUR' ? 0.92 : currency === 'GBP' ? 0.79 : 1;
        const intent = await stripe.paymentIntents.create({
          amount: Math.round(totalAmount * rate * 100),
          currency: currency.toLowerCase(),
          automatic_payment_methods: { enabled: true },
          metadata: { orderNumber, userId: req.user!.sub }
        });
        paymentIntentId = intent.id;
      } else if (paymentMethod === 'STRIPE_CARD') {
        paymentIntentId = `pi_${crypto.randomBytes(8).toString('hex')}`;
      }

      const earnedPoints = Math.max(10, Math.round(totalAmount * 10));
      await tx.user.update({
        where: { id: req.user!.sub },
        data: { loyaltyPoints: { increment: earnedPoints } }
      });

      return tx.order.create({
        data: {
          orderNumber,
          userId: req.user!.sub,
          tenantId: primaryTenantId,
          totalAmount,
          status: 'PLACED',
          approvalStatus: 'PENDING_APPROVAL',
          paymentMethod,
          paymentBrand: paymentMethod === 'MOBILE_MONEY' ? mobileMoneyProvider! : 'Stripe Card',
          paymentLast4: paymentMethod === 'MOBILE_MONEY' ? mobileMoneyPhoneLast4! : '4242',
          trackingCode: `1Z999VRV${crypto.randomInt(10000000, 99999999)}`,
          stripePaymentIntentId: paymentIntentId,
          shippingAddress,
          events: {
            create: {
              stage: 'PLACED',
              title: paymentMethod === 'MOBILE_MONEY' ? 'Mobile Money Authorized' : 'Stripe Payment Authorized',
              location: 'Verve Gateway',
              description: 'Awaiting platform admin settlement approval'
            }
          }
        }
      });
    });

    await redis.del('catalog:all');
    return res.status(201).json(order);
  } catch (err: unknown) {
    const msg = err instanceof Error ? err.message : 'Checkout failed';
    return res.status(400).json({ error: msg });
  }
});

// Multi-tenant product creation with strict ownership & storage quota enforcement
app.post('/api/tenants/:tenantId/products', requireAuth, async (req: AuthenticatedRequest, res) => {
  const { tenantId } = req.params;
  const schema = z.object({
    name: z.string().trim().min(2).max(80),
    category: z.string().trim().min(2).max(40),
    price: z.number().positive().max(100000),
    stockCount: z.number().int().min(1).max(10000)
  });
  const parsed = schema.safeParse(req.body);
  if (!parsed.success) {
    return res.status(400).json({ error: 'Invalid product data' });
  }

  const tenant = await prisma.tenant.findUnique({ where: { id: tenantId } });
  if (!tenant) return res.status(404).json({ error: 'Tenant store not found' });

  if (req.user!.role !== 'ADMIN' && tenant.ownerUserId !== req.user!.sub) {
    return res.status(403).json({ error: 'Forbidden: you do not own this tenant store' });
  }
  if (tenant.status !== 'ACTIVE') {
    return res.status(403).json({ error: 'Tenant store is suspended' });
  }

  const existingProducts = await prisma.product.findMany({ where: { tenantId } });
  const usedUnits = existingProducts.reduce((sum, p) => sum + p.stockCount, 0);
  if (existingProducts.length + 1 > tenant.maxSkuSlots) {
    return res.status(403).json({ error: `SKU limit reached (${tenant.maxSkuSlots}). Upgrade storage plan.` });
  }
  if (usedUnits + parsed.data.stockCount > tenant.maxUnitCapacity) {
    return res.status(403).json({ error: `Unit capacity exceeded (${tenant.maxUnitCapacity}). Upgrade storage plan.` });
  }

  const product = await prisma.product.create({
    data: {
      tenantId,
      name: parsed.data.name,
      brand: tenant.storeName,
      category: parsed.data.category,
      price: parsed.data.price,
      stockCount: parsed.data.stockCount,
      tags: [parsed.data.category.toLowerCase(), tenant.slug]
    }
  });
  await redis.del('catalog:all');
  return res.status(201).json(product);
});

app.post('/api/tenants/:tenantId/subscribe', requireAuth, async (req: AuthenticatedRequest, res) => {
  const { tenantId } = req.params;
  const schema = z.object({ plan: z.enum(['PRO', 'ENTERPRISE']) });
  const parsed = schema.safeParse(req.body);
  if (!parsed.success) return res.status(400).json({ error: 'Valid storage plan required' });

  const tenant = await prisma.tenant.findUnique({ where: { id: tenantId } });
  if (!tenant) return res.status(404).json({ error: 'Store not found' });
  if (req.user!.role !== 'ADMIN' && tenant.ownerUserId !== req.user!.sub) {
    return res.status(403).json({ error: 'Forbidden: cannot modify another store subscription' });
  }

  const target = STORAGE_PLANS[parsed.data.plan];
  const updated = await prisma.tenant.update({
    where: { id: tenantId },
    data: {
      subscriptionTier: parsed.data.plan,
      maxSkuSlots: target.maxSkus,
      maxUnitCapacity: target.maxUnits,
      monthlyFeeUsd: target.monthlyFeeUsd
    }
  });
  return res.json(updated);
});

// Admin-only shipment progression
app.post('/api/orders/:orderNumber/advance', requireAuth, requireRole('ADMIN'), async (req: AuthenticatedRequest, res) => {
  const { orderNumber } = req.params;
  const schema = z.object({
    stage: z.enum(['PACKED', 'IN_TRANSIT', 'OUT_FOR_DELIVERY', 'DELIVERED']),
    title: z.string().trim().min(2).max(80),
    location: z.string().trim().min(2).max(120),
    description: z.string().trim().min(2).max(240)
  });
  const parsed = schema.safeParse(req.body);
  if (!parsed.success) return res.status(400).json({ error: 'Invalid shipment stage payload' });

  const order = await prisma.order.update({
    where: { orderNumber },
    data: {
      status: parsed.data.stage,
      events: { create: parsed.data }
    },
    include: { user: true }
  });
  io.to(`order:${orderNumber}`).emit('tracking:update', { orderNumber, ...parsed.data });
  await emailQueue.add('shipment-alert', {
    email: order.user.email,
    orderNumber,
    stage: parsed.data.stage,
    location: parsed.data.location
  });
  return res.json(order);
});

// Admin transaction approval
app.post('/api/admin/transactions/:orderNumber/approve', requireAuth, requireRole('ADMIN'), async (req: AuthenticatedRequest, res) => {
  const { orderNumber } = req.params;
  const order = await prisma.order.findUnique({ where: { orderNumber } });
  if (!order) return res.status(404).json({ error: 'Order not found' });
  if (order.approvalStatus === 'REFUNDED') {
    return res.status(409).json({ error: 'Cannot approve a refunded transaction' });
  }

  const updated = await prisma.$transaction(async (tx) => {
    const o = await tx.order.update({
      where: { orderNumber },
      data: {
        approvalStatus: 'APPROVED',
        approvedByAdminId: req.user!.sub,
        status: order.status === 'PLACED' ? 'PACKED' : order.status
      }
    });
    await tx.auditLog.create({
      data: {
        actorUserId: req.user!.sub,
        action: 'TRANSACTION_APPROVED',
        targetId: orderNumber,
        details: `Approved ${order.paymentBrand} payment of $${order.totalAmount}`
      }
    });
    return o;
  });
  io.to(`order:${orderNumber}`).emit('tracking:update', { orderNumber, stage: 'PACKED', title: 'Admin Approved' });
  return res.json(updated);
});

// Admin atomic idempotent refund (prevents double-refunds)
app.post('/api/admin/transactions/:orderNumber/refund', requireAuth, requireRole('ADMIN'), async (req: AuthenticatedRequest, res) => {
  const { orderNumber } = req.params;
  const schema = z.object({ reason: z.string().trim().min(3).max(200) });
  const parsed = schema.safeParse(req.body);
  if (!parsed.success) return res.status(400).json({ error: 'Refund reason required' });

  const result = await prisma.$transaction(async (tx) => {
    const updateRes = await tx.order.updateMany({
      where: { orderNumber, approvalStatus: { not: 'REFUNDED' } },
      data: {
        approvalStatus: 'REFUNDED',
        status: 'REFUNDED',
        approvedByAdminId: req.user!.sub,
        refundReason: parsed.data.reason,
        refundedAt: new Date()
      }
    });
    if (updateRes.count === 0) return null;

    const updatedOrder = await tx.order.findUnique({ where: { orderNumber } });
    await tx.auditLog.create({
      data: {
        actorUserId: req.user!.sub,
        action: 'TRANSACTION_REFUNDED',
        targetId: orderNumber,
        details: `Refunded: ${parsed.data.reason}`
      }
    });
    return updatedOrder;
  });

  if (!result) {
    return res.status(409).json({ error: 'Order not found or already refunded' });
  }
  if (result.paymentMethod === 'STRIPE_CARD' && stripe && result.stripePaymentIntentId.startsWith('pi_')) {
    await stripe.refunds.create({ payment_intent: result.stripePaymentIntentId }).catch(() => null);
  }
  return res.json(result);
});

app.patch('/api/admin/tenants/:tenantId/status', requireAuth, requireRole('ADMIN'), async (req: AuthenticatedRequest, res) => {
  const { tenantId } = req.params;
  const schema = z.object({ status: z.enum(['ACTIVE', 'SUSPENDED']) });
  const parsed = schema.safeParse(req.body);
  if (!parsed.success) return res.status(400).json({ error: 'Invalid tenant status' });

  const tenant = await prisma.tenant.update({
    where: { id: tenantId },
    data: { status: parsed.data.status }
  });
  await prisma.auditLog.create({
    data: {
      actorUserId: req.user!.sub,
      action: parsed.data.status === 'SUSPENDED' ? 'TENANT_SUSPENDED' : 'TENANT_ACTIVATED',
      targetId: tenantId,
      details: `${tenant.storeName} set to ${parsed.data.status}`
    }
  });
  return res.json(tenant);
});

// Authenticated Socket.IO rooms with per-order ownership enforcement
io.use((socket, next) => {
  const token = socket.handshake.auth?.token as string | undefined;
  if (!token) {
    return next(new Error('Unauthorized: JWT token required'));
  }
  try {
    socket.data.user = jwt.verify(token, JWT_SECRET) as AuthPayload;
    return next();
  } catch {
    return next(new Error('Unauthorized: Invalid JWT'));
  }
});

io.on('connection', (socket) => {
  const user = socket.data.user as AuthPayload;

  socket.on('join:order', async (orderNumber: string) => {
    const order = await prisma.order.findUnique({
      where: { orderNumber },
      include: { tenant: true }
    });
    if (!order) return;
    const isAllowed = user.role === 'ADMIN' || order.userId === user.sub || order.tenant.ownerUserId === user.sub;
    if (!isAllowed) return;
    socket.join(`order:${orderNumber}`);
  });

  socket.on('support:message', async (payload: { orderNumber: string; message: string }) => {
    if (!payload?.orderNumber || typeof payload?.message !== 'string') return;
    const cleanMsg = payload.message.trim().slice(0, 1000);
    if (!cleanMsg) return;

    const order = await prisma.order.findUnique({
      where: { orderNumber: payload.orderNumber },
      include: { tenant: true }
    });
    if (!order) return;
    const isAllowed = user.role === 'ADMIN' || order.userId === user.sub || order.tenant.ownerUserId === user.sub;
    if (!isAllowed) return;

    const senderRole = user.role === 'ADMIN' ? 'AGENT' : 'USER';
    const saved = await prisma.supportMessage.create({
      data: { orderId: order.id, sender: senderRole, message: cleanMsg }
    });
    io.to(`order:${payload.orderNumber}`).emit('support:message', saved);
  });
});

if (require.main === module) {
  const port = Number(process.env.PORT || 4000);
  server.listen(port, () => console.log(`Verve API & Sockets listening on :${port}`));
}
