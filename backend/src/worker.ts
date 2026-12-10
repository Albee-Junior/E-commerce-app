import { Worker, Queue } from 'bullmq';
import Redis from 'ioredis';
import { PrismaClient } from '@prisma/client';

const connection = new Redis(process.env.REDIS_URL || 'redis://localhost:6379', {
  maxRetriesPerRequest: null
});
const prisma = new PrismaClient();
export const reportQueue = new Queue('sales-reports', { connection });

export const emailWorker = new Worker(
  'email-notifications',
  async (job) => {
    console.log(`[EmailWorker] Dispatching '${job.name}' to ${job.data.email}`, job.data);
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
