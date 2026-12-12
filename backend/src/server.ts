import Fastify, { FastifyInstance, LogController } from 'fastify';
import { ZodError } from 'zod';
import type { AppConfig } from './config.js';
import { CoinGeckoClient } from './clients/coingecko.js';
import { HeliusClient } from './clients/helius.js';
import { JupiterClient } from './clients/jupiter.js';
import { HaulDatabase } from './db/database.js';
import { HttpError } from './errors.js';
import { createSessionGuards } from './http/session.js';
import { registerActionRoutes } from './routes/actions.js';
import { registerStaticDocsRoutes } from './routes/docs.js';
import { registerInventoryRoutes } from './routes/inventory.js';
import { registerReceiptRoutes } from './routes/receipts.js';
import { registerSiwsRoutes } from './routes/siws.js';
import { registerWebhookRoutes } from './routes/webhooks.js';
import { ActionService } from './services/actions.js';
import { GenesisService } from './services/genesis.js';
import { InventoryService } from './services/inventory.js';
import { SiwsService } from './services/siws.js';
import { SkrService } from './services/skr.js';
import { SolanaService } from './services/solana.js';
import { HeliusWebhookRegistry } from './services/webhookRegistry.js';

export interface BackendServices {
  config: AppConfig;
  db: HaulDatabase;
  server: FastifyInstance;
}

export function buildServer(config: AppConfig, db = new HaulDatabase(config.DATABASE_PATH)): BackendServices {
  const app = Fastify({
    logger: config.NODE_ENV !== 'test',
    logController: new LogController({ disableRequestLogging: config.NODE_ENV === 'production' }),
    trustProxy: (config.TRUST_PROXY_CIDRS ?? '127.0.0.1,::1,172.18.0.0/16').split(',').map((cidr) => cidr.trim()).filter(Boolean),
  });
  const coingecko = new CoinGeckoClient(config);
  const helius = new HeliusClient(config);
  const jupiter = new JupiterClient(config);
  const solana = new SolanaService(config, helius);
  const inventory = new InventoryService(config, db, coingecko, helius, jupiter, solana);
  const actions = new ActionService(config, db, solana, jupiter, inventory);
  const genesis = new GenesisService(config);
  const siws = new SiwsService(config, db);
  const skr = new SkrService(config, coingecko);
  const webhookRegistry = new HeliusWebhookRegistry(config, db);
  const { requireWalletSession, optionalMatchingSession } = createSessionGuards(db);

  const rateBuckets = new Map<string, { count: number; resetAt: number }>();
  function consumeRateLimit(key: string, limit: number, windowMs: number): boolean {
    const now = Date.now();
    if (rateBuckets.size > 10_000) {
      for (const [bucketKey, bucket] of rateBuckets) {
        if (bucket.resetAt <= now) rateBuckets.delete(bucketKey);
      }
      while (rateBuckets.size > 10_000) {
        const oldest = rateBuckets.keys().next().value;
        if (oldest === undefined) break;
        rateBuckets.delete(oldest);
      }
    }
    const current = rateBuckets.get(key);
    if (!current || current.resetAt <= now) {
      rateBuckets.delete(key);
      rateBuckets.set(key, { count: 1, resetAt: now + windowMs });
      return true;
    }
    current.count += 1;
    return current.count <= limit;
  }

  app.addHook('onRequest', async (request) => {
    const rawPath = request.url.split('?')[0];
    let path = rawPath;
    try { path = decodeURIComponent(rawPath); } catch { path = rawPath; }
    const ip = request.ip || 'unknown';
    let limit: number | null = null;
    if (path === '/v1/prices') limit = 30;
    else if (path.startsWith('/v1/inventory/')) limit = 30;
    else if (path.startsWith('/v1/actions/')) limit = 20;
    else if (path.startsWith('/v1/siws/')) limit = 12;
    else if (path === '/v1/receipts' || path.startsWith('/v1/receipts/')) limit = 30;
    else if (path === '/v1/pins') limit = 20;
    else if (path.startsWith('/v1/skr/') || path.startsWith('/v1/genesis/') || path === '/v1/webhooks/subscriptions') limit = 20;
    if (limit !== null && !consumeRateLimit(`${ip}:${path.startsWith('/v1/actions/') ? 'actions' : path === '/v1/prices' ? 'prices' : path.startsWith('/v1/inventory/') ? 'inventory' : path.startsWith('/v1/siws/') ? 'siws' : path === '/v1/pins' ? 'pins' : (path === '/v1/receipts' || path.startsWith('/v1/receipts/')) ? 'receipts' : 'chain-reads'}`, limit, 60_000)) {
      throw new HttpError(429, 'RATE_LIMITED', 'too many requests from this client; retry shortly');
    }
  });

  app.addHook('onSend', async (_request, reply) => {
    reply.header('x-content-type-options', 'nosniff');
    reply.header('x-frame-options', 'DENY');
    reply.header('referrer-policy', 'no-referrer');
    reply.header('cache-control', 'no-store');
  });

  app.setErrorHandler((error, _request, reply) => {
    if (error instanceof ZodError) {
      reply.status(400).send({ error: { code: 'INVALID_REQUEST', message: 'request validation failed', details: error.issues } });
      return;
    }
    if (error instanceof HttpError) {
      reply.status(error.statusCode).send({ error: { code: error.code, message: error.message, details: error.details ?? null } });
      return;
    }
    const fastifyError = error as { statusCode?: number; code?: string; message?: string };
    if (typeof fastifyError.statusCode === 'number' && fastifyError.statusCode < 500) {
      reply.status(fastifyError.statusCode).send({ error: { code: fastifyError.code ?? 'BAD_REQUEST', message: fastifyError.message ?? 'bad request' } });
      return;
    }
    app.log.error(error);
    reply.status(500).send({ error: { code: 'INTERNAL_ERROR', message: 'internal server error' } });
  });

  app.get('/health', async () => ({
    ok: true,
    service: 'haul-backend',
    network: 'solana',
    coingeckoBudget: coingecko.dailyUsage,
    time: new Date().toISOString(),
  }));

  app.get('/v1/config/public', async () => ({
    domain: config.SIWS_DOMAIN,
    network: 'solana',
    mainnetEnabled: true,
    devnetEnabled: true,
    attribution: 'Data by CoinGecko API',
    skrMint: 'SKRbvo6Gf7GondiT3BbTfuRDPqLWei4j2Qy2NPGZhW3',
    sgtGroupAddress: 'GT22s89nU4iWFkNXj1Bw6uYhJJWDRPpShHt4Bk8f99Te',
  }));

  registerInventoryRoutes(app, {
    inventory,
    coingecko,
    genesis,
    skr,
    db,
    requireWalletSession,
    optionalMatchingSession,
  });
  registerActionRoutes(app, { actions, solana, db, requireWalletSession });
  registerReceiptRoutes(app, { actions, requireWalletSession, optionalMatchingSession });
  registerSiwsRoutes(app, siws);
  registerWebhookRoutes(app, config, db, webhookRegistry, requireWalletSession);
  registerStaticDocsRoutes(app);

  return { config, db, server: app };
}
