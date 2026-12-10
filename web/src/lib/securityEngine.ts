import { Order, OtpChallenge, OtpPurpose, SecuritySeverity, User } from '../types';

export const OTP_TTL_MS = 5 * 60 * 1000; // 5 minutes
export const MAX_FAILED_AUTH_ATTEMPTS = 5;
export const LOCKOUT_DURATION_MS = 15 * 60 * 1000; // 15 minutes
export const HIGH_VALUE_THRESHOLD_USD = 2500;
export const VELOCITY_WINDOW_MS = 10 * 60 * 1000; // 10 minutes
export const VELOCITY_MAX_ORDERS = 3;

const SHA256_K = new Uint32Array([
  0x428a2f98, 0x71374491, 0xb5c0fbcf, 0xe9b5dba5, 0x3956c25b, 0x59f111f1, 0x923f82a4, 0xab1c5ed5,
  0xd807aa98, 0x12835b01, 0x243185be, 0x550c7dc3, 0x72be5d74, 0x80deb1fe, 0x9bdc06a7, 0xc19bf174,
  0xe49b69c1, 0xefbe4786, 0x0fc19dc6, 0x240ca1cc, 0x2de92c6f, 0x4a7484aa, 0x5cb0a9dc, 0x76f988da,
  0x983e5152, 0xa831c66d, 0xb00327c8, 0xbf597fc7, 0xc6e00bf3, 0xd5a79147, 0x06ca6351, 0x14292967,
  0x27b70a85, 0x2e1b2138, 0x4d2c6dfc, 0x53380d13, 0x650a7354, 0x766a0abb, 0x81c2c92e, 0x92722c85,
  0xa2bfe8a1, 0xa81a664b, 0xc24b8b70, 0xc76c51a3, 0xd192e819, 0xd6990624, 0xf40e3585, 0x106aa070,
  0x19a4c116, 0x1e376c08, 0x2748774c, 0x34b0bcb5, 0x391c0cb3, 0x4ed8aa4a, 0x5b9cca4f, 0x682e6ff3,
  0x748f82ee, 0x78a5636f, 0x84c87814, 0x8cc70208, 0x90befffa, 0xa4506ceb, 0xbef9a3f7, 0xc67178f2
]);

function rotr(n: number, x: number): number {
  return (x >>> n) | (x << (32 - n));
}

export function sha256Hex(input: string): string {
  const bytes = new TextEncoder().encode(input);
  const bitLen = bytes.length * 8;
  const paddedLen = Math.ceil((bytes.length + 9) / 64) * 64;
  const padded = new Uint8Array(paddedLen);
  padded.set(bytes);
  padded[bytes.length] = 0x80;
  const view = new DataView(padded.buffer);
  view.setUint32(paddedLen - 8, Math.floor(bitLen / 0x100000000), false);
  view.setUint32(paddedLen - 4, bitLen >>> 0, false);

  let h0 = 0x6a09e667;
  let h1 = 0xbb67ae85;
  let h2 = 0x3c6ef372;
  let h3 = 0xa54ff53a;
  let h4 = 0x510e527f;
  let h5 = 0x9b05688c;
  let h6 = 0x1f83d9ab;
  let h7 = 0x5be0cd19;

  const w = new Uint32Array(64);
  for (let offset = 0; offset < paddedLen; offset += 64) {
    for (let i = 0; i < 16; i++) {
      w[i] = view.getUint32(offset + i * 4, false);
    }
    for (let i = 16; i < 64; i++) {
      const s0 = rotr(7, w[i - 15]) ^ rotr(18, w[i - 15]) ^ (w[i - 15] >>> 3);
      const s1 = rotr(17, w[i - 2]) ^ rotr(19, w[i - 2]) ^ (w[i - 2] >>> 10);
      w[i] = (w[i - 16] + s0 + w[i - 7] + s1) >>> 0;
    }

    let a = h0;
    let b = h1;
    let c = h2;
    let d = h3;
    let e = h4;
    let f = h5;
    let g = h6;
    let h = h7;

    for (let i = 0; i < 64; i++) {
      const S1 = rotr(6, e) ^ rotr(11, e) ^ rotr(25, e);
      const ch = (e & f) ^ (~e & g);
      const temp1 = (h + S1 + ch + SHA256_K[i] + w[i]) >>> 0;
      const S0 = rotr(2, a) ^ rotr(13, a) ^ rotr(22, a);
      const maj = (a & b) ^ (a & c) ^ (b & c);
      const temp2 = (S0 + maj) >>> 0;

      h = g;
      g = f;
      f = e;
      e = (d + temp1) >>> 0;
      d = c;
      c = b;
      b = a;
      a = (temp1 + temp2) >>> 0;
    }

    h0 = (h0 + a) >>> 0;
    h1 = (h1 + b) >>> 0;
    h2 = (h2 + c) >>> 0;
    h3 = (h3 + d) >>> 0;
    h4 = (h4 + e) >>> 0;
    h5 = (h5 + f) >>> 0;
    h6 = (h6 + g) >>> 0;
    h7 = (h7 + h) >>> 0;
  }

  return [h0, h1, h2, h3, h4, h5, h6, h7].map((n) => n.toString(16).padStart(8, '0')).join('');
}

export function randomHex(byteLength = 16): string {
  const buf = new Uint8Array(byteLength);
  if (typeof globalThis.crypto !== 'undefined' && typeof globalThis.crypto.getRandomValues === 'function') {
    globalThis.crypto.getRandomValues(buf);
  } else {
    throw new Error('Secure CSPRNG (crypto.getRandomValues) is unavailable');
  }
  return Array.from(buf, (b) => b.toString(16).padStart(2, '0')).join('');
}

export function constantTimeEqual(a: string, b: string): boolean {
  const maxLen = Math.max(a.length, b.length);
  let diff = a.length ^ b.length;
  for (let i = 0; i < maxLen; i++) {
    const ca = i < a.length ? a.charCodeAt(i) : 0;
    const cb = i < b.length ? b.charCodeAt(i) : 0;
    diff |= ca ^ cb;
  }
  return diff === 0;
}

export function hashPasswordWithSalt(password: string, explicitSalt?: string): string {
  const salt = explicitSalt ?? randomHex(12);
  const rounds = 2000;
  let digest = `${salt}:${password}`;
  for (let i = 0; i < rounds; i++) {
    digest = sha256Hex(`${digest}:${salt}:${i}`);
  }
  return `vsha256$${rounds}$${salt}$${digest}`;
}

export function verifyPasswordHash(password: string, storedHash: string): boolean {
  const parts = storedHash.split('$');
  if (parts.length !== 4 || parts[0] !== 'vsha256') return false;
  const rounds = Number(parts[1]);
  const salt = parts[2];
  const expected = parts[3];
  if (!Number.isInteger(rounds) || rounds <= 0 || !salt || !expected) return false;
  let digest = `${salt}:${password}`;
  for (let i = 0; i < rounds; i++) {
    digest = sha256Hex(`${digest}:${salt}:${i}`);
  }
  return constantTimeEqual(digest, expected);
}

export function generateOtpCode(): string {
  const buf = new Uint32Array(1);
  if (typeof globalThis.crypto !== 'undefined' && typeof globalThis.crypto.getRandomValues === 'function') {
    const limit = Math.floor(0xffffffff / 900000) * 900000;
    let value = 0;
    do {
      globalThis.crypto.getRandomValues(buf);
      value = buf[0];
    } while (value >= limit);
    return String(100000 + (value % 900000));
  }
  throw new Error('Secure CSPRNG unavailable for OTP generation');
}

export function createOtpChallenge(email: string, purpose: OtpPurpose, now = Date.now()): {
  code: string;
  challenge: OtpChallenge;
} {
  const cleanEmail = email.trim().toLowerCase();
  const code = generateOtpCode();
  const salt = randomHex(12);
  const codeHash = sha256Hex(`${salt}:${cleanEmail}:${purpose}:${code}`);
  return {
    code,
    challenge: {
      id: `otp_${now}_${randomHex(4)}`,
      email: cleanEmail,
      purpose,
      salt,
      codeHash,
      expiresAt: now + OTP_TTL_MS,
      attempts: 0,
      verified: false,
      createdAt: now
    }
  };
}

export function verifyOtpChallenge(
  challenge: OtpChallenge,
  suppliedCode: string,
  now = Date.now()
): { ok: boolean; expired?: boolean; locked?: boolean; remainingAttempts: number } {
  if (challenge.verified) {
    return { ok: false, remainingAttempts: 0 };
  }
  if (now > challenge.expiresAt) {
    return { ok: false, expired: true, remainingAttempts: Math.max(0, MAX_FAILED_AUTH_ATTEMPTS - challenge.attempts) };
  }
  if (challenge.attempts >= MAX_FAILED_AUTH_ATTEMPTS) {
    return { ok: false, locked: true, remainingAttempts: 0 };
  }
  const cleanCode = suppliedCode.trim();
  const computed = sha256Hex(`${challenge.salt}:${challenge.email}:${challenge.purpose}:${cleanCode}`);
  if (constantTimeEqual(computed, challenge.codeHash)) {
    return { ok: true, remainingAttempts: MAX_FAILED_AUTH_ATTEMPTS - challenge.attempts };
  }
  const nextAttempts = challenge.attempts + 1;
  return {
    ok: false,
    locked: nextAttempts >= MAX_FAILED_AUTH_ATTEMPTS,
    remainingAttempts: Math.max(0, MAX_FAILED_AUTH_ATTEMPTS - nextAttempts)
  };
}

export function getBrowserDeviceFingerprint(): string {
  if (typeof navigator === 'undefined') return 'web-ssr-device';
  const raw = [
    navigator.userAgent || 'ua',
    navigator.language || 'en',
    navigator.platform || 'web',
    typeof screen !== 'undefined' ? `${screen.width}x${screen.height}` : '0x0'
  ].join('|');
  return `web_${sha256Hex(raw).slice(0, 16)}`;
}

export function sanitizeUrl(url: string): string {
  const trimmed = url.trim();
  if (!trimmed) return '#';
  if (trimmed.startsWith('/')) return trimmed;
  try {
    const parsed = new URL(trimmed);
    if (parsed.protocol === 'https:' || parsed.protocol === 'http:') {
      return parsed.toString();
    }
  } catch {
    return '#';
  }
  return '#';
}

export interface FraudAssessment {
  riskScore: number;
  severity: SecuritySeverity;
  requiresOtpChallenge: boolean;
  shouldLockAccount: boolean;
  reasons: string[];
}

export function evaluateLoginFraud(
  user: User,
  deviceFingerprint: string,
  credentialsValid: boolean,
  now = Date.now()
): FraudAssessment {
  const reasons: string[] = [];
  let riskScore = user.fraudRiskScore;

  if (!credentialsValid) {
    const nextAttempts = user.failedLoginAttempts + 1;
    riskScore = Math.min(100, riskScore + 18);
    reasons.push(`Failed credential attempt (${nextAttempts}/${MAX_FAILED_AUTH_ATTEMPTS})`);
    const shouldLock = nextAttempts >= MAX_FAILED_AUTH_ATTEMPTS;
    if (shouldLock) {
      reasons.push('Brute-force threshold reached (15-minute lockout triggered)');
    }
    return {
      riskScore,
      severity: shouldLock ? 'HIGH' : 'MEDIUM',
      requiresOtpChallenge: false,
      shouldLockAccount: shouldLock,
      reasons
    };
  }

  const unrecognizedDevice =
    Boolean(user.trustedDeviceFingerprint) && user.trustedDeviceFingerprint !== deviceFingerprint;
  if (unrecognizedDevice) {
    riskScore = Math.min(100, riskScore + 25);
    reasons.push(`Sign-in from unrecognized device (${deviceFingerprint})`);
  }
  if (!user.ownershipVerified) {
    reasons.push('Account ownership OTP has not yet been confirmed');
  }
  if (user.accountLocked || (user.lockedUntil && user.lockedUntil > now)) {
    reasons.push('Account currently under fraud protection lock');
  }

  return {
    riskScore,
    severity: unrecognizedDevice ? 'MEDIUM' : 'LOW',
    requiresOtpChallenge: unrecognizedDevice || !user.ownershipVerified,
    shouldLockAccount: Boolean(user.accountLocked || (user.lockedUntil && user.lockedUntil > now)),
    reasons
  };
}

export function evaluateCheckoutFraud(
  user: User,
  recentOrders: Order[],
  orderTotalUsd: number,
  now = Date.now()
): FraudAssessment {
  const reasons: string[] = [];
  let score = user.fraudRiskScore;

  if (user.accountLocked || (user.lockedUntil && user.lockedUntil > now)) {
    return {
      riskScore: 100,
      severity: 'CRITICAL',
      requiresOtpChallenge: true,
      shouldLockAccount: true,
      reasons: ['Account is frozen by Fraud Shield']
    };
  }

  const ordersInWindow = recentOrders.filter(
    (o) => o.userId === user.id && now - o.createdAt <= VELOCITY_WINDOW_MS
  ).length;

  if (ordersInWindow >= VELOCITY_MAX_ORDERS) {
    score = Math.min(100, score + 45);
    reasons.push(`High checkout velocity (${ordersInWindow + 1} orders in 10 minutes)`);
  }

  if (orderTotalUsd >= HIGH_VALUE_THRESHOLD_USD && !user.ownershipVerified) {
    score = Math.min(100, score + 35);
    reasons.push(`High-value transaction ($${orderTotalUsd.toFixed(2)}) on unverified ownership`);
  } else if (orderTotalUsd >= HIGH_VALUE_THRESHOLD_USD) {
    score = Math.min(100, score + 15);
    reasons.push(`High-value transaction monitoring ($${orderTotalUsd.toFixed(2)})`);
  }

  const shouldBlock = ordersInWindow >= VELOCITY_MAX_ORDERS || score >= 85;
  const severity: SecuritySeverity = shouldBlock
    ? 'CRITICAL'
    : score >= 60
      ? 'HIGH'
      : reasons.length > 0
        ? 'MEDIUM'
        : 'LOW';

  return {
    riskScore: score,
    severity,
    requiresOtpChallenge: !user.ownershipVerified || orderTotalUsd >= HIGH_VALUE_THRESHOLD_USD,
    shouldLockAccount: shouldBlock,
    reasons
  };
}
