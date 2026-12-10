import { createHash, timingSafeEqual } from 'node:crypto';
import type { FastifyInstance } from 'fastify';
import { extractWebhookInboundEvents } from '../clients/helius.js';
import type { AppConfig } from '../config.js';
import type { HaulDatabase } from '../db/database.js';
import { HttpError } from '../errors.js';

function sameSecret(left: unknown, right: string): boolean {
  if (typeof left !== 'string') return false;
  const a = Buffer.from(left);
  const b = Buffer.from(right);
  return a.length === b.length && timingSafeEqual(a, b);
}

export function registerWebhookRoutes(app: FastifyInstance, config: AppConfig, db: HaulDatabase): void {
  app.post('/v1/webhooks/helius', async (request, reply) => {
    if (!config.HELIUS_WEBHOOK_AUTH_HEADER) throw new HttpError(503, 'WEBHOOK_NOT_CONFIGURED', 'webhook authentication is not configured');
    const provided = request.headers.authorization ?? request.headers['x-helius-auth'];
    if (!sameSecret(provided, config.HELIUS_WEBHOOK_AUTH_HEADER)) throw new HttpError(401, 'INVALID_WEBHOOK_AUTH', 'webhook authentication failed');
    const payload = Array.isArray(request.body) ? request.body : [request.body];
    const transactions = payload.filter((item) => typeof item === 'object' && item !== null);
    let duplicate = transactions.length > 0;
    const processWebhook = db.db.transaction(() => {
      for (const tx of transactions) {
        const signature = typeof tx === 'object' && tx !== null && 'signature' in tx ? String(tx.signature) : createHash('sha256').update(JSON.stringify(tx)).digest('hex');
        const key = `helius:${signature}`;
        const inserted = db.db.prepare('INSERT OR IGNORE INTO webhook_events(event_key, payload_json) VALUES (?, ?)').run(key, JSON.stringify(tx));
        if (inserted.changes > 0) {
          duplicate = false;
          for (const event of extractWebhookInboundEvents([tx])) db.upsertInboundEvent(event);
        }
      }
    });
    processWebhook();
    reply.status(202).send({ accepted: true, duplicate });
  });
}
