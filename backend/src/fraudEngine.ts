import crypto from 'crypto';
import Redis from 'ioredis';

export const OTP_TTL_MS = 5 * 60 * 1000;
export const MAX_FAILED_AUTH_ATTEMPTS = 5;
export const LOCKOUT_DURATION_MS = 15 * 60 * 1000;
export const HIGH_VALUE_THRESHOLD_USD = 2500;
export const VELOCITY_WINDOW_MS = 10 * 60 * 1000;
export const VELOCITY_MAX_ORDERS = 3;

const memoryRateLimits = new Map<string, { count: number; resetAt: number }>();

export function generateSecureOtp(): string {
  return String(crypto.randomInt(100000, 1000000));
}

export function hashOtpCode(salt: string, email: string, purpose: string, code: string): string {
  return crypto
    .createHash('sha256')
    .update(`${salt}:${email.toLowerCase()}:${purpose}:${code.trim()}`)
    .digest('hex');
}

export function verifyOtpTimingSafe(
  salt: string,
  email: string,
  purpose: string,
  expectedHash: string,
  suppliedCode: string
): boolean {
  const actualHash = hashOtpCode(salt, email, purpose, suppliedCode);
  const actualBuf = Buffer.from(actualHash, 'hex');
  const expectedBuf = Buffer.from(expectedHash, 'hex');
  if (actualBuf.length !== expectedBuf.length || actualBuf.length === 0) return false;
  return crypto.timingSafeEqual(actualBuf, expectedBuf);
}

export async function checkRateLimit(
  redis: Redis,
  bucketKey: string,
  maxRequests: number,
  windowSeconds: number
): Promise<{ allowed: boolean; remaining: number }> {
  try {
    if (redis.status === 'ready') {
      const count = await redis.incr(bucketKey);
      if (count === 1) {
        await redis.expire(bucketKey, windowSeconds);
      }
      return {
        allowed: count <= maxRequests,
        remaining: Math.max(0, maxRequests - count)
      };
    }
  } catch {
    // Fall through to in-memory window
  }

  const now = Date.now();
  const entry = memoryRateLimits.get(bucketKey);
  if (!entry || now > entry.resetAt) {
    memoryRateLimits.set(bucketKey, { count: 1, resetAt: now + windowSeconds * 1000 });
    return { allowed: true, remaining: maxRequests - 1 };
  }
  entry.count += 1;
  return {
    allowed: entry.count <= maxRequests,
    remaining: Math.max(0, maxRequests - entry.count)
  };
}

export interface FraudCheckResult {
  riskScore: number;
  severity: 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
  shouldLock: boolean;
  requiresOtp: boolean;
  reasons: string[];
}

export function assessCheckoutAnomaly(params: {
  ownershipVerified: boolean;
  existingRiskScore: number;
  recentOrdersCount: number;
  orderTotalUsd: number;
}): FraudCheckResult {
  const reasons: string[] = [];
  let riskScore = params.existingRiskScore;

  if (params.recentOrdersCount >= VELOCITY_MAX_ORDERS) {
    riskScore = Math.min(100, riskScore + 45);
    reasons.push(`High order velocity (${params.recentOrdersCount + 1} orders in 10 minutes)`);
  }

  if (params.orderTotalUsd >= HIGH_VALUE_THRESHOLD_USD && !params.ownershipVerified) {
    riskScore = Math.min(100, riskScore + 40);
    reasons.push(`High-value transaction ($${params.orderTotalUsd.toFixed(2)}) on unverified ownership`);
  } else if (params.orderTotalUsd >= HIGH_VALUE_THRESHOLD_USD) {
    riskScore = Math.min(100, riskScore + 15);
    reasons.push(`High-value order flagged ($${params.orderTotalUsd.toFixed(2)})`);
  }

  const shouldLock = params.recentOrdersCount >= VELOCITY_MAX_ORDERS || riskScore >= 85;
  const severity: FraudCheckResult['severity'] = shouldLock
    ? 'CRITICAL'
    : riskScore >= 60
      ? 'HIGH'
      : reasons.length > 0
        ? 'MEDIUM'
        : 'LOW';

  return {
    riskScore,
    severity,
    shouldLock,
    requiresOtp: !params.ownershipVerified,
    reasons
  };
}
