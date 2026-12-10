import { describe, expect, it } from 'vitest';
import { INITIAL_ORDERS, INITIAL_USERS } from '../../data/seedData';
import {
  buildFraudAlertEmail,
  buildOrderArrivalEmail,
  buildOrderConfirmationEmail,
  buildOtpEmail,
  buildSigninEmail,
  buildSignupEmail,
  escapeHtml
} from '../emailTemplates';
import {
  createOtpChallenge,
  evaluateCheckoutFraud,
  evaluateLoginFraud,
  hashPasswordWithSalt,
  OTP_TTL_MS,
  verifyOtpChallenge,
  verifyPasswordHash
} from '../securityEngine';

describe('Verve Web Auth, Ownership OTP, Custom Emails & Fraud Defense', () => {
  it('hashes passwords with unique salts and verifies in constant time', () => {
    const hash1 = hashPasswordWithSalt('VerveStrong2026!');
    const hash2 = hashPasswordWithSalt('VerveStrong2026!');
    expect(hash1).not.toBe(hash2);
    expect(verifyPasswordHash('VerveStrong2026!', hash1)).toBe(true);
    expect(verifyPasswordHash('WrongPass', hash1)).toBe(false);
  });

  it('enforces OTP TTL and 5-attempt lockout during ownership verification', () => {
    const t0 = 1_700_000_000_000;
    const { code, challenge } = createOtpChallenge('owner@gmail.com', 'GOOGLE_OWNERSHIP', t0);
    expect(code).toMatch(/^\d{6}$/);

    // Wrong guesses increment lockout cleanly
    expect(verifyOtpChallenge({ ...challenge, attempts: 4 }, '000000', t0).locked).toBe(true);
    // Expired challenge fails even with right code
    expect(verifyOtpChallenge(challenge, code, t0 + OTP_TTL_MS + 1).expired).toBe(true);
    // Valid code within TTL passes
    expect(verifyOtpChallenge(challenge, code, t0 + 10_000).ok).toBe(true);
  });

  it('detects brute-force logins, unrecognized devices, and checkout velocity fraud', () => {
    const user = {
      ...INITIAL_USERS[0],
      failedLoginAttempts: 4,
      trustedDeviceFingerprint: 'web_known_device',
      ownershipVerified: true
    };
    const lockAssessment = evaluateLoginFraud(user, 'web_known_device', false);
    expect(lockAssessment.shouldLockAccount).toBe(true);
    expect(lockAssessment.severity).toBe('HIGH');

    const newDevAssessment = evaluateLoginFraud(
      { ...user, failedLoginAttempts: 0 },
      'web_new_device_99',
      true
    );
    expect(newDevAssessment.requiresOtpChallenge).toBe(true);

    const now = Date.now();
    const rapidOrders = [1, 2, 3].map((i) => ({
      ...INITIAL_ORDERS[0],
      orderNumber: `VRV-9000${i}`,
      userId: user.id,
      createdAt: now - i * 15_000
    }));
    const velocityCheck = evaluateCheckoutFraud(user, rapidOrders, 450, now);
    expect(velocityCheck.shouldLockAccount).toBe(true);
    expect(velocityCheck.severity).toBe('CRITICAL');
  });

  it('renders custom emails for all 6 events and escapes HTML injection payloads', () => {
    const xssPayload = '<script>alert(1)</script>';
    expect(escapeHtml(xssPayload)).toBe('&lt;script&gt;alert(1)&lt;/script&gt;');

    const signup = buildSignupEmail({
      email: 'alice@gmail.com',
      fullName: xssPayload,
      authProvider: 'GOOGLE',
      role: 'CUSTOMER'
    });
    const signin = buildSigninEmail({
      email: 'alice@gmail.com',
      fullName: 'Alice',
      method: 'GOOGLE',
      deviceFingerprint: 'dev_1',
      recognizedDevice: true
    });
    const otp = buildOtpEmail({
      email: 'alice@gmail.com',
      fullName: 'Alice',
      otpCode: '654321',
      purpose: 'Google Ownership Check'
    });
    const orderConf = buildOrderConfirmationEmail({
      email: 'alice@gmail.com',
      fullName: 'Alice',
      order: INITIAL_ORDERS[0],
      currency: 'GHS'
    });
    const arrival = buildOrderArrivalEmail({
      email: 'alice@gmail.com',
      fullName: 'Alice',
      order: { ...INITIAL_ORDERS[0], status: 'DELIVERED' },
      stageTitle: 'Delivered',
      location: 'Accra Airport Residential'
    });
    const fraud = buildFraudAlertEmail({
      email: 'alice@gmail.com',
      fullName: 'Alice',
      reason: 'Google subject ID mismatch',
      riskScore: 95,
      deviceFingerprint: 'dev_evil',
      accountLocked: true
    });

    expect(signup.eventType).toBe('SIGNUP');
    expect(signup.bodyHtml).not.toContain('<script>');
    expect(signin.eventType).toBe('SIGNIN');
    expect(otp.eventType).toBe('OTP');
    expect(otp.bodyPlain).toContain('654321');
    expect(orderConf.eventType).toBe('ORDER_CONFIRMATION');
    expect(orderConf.bodyHtml).toContain('GH₵');
    expect(arrival.eventType).toBe('ORDER_ARRIVAL');
    expect(fraud.eventType).toBe('FRAUD_ALERT');
  });
});
