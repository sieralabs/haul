import { createHash, timingSafeEqual } from 'node:crypto';
import type { FastifyInstance } from 'fastify';
import { z } from 'zod';
import { extractWebhookInboundEvents } from '../clients/helius.js';
import type { AppConfig } from '../config.js';
import type { HaulDatabase } from '../db/database.js';
import { HttpError } from '../errors.js';
import type { RequireWalletSession } from '../http/session.js';
import type { HeliusWebhookRegistry } from '../services/webhookRegistry.js';
import { networkSchema, solanaAddressSchema } from '../util/validation.js';

function sameSecret(left: unknown, right: string): boolean {
  if (typeof left !== 'string') return false;
  const a = Buffer.from(left);
  const b = Buffer.from(right);
  return a.length === b.length && timingSafeEqual(a, b);
}

export function registerWebhookRoutes(app: FastifyInstance, config: AppConfig, db: HaulDatabase, registry: HeliusWebhookRegistry, requireWalletSession: RequireWalletSession): void {
  app.post('/v1/webhooks/subscriptions', async (request, reply) => {
    const body = z.object({
      walletAddress: solanaAddressSchema,
      network: networkSchema.default('mainnet'),
    }).parse(request.body);
    requireWalletSession(request, body.walletAddress, body.network);
    const result = registry.subscribe(body.walletAddress, body.network);
    reply.status(202).send({
      walletAddress: body.walletAddress,
      network: body.network,
      ...result,
    });
  });

  app.post('/v1/webhooks/helius', async (request, reply) => {
    if (!config.HELIUS_WEBHOOK_AUTH_HEADER) throw new HttpError(503, 'WEBHOOK_NOT_CONFIGURED', 'webhook authentication is not configured');
    const provided = request.headers.authorization ?? request.headers['x-helius-auth'];
    if (!sameSecret(provided, config.HELIUS_WEBHOOK_AUTH_HEADER)) throw new HttpError(401, 'INVALID_WEBHOOK_AUTH', 'webhook authentication failed');
    const query = z.object({ network: networkSchema.default('mainnet') }).parse(request.query ?? {});
    const payload = Array.isArray(request.body) ? request.body : [request.body];
    const transactions = payload.filter((item) => typeof item === 'object' && item !== null);
    let duplicate = transactions.length > 0;
    const processWebhook = db.db.transaction(() => {
      for (const tx of transactions) {
        const signature = typeof tx === 'object' && tx !== null && 'signature' in tx ? String(tx.signature) : createHash('sha256').update(JSON.stringify(tx)).digest('hex');
        const key = `helius:${signature}`;
        const inserted = db.insertWebhookEventIfAbsent(key, tx);
        if (inserted) {
          duplicate = false;
          for (const event of extractWebhookInboundEvents([tx])) db.upsertInboundEvent(event, query.network);
        }
      }
    });
    processWebhook();
    reply.status(202).send({ accepted: true, duplicate });
  });
}
