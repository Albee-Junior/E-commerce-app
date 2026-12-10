import { Worker, Queue } from 'bullmq';
import Redis from 'ioredis';
import { PrismaClient } from '@prisma/client';
import { EmailEventType, renderCustomEmail } from './mailer';

const connection = new Redis(process.env.REDIS_URL || 'redis://localhost:6379', {
  maxRetriesPerRequest: null
});
const prisma = new PrismaClient();
export const reportQueue = new Queue('sales-reports', { connection });

export const emailWorker = new Worker(
  'email-notifications',
  async (job) => {
    const email = String(job.data.email || '');
    const eventType = (String(job.data.eventType || 'SIGNIN').toUpperCase() as EmailEventType);
    const rendered = renderCustomEmail(eventType, {
      recipientEmail: email,
      ...job.data
    });

    const webhookUrl = process.env.SMTP_WEBHOOK_URL || '';
    if (webhookUrl) {
      await fetch(webhookUrl, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          to: email,
          from: process.env.MAIL_FROM || 'security@verve.shop',
          subject: rendered.subject,
          html: rendered.bodyHtml,
          text: rendered.bodyPlain
        })
      });
    }

    console.log(`[EmailWorker] Dispatched '${eventType}' (${rendered.subject}) -> ${email}`);
    return { ok: true, subject: rendered.subject };
  },
  { connection }
);

export const reportWorker = new Worker(
  'sales-reports',
  async (job) => {
    const orders = await prisma.order.findMany({
      where: { createdAt: { gte: new Date(Date.now() - 86_400_000) } }
    });
    const revenue = orders.reduce((acc, o) => acc + o.totalAmount, 0);
    console.log(`[ReportWorker] Generated ${job.name}: ${orders.length} orders, $${revenue.toFixed(2)} revenue`);
    return { count: orders.length, revenue };
  },
  { connection }
);

console.log('Verve BullMQ workers running...');
