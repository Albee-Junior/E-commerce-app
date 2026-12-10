import { CurrencyCode, EmailDispatchRecord, EmailEventType, Order } from '../types';
import { formatMoney } from '../data/seedData';
import { randomHex } from './securityEngine';

export function escapeHtml(raw: string): string {
  return raw
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

function buildHtmlEnvelope(params: {
  badge: string;
  badgeColor: string;
  headline: string;
  greeting: string;
  summary: string;
  highlightLabel?: string;
  highlightValue?: string;
  metaRows: { label: string; value: string }[];
  footerNote: string;
}): string {
  const safeMeta = params.metaRows
    .map(
      (r) =>
        `<tr><td style="padding:6px 0;color:#8b95a7;font-size:13px;">${escapeHtml(r.label)}</td><td style="padding:6px 0;color:#f3f5f8;font-size:13px;font-weight:600;text-align:right;">${escapeHtml(r.value)}</td></tr>`
    )
    .join('');

  const highlightBlock =
    params.highlightLabel && params.highlightValue
      ? `<div style="margin:18px 0;padding:16px;border-radius:14px;background:#131923;border:1px solid #263143;text-align:center;">
          <div style="font-size:11px;letter-spacing:1.4px;text-transform:uppercase;color:#8b95a7;">${escapeHtml(params.highlightLabel)}</div>
          <div style="margin-top:6px;font-size:26px;font-weight:800;letter-spacing:4px;color:#ffffff;font-family:monospace;">${escapeHtml(params.highlightValue)}</div>
        </div>`
      : '';

  return [
    '<!doctype html><html><body style="margin:0;padding:24px;background:#0a0d12;color:#f3f5f8;font-family:Inter,Arial,sans-serif;">',
    '<div style="max-width:560px;margin:0 auto;background:#0f141c;border:1px solid #232d3d;border-radius:20px;padding:28px;">',
    `<div style="display:inline-block;padding:4px 10px;border-radius:999px;background:${escapeHtml(params.badgeColor)};color:#0a0d12;font-size:11px;font-weight:800;letter-spacing:1px;">${escapeHtml(params.badge)}</div>`,
    `<h1 style="margin:14px 0 8px;font-size:22px;line-height:1.25;">${escapeHtml(params.headline)}</h1>`,
    `<p style="margin:0 0 10px;font-size:14px;color:#cfd6e3;">${escapeHtml(params.greeting)}</p>`,
    `<p style="margin:0 0 14px;font-size:14px;line-height:1.55;color:#9aa5b8;">${escapeHtml(params.summary)}</p>`,
    highlightBlock,
    metaRowsTable(safeMeta),
    `<p style="margin:20px 0 0;padding-top:14px;border-top:1px solid #232d3d;font-size:12px;color:#727d91;">${escapeHtml(params.footerNote)}</p>`,
    '</div></body></html>'
  ].join('');
}

function metaRowsTable(rowsHtml: string): string {
  if (!rowsHtml) return '';
  return `<table style="width:100%;border-collapse:collapse;margin-top:12px;">${rowsHtml}</table>`;
}

function buildRecord(
  recipientEmail: string,
  eventType: EmailEventType,
  subject: string,
  badge: string,
  badgeColor: string,
  headline: string,
  greeting: string,
  summary: string,
  metaRows: { label: string; value: string }[],
  footerNote: string,
  options?: { highlightLabel?: string; highlightValue?: string; orderNumber?: string; deliveryStatus?: 'SENT' | 'BLOCKED' | 'QUEUED' }
): EmailDispatchRecord {
  const now = Date.now();
  const bodyPlain = [
    `[VERVE] ${subject}`,
    '',
    greeting,
    '',
    summary,
    options?.highlightLabel && options?.highlightValue
      ? `\n${options.highlightLabel}: ${options.highlightValue}\n`
      : '',
    ...metaRows.map((r) => `- ${r.label}: ${r.value}`),
    '',
    footerNote
  ]
    .filter(Boolean)
    .join('\n');

  const bodyHtml = buildHtmlEnvelope({
    badge,
    badgeColor,
    headline,
    greeting,
    summary,
    highlightLabel: options?.highlightLabel,
    highlightValue: options?.highlightValue,
    metaRows,
    footerNote
  });

  return {
    id: `eml_${now}_${randomHex(4)}`,
    recipientEmail,
    eventType,
    subject,
    previewText: summary.slice(0, 120),
    headline,
    greeting,
    summary,
    highlightLabel: options?.highlightLabel,
    highlightValue: options?.highlightValue,
    metaRows,
    bodyPlain,
    bodyHtml,
    orderNumber: options?.orderNumber,
    deliveryStatus: options?.deliveryStatus ?? 'SENT',
    isRead: false,
    createdAt: now
  };
}

export function buildSignupEmail(params: {
  email: string;
  fullName: string;
  authProvider: 'PASSWORD' | 'GOOGLE';
  role: string;
}): EmailDispatchRecord {
  return buildRecord(
    params.email,
    'SIGNUP',
    'Welcome to Verve — Account Ownership & Loyalty Activated',
    'WELCOME TO VERVE',
    '#2EE6A6',
    'Your Verve Account Is Active',
    `Hi ${params.fullName},`,
    `Welcome to Verve Multi-Tenant Luxury Commerce. Your ${params.authProvider === 'GOOGLE' ? 'Google-verified' : 'registered'} ${params.role.toLowerCase()} profile is live with +250 starter loyalty points.`,
    [
      { label: 'Account Email', value: params.email },
      { label: 'Sign-Up Method', value: params.authProvider === 'GOOGLE' ? 'Google Identity + Ownership Check' : 'Password + OTP' },
      { label: 'Account Role', value: params.role }
    ],
    'If you did not create this Verve account, freeze access immediately inside your Security Inbox.'
  );
}

export function buildSigninEmail(params: {
  email: string;
  fullName: string;
  method: 'PASSWORD' | 'GOOGLE';
  deviceFingerprint: string;
  recognizedDevice: boolean;
}): EmailDispatchRecord {
  return buildRecord(
    params.email,
    'SIGNIN',
    `New Verve Sign-In (${params.method === 'GOOGLE' ? 'Google Auth' : 'Password'})`,
    params.recognizedDevice ? 'TRUSTED SIGN-IN' : 'NEW DEVICE SIGN-IN',
    params.recognizedDevice ? '#4F7BFF' : '#F5A623',
    'Account Sign-In Notification',
    `Hello ${params.fullName},`,
    params.recognizedDevice
      ? 'We noticed a verified sign-in to your Verve account from your trusted browser session.'
      : 'A sign-in occurred from a new device fingerprint. An ownership verification challenge was issued for your protection.',
    [
      { label: 'Authentication', value: params.method === 'GOOGLE' ? 'Google OAuth / Ownership Verified' : 'Email & Salted Hash' },
      { label: 'Device ID', value: params.deviceFingerprint },
      { label: 'Timestamp', value: new Date().toUTCString() }
    ],
    'Not you? Open Security Inbox → Emergency Lock to revoke active sessions immediately.'
  );
}

export function buildOtpEmail(params: {
  email: string;
  fullName: string;
  otpCode: string;
  purpose: string;
}): EmailDispatchRecord {
  return buildRecord(
    params.email,
    'OTP',
    `Your Verve Security Verification Code: ${params.otpCode}`,
    'OWNERSHIP OTP',
    '#4F7BFF',
    'Confirm Account Ownership',
    `Hi ${params.fullName || 'Verve Member'},`,
    'Enter this 6-digit one-time verification code to prove ownership of your email and Google identity. It expires in 5 minutes and allows up to 5 attempts.',
    [
      { label: 'Verification Purpose', value: params.purpose },
      { label: 'Recipient', value: params.email },
      { label: 'Validity Window', value: '5 Minutes' }
    ],
    'Never share this code with anyone—Verve support will never ask for your 6-digit OTP.',
    { highlightLabel: '6-DIGIT VERIFICATION CODE', highlightValue: params.otpCode }
  );
}

export function buildOrderConfirmationEmail(params: {
  email: string;
  fullName: string;
  order: Order;
  currency: CurrencyCode;
}): EmailDispatchRecord {
  return buildRecord(
    params.email,
    'ORDER_CONFIRMATION',
    `Order Confirmed: ${params.order.orderNumber}`,
    'ORDER CONFIRMED',
    '#2EE6A6',
    `Order ${params.order.orderNumber} Received`,
    `Thank you, ${params.fullName}!`,
    'Your payment has been authorized and queued for platform settlement approval. We will notify you as soon as your courier dispatches.',
    [
      { label: 'Order Number', value: params.order.orderNumber },
      { label: 'Items', value: params.order.itemsSummary },
      { label: 'Payment', value: `${params.order.paymentBrand} •••• ${params.order.paymentLast4}` },
      { label: 'Total Charged', value: formatMoney(params.order.totalAmount, params.currency) },
      { label: 'Tracking Code', value: params.order.trackingCode },
      { label: 'Delivery To', value: params.order.shippingAddress }
    ],
    'View live courier milestones anytime inside your Orders Dashboard.',
    {
      highlightLabel: 'TRACKING REFERENCE',
      highlightValue: params.order.trackingCode,
      orderNumber: params.order.orderNumber
    }
  );
}

export function buildOrderArrivalEmail(params: {
  email: string;
  fullName: string;
  order: Order;
  stageTitle: string;
  location: string;
}): EmailDispatchRecord {
  const delivered = params.order.status === 'DELIVERED' || params.stageTitle.toLowerCase().includes('delivered');
  return buildRecord(
    params.email,
    'ORDER_ARRIVAL',
    delivered
      ? `Arrived: Order ${params.order.orderNumber} Has Been Delivered`
      : `Arrival Update: ${params.order.orderNumber} (${params.stageTitle})`,
    delivered ? 'PACKAGE DELIVERED' : 'COURIER ARRIVAL UPDATE',
    '#2EE6A6',
    delivered ? 'Your Verve Package Has Arrived' : `Courier Milestone: ${params.stageTitle}`,
    `Hi ${params.fullName},`,
    delivered
      ? `Great news! Order ${params.order.orderNumber} has arrived at ${params.location}.`
      : `Your shipment ${params.order.orderNumber} reached ${params.location} (${params.stageTitle}).`,
    [
      { label: 'Order Number', value: params.order.orderNumber },
      { label: 'Carrier', value: params.order.carrier },
      { label: 'Milestone', value: params.stageTitle },
      { label: 'Location', value: params.location }
    ],
    'Need assistance with your delivery? Reply inside the Fulfillment Concierge chat for instant support.',
    { orderNumber: params.order.orderNumber }
  );
}

export function buildFraudAlertEmail(params: {
  email: string;
  fullName: string;
  reason: string;
  riskScore: number;
  deviceFingerprint: string;
  accountLocked: boolean;
}): EmailDispatchRecord {
  return buildRecord(
    params.email,
    'FRAUD_ALERT',
    'URGENT: Suspicious Activity & Fraud Shield Alert on Your Verve Account',
    'FRAUD SHIELD ALERT',
    '#FF5C6C',
    params.accountLocked ? 'Account Locked for Your Protection' : 'Suspicious Activity Detected',
    `Security Notice for ${params.fullName || params.email},`,
    params.reason,
    [
      { label: 'Fraud Risk Score', value: `${params.riskScore} / 100` },
      { label: 'Device Fingerprint', value: params.deviceFingerprint },
      { label: 'Account Status', value: params.accountLocked ? 'LOCKED (Protected)' : 'MONITORED' },
      { label: 'Detected At', value: new Date().toUTCString() }
    ],
    'If this activity was unauthorized, keep your account locked and contact Platform Admin or reset your password immediately.'
  );
}
