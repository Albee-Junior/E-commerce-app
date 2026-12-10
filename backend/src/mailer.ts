import { PrismaClient } from '@prisma/client';
import { Queue } from 'bullmq';

export type EmailEventType =
  | 'SIGNUP'
  | 'SIGNIN'
  | 'OTP'
  | 'ORDER_CONFIRMATION'
  | 'ORDER_ARRIVAL'
  | 'FRAUD_ALERT';

export function escapeHtml(raw: string): string {
  return raw
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

export interface RenderedEmail {
  subject: string;
  bodyPlain: string;
  bodyHtml: string;
}

function buildHtml(params: {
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
  const rows = params.metaRows
    .map(
      (r) =>
        `<tr><td style="padding:6px 0;color:#8b95a7;font-size:13px;">${escapeHtml(r.label)}</td><td style="padding:6px 0;color:#f3f5f8;font-size:13px;font-weight:600;text-align:right;">${escapeHtml(r.value)}</td></tr>`
    )
    .join('');

  const highlight =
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
    highlight,
    rows ? `<table style="width:100%;border-collapse:collapse;margin-top:12px;">${rows}</table>` : '',
    `<p style="margin:20px 0 0;padding-top:14px;border-top:1px solid #232d3d;font-size:12px;color:#727d91;">${escapeHtml(params.footerNote)}</p>`,
    '</div></body></html>'
  ].join('');
}

export function renderCustomEmail(
  eventType: EmailEventType,
  params: {
    recipientEmail: string;
    fullName?: string;
    otpCode?: string;
    purpose?: string;
    orderNumber?: string;
    totalFormatted?: string;
    paymentSummary?: string;
    trackingCode?: string;
    location?: string;
    stageTitle?: string;
    deviceFingerprint?: string;
    authMethod?: string;
    reason?: string;
    riskScore?: number;
    accountLocked?: boolean;
  }
): RenderedEmail {
  const name = params.fullName || 'Verve Member';

  switch (eventType) {
    case 'SIGNUP': {
      const subject = 'Welcome to Verve — Account Ownership & Loyalty Activated';
      const metaRows = [
        { label: 'Email', value: params.recipientEmail },
        { label: 'Authentication', value: params.authMethod || 'Email & Password' },
        { label: 'Starter Bonus', value: '+250 Loyalty Points' }
      ];
      return {
        subject,
        bodyPlain: `[VERVE] ${subject}\nHi ${name}, your Verve account is active.`,
        bodyHtml: buildHtml({
          badge: 'WELCOME TO VERVE',
          badgeColor: '#2EE6A6',
          headline: 'Your Verve Account Is Ready',
          greeting: `Hi ${name},`,
          summary: 'Welcome to Verve Multi-Tenant Luxury Commerce. Please confirm ownership with your 6-digit verification code.',
          metaRows,
          footerNote: 'If you did not create this account, trigger an emergency lock immediately.'
        })
      };
    }
    case 'SIGNIN': {
      const subject = `New Verve Sign-In (${params.authMethod || 'Verified Session'})`;
      const metaRows = [
        { label: 'Email', value: params.recipientEmail },
        { label: 'Method', value: params.authMethod || 'Password' },
        { label: 'Device ID', value: params.deviceFingerprint || 'unknown' },
        { label: 'Time (UTC)', value: new Date().toUTCString() }
      ];
      return {
        subject,
        bodyPlain: `[VERVE] ${subject}\nHello ${name}, new sign-in from device ${params.deviceFingerprint || 'unknown'}.`,
        bodyHtml: buildHtml({
          badge: 'SIGN-IN ALERT',
          badgeColor: '#4F7BFF',
          headline: 'New Sign-In Detected',
          greeting: `Hello ${name},`,
          summary: 'We recorded a sign-in to your Verve account. Review the session details below.',
          metaRows,
          footerNote: 'Not you? Freeze your account immediately via POST /api/auth/emergency-lock.'
        })
      };
    }
    case 'OTP': {
      const code = params.otpCode || '000000';
      const subject = `Your Verve Security Verification Code: ${code}`;
      const metaRows = [
        { label: 'Purpose', value: params.purpose || 'Account Ownership Verification' },
        { label: 'Recipient', value: params.recipientEmail },
        { label: 'Expires In', value: '5 Minutes' }
      ];
      return {
        subject,
        bodyPlain: `[VERVE] ${subject}\nVerification Code: ${code} (expires in 5 minutes).`,
        bodyHtml: buildHtml({
          badge: 'OWNERSHIP OTP',
          badgeColor: '#4F7BFF',
          headline: 'Confirm Account Ownership',
          greeting: `Hi ${name},`,
          summary: 'Enter this 6-digit code to prove ownership of your email or Google identity.',
          highlightLabel: '6-DIGIT VERIFICATION CODE',
          highlightValue: code,
          metaRows,
          footerNote: 'Never share this one-time passcode with anyone.'
        })
      };
    }
    case 'ORDER_CONFIRMATION': {
      const orderNum = params.orderNumber || 'VRV-ORDER';
      const subject = `Order Confirmed: ${orderNum}`;
      const metaRows = [
        { label: 'Order Number', value: orderNum },
        { label: 'Payment', value: params.paymentSummary || 'Verified' },
        { label: 'Total Charged', value: params.totalFormatted || '$0.00' },
        { label: 'Tracking Code', value: params.trackingCode || 'Pending' }
      ];
      return {
        subject,
        bodyPlain: `[VERVE] ${subject}\nOrder ${orderNum} confirmed. Total: ${params.totalFormatted || '$0.00'}.`,
        bodyHtml: buildHtml({
          badge: 'ORDER CONFIRMED',
          badgeColor: '#2EE6A6',
          headline: `Order ${orderNum} Confirmed`,
          greeting: `Thank you, ${name}!`,
          summary: 'Your payment authorization succeeded and your order is queued for admin settlement approval.',
          highlightLabel: 'TRACKING REFERENCE',
          highlightValue: params.trackingCode || orderNum,
          metaRows,
          footerNote: 'Track courier progress live in the Verve Orders Dashboard.'
        })
      };
    }
    case 'ORDER_ARRIVAL': {
      const orderNum = params.orderNumber || 'VRV-ORDER';
      const stage = params.stageTitle || 'Arrived';
      const subject = `Arrival Update: Order ${orderNum} (${stage})`;
      const metaRows = [
        { label: 'Order Number', value: orderNum },
        { label: 'Milestone', value: stage },
        { label: 'Location', value: params.location || 'Destination' }
      ];
      return {
        subject,
        bodyPlain: `[VERVE] ${subject}\nOrder ${orderNum} reached ${params.location || 'your destination'}.`,
        bodyHtml: buildHtml({
          badge: 'COURIER ARRIVAL',
          badgeColor: '#2EE6A6',
          headline: `Order ${orderNum} Arrival Update`,
          greeting: `Hi ${name},`,
          summary: `Your package has reached ${params.location || 'your destination'} (${stage}).`,
          metaRows,
          footerNote: 'Contact Fulfillment Concierge inside your order page for delivery support.'
        })
      };
    }
    case 'FRAUD_ALERT': {
      const subject = 'URGENT: Suspicious Activity & Fraud Shield Alert on Your Verve Account';
      const metaRows = [
        { label: 'Risk Score', value: `${params.riskScore ?? 90} / 100` },
        { label: 'Device ID', value: params.deviceFingerprint || 'unknown' },
        { label: 'Status', value: params.accountLocked ? 'LOCKED (Protected)' : 'MONITORED' },
        { label: 'Detected At', value: new Date().toUTCString() }
      ];
      return {
        subject,
        bodyPlain: `[VERVE FRAUD ALERT] ${params.reason || 'Suspicious activity detected.'}`,
        bodyHtml: buildHtml({
          badge: 'FRAUD SHIELD ALERT',
          badgeColor: '#FF5C6C',
          headline: params.accountLocked ? 'Account Locked for Protection' : 'Suspicious Activity Detected',
          greeting: `Security Notice for ${name},`,
          summary: params.reason || 'Unusual activity was intercepted by Verve Fraud Shield.',
          metaRows,
          footerNote: 'If this was unauthorized, keep your account locked and contact Platform Admin.'
        })
      };
    }
  }
}

export async function dispatchCustomEmail(opts: {
  prisma: PrismaClient;
  emailQueue: Queue;
  eventType: EmailEventType;
  recipientEmail: string;
  userId?: string | null;
  orderNumber?: string;
  params: Parameters<typeof renderCustomEmail>[1];
}): Promise<RenderedEmail> {
  const rendered = renderCustomEmail(opts.eventType, opts.params);
  let deliveryStatus = 'QUEUED';

  const resendKey = process.env.RESEND_API_KEY || '';
  const mailFrom = process.env.MAIL_FROM || 'security@verve.shop';

  if (resendKey) {
    try {
      const resp = await fetch('https://api.resend.com/emails', {
        method: 'POST',
        headers: {
          Authorization: `Bearer ${resendKey}`,
          'Content-Type': 'application/json'
        },
        body: JSON.stringify({
          from: mailFrom,
          to: [opts.recipientEmail],
          subject: rendered.subject,
          html: rendered.bodyHtml,
          text: rendered.bodyPlain
        })
      });
      if (resp.ok) deliveryStatus = 'SENT';
    } catch {
      // Keep QUEUED for worker retry
    }
  }

  await opts.prisma.emailDispatch
    .create({
      data: {
        userId: opts.userId ?? null,
        recipientEmail: opts.recipientEmail,
        eventType: opts.eventType,
        subject: rendered.subject,
        bodyPlain: rendered.bodyPlain,
        bodyHtml: rendered.bodyHtml,
        orderNumber: opts.orderNumber ?? null,
        deliveryStatus
      }
    })
    .catch(() => null);

  await opts.emailQueue
    .add(opts.eventType.toLowerCase(), {
      email: opts.recipientEmail,
      eventType: opts.eventType,
      subject: rendered.subject,
      bodyHtml: rendered.bodyHtml,
      bodyPlain: rendered.bodyPlain
    })
    .catch(() => null);

  return rendered;
}
