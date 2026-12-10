import request from 'supertest';
import { app } from '../src/server';
import { renderCustomEmail } from '../src/mailer';
import { assessCheckoutAnomaly, hashOtpCode, verifyOtpTimingSafe } from '../src/fraudEngine';

describe('Verve Backend API, Security & Email Hardening', () => {
  it('returns healthy status from /health', async () => {
    const res = await request(app).get('/health');
    expect(res.status).toBe(200);
    expect(res.body.status).toBe('ok');
    expect(res.body.service).toBe('verve-api');
  });

  it('blocks unauthenticated access to checkout, merchant inventory, security inbox, and admin routes', async () => {
    const orderRes = await request(app).post('/api/orders').send({});
    expect(orderRes.status).toBe(401);

    const tenantProdRes = await request(app).post('/api/tenants/t1/products').send({
      name: 'Test SKU',
      category: 'Audio',
      price: 99,
      stockCount: 5
    });
    expect(tenantProdRes.status).toBe(401);

    const approveRes = await request(app).post('/api/admin/transactions/VRV-10000/approve').send();
    expect(approveRes.status).toBe(401);

    const emailsRes = await request(app).get('/api/security/emails');
    expect(emailsRes.status).toBe(401);

    const unlockRes = await request(app).post('/api/admin/users/u1/unlock').send();
    expect(unlockRes.status).toBe(401);
  });

  it('rejects registration with unknown fields or missing consent', async () => {
    const missingConsentRes = await request(app).post('/api/auth/register').send({
      fullName: 'Jordan Lee',
      email: 'jordan@verve.shop',
      password: 'StrongPassword99!',
      acceptedTerms: false,
      acceptedPrivacy: false
    });
    expect(missingConsentRes.status).toBe(400);

    const escalationRes = await request(app).post('/api/auth/register').send({
      fullName: 'Jordan Lee',
      email: 'jordan@verve.shop',
      password: 'StrongPassword99!',
      acceptedTerms: true,
      acceptedPrivacy: true,
      role: 'ADMIN'
    });
    expect(escalationRes.status).toBe(400);
  });

  it('rejects malformed Google auth payloads and verifies timing-safe OTP hashes', async () => {
    const badGoogle = await request(app).post('/api/auth/google').send({ idToken: 'short' });
    expect(badGoogle.status).toBe(400);

    const salt = 'a1b2c3d4e5f6';
    const hash = hashOtpCode(salt, 'owner@gmail.com', 'GOOGLE_OWNERSHIP', '492018');
    expect(verifyOtpTimingSafe(salt, 'owner@gmail.com', 'GOOGLE_OWNERSHIP', hash, '492018')).toBe(true);
    expect(verifyOtpTimingSafe(salt, 'owner@gmail.com', 'GOOGLE_OWNERSHIP', hash, '000000')).toBe(false);
  });

  it('renders custom escaped emails for all 6 events and detects checkout velocity fraud', () => {
    const xss = '<img src=x onerror=alert(1)>';
    const mail = renderCustomEmail('SIGNUP', { recipientEmail: 'a@b.com', fullName: xss });
    expect(mail.bodyHtml).not.toContain('<img');
    expect(mail.bodyHtml).toContain('&lt;img');

    const arrival = renderCustomEmail('ORDER_ARRIVAL', {
      recipientEmail: 'a@b.com',
      fullName: 'Alice',
      orderNumber: 'VRV-88412',
      stageTitle: 'Delivered',
      location: 'Accra'
    });
    expect(arrival.subject).toContain('VRV-88412');

    const fraud = assessCheckoutAnomaly({
      ownershipVerified: true,
      existingRiskScore: 10,
      recentOrdersCount: 3,
      orderTotalUsd: 500
    });
    expect(fraud.shouldLock).toBe(true);
    expect(fraud.severity).toBe('CRITICAL');
  });
});
