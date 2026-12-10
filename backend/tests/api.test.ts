import request from 'supertest';
import { app } from '../src/server';

describe('Verve Backend API & RBAC Security', () => {
  it('returns healthy status from /health', async () => {
    const res = await request(app).get('/health');
    expect(res.status).toBe(200);
    expect(res.body.status).toBe('ok');
    expect(res.body.service).toBe('verve-api');
  });

  it('blocks unauthenticated access to checkout, merchant inventory, and admin routes', async () => {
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

    const refundRes = await request(app).post('/api/admin/transactions/VRV-10000/refund').send({ reason: 'test' });
    expect(refundRes.status).toBe(401);
  });

  it('rejects registration when privacy policy and terms acceptance are missing', async () => {
    const missingConsentRes = await request(app).post('/api/auth/register').send({
      fullName: 'Jordan Lee',
      email: 'jordan@verve.shop',
      password: 'StrongPassword99!',
      acceptedTerms: false,
      acceptedPrivacy: false
    });
    expect(missingConsentRes.status).toBe(400);

    const consentRes = await request(app).post('/api/auth/consent').send({
      acceptedTerms: true,
      acceptedPrivacy: true
    });
    expect(consentRes.status).toBe(401);
  });

  it('rejects malformed registration attempts without role escalation', async () => {
    const badRes = await request(app).post('/api/auth/register').send({
      fullName: 'A',
      email: 'not-an-email',
      password: '123',
      role: 'ADMIN'
    });
    expect(badRes.status).toBe(400);
  });
});
