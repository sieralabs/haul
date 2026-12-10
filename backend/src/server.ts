import { createHash, timingSafeEqual } from 'node:crypto';
import Fastify, { FastifyInstance, FastifyRequest } from 'fastify';
import { z, ZodError } from 'zod';
import type { AppConfig } from './config.js';
import { CoinGeckoClient } from './clients/coingecko.js';
import { HeliusClient, extractInboundEvents, extractWebhookInboundEvents } from './clients/helius.js';
import { JupiterClient } from './clients/jupiter.js';
import { HaulDatabase } from './db/database.js';
import { HttpError } from './errors.js';
import { networkSchema, solanaAddressSchema, signatureSchema } from './util/validation.js';
import { ActionService } from './services/actions.js';
import { GenesisService } from './services/genesis.js';
import { InventoryService } from './services/inventory.js';
import { SiwsService } from './services/siws.js';
import { SkrService } from './services/skr.js';
import { SolanaService } from './services/solana.js';

const mintListSchema = z.array(solanaAddressSchema).min(1).max(100);

function bearerToken(request: FastifyRequest): string | null {
  const header = request.headers.authorization;
  if (!header?.startsWith('Bearer ')) return null;
  return header.slice('Bearer '.length).trim() || null;
}

function tokenHash(token: string): string {
  return createHash('sha256').update(token).digest('hex');
}

function sameSecret(left: unknown, right: string): boolean {
  if (typeof left !== 'string') return false;
  const a = Buffer.from(left);
  const b = Buffer.from(right);
  return a.length === b.length && timingSafeEqual(a, b);
}

export interface BackendServices {
  config: AppConfig;
  db: HaulDatabase;
  server: FastifyInstance;
}

export function buildServer(config: AppConfig, db = new HaulDatabase(config.DATABASE_PATH)): BackendServices {
  const app = Fastify({
    logger: config.NODE_ENV !== 'test',
    disableRequestLogging: config.NODE_ENV === 'production',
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

  function requireWalletSession(request: FastifyRequest, walletAddress: string, network?: string): void {
    const token = bearerToken(request);
    const session = token ? db.sessionFor(tokenHash(token)) : null;
    if (!session) throw new HttpError(401, 'SIWS_REQUIRED', 'sign in with the wallet before changing wallet-owned state');
    if (session.walletAddress !== walletAddress) throw new HttpError(403, 'SESSION_WALLET_MISMATCH', 'authenticated wallet does not match the requested wallet');
    if (network && session.network !== network) throw new HttpError(403, 'SESSION_NETWORK_MISMATCH', 'authenticated session does not match the requested network');
  }


  function optionalMatchingSession(request: FastifyRequest, walletAddress: string, network?: string): boolean {
    const token = bearerToken(request);
    const session = token ? db.sessionFor(tokenHash(token)) : null;
    return Boolean(session && session.walletAddress === walletAddress && (!network || session.network === network));
  }

  function hideWalletOnlyInventoryState<T>(payload: T): T {
    const value = payload as { accounts?: Array<Record<string, unknown>> };
    if (!value || !Array.isArray(value.accounts)) return payload;
    const accounts: Array<Record<string, unknown>> = value.accounts.map((account) => {
      if (account.exclusionReason !== 'pinned by user') return { ...account, pinned: false };
      if (account.nftLike === true) return { ...account, pinned: false, excluded: true, exclusionReason: 'NFT-like holding is excluded' };
      if (account.state === 'frozen') return { ...account, pinned: false, excluded: true, exclusionReason: 'frozen account' };
      return { ...account, pinned: false, excluded: false, exclusionReason: null };
    });
    const reclaimableLamports = accounts
      .filter((account) => account.excluded !== true && account.state !== 'frozen')
      .reduce((sum, account) => sum + Number(account.lamports ?? 0), 0);
    return { ...value, accounts, reclaimableLamports, reclaimableSol: reclaimableLamports / 1_000_000_000 } as T;
  }

  const rateBuckets = new Map<string, { count: number; resetAt: number }>();
  const activeSubmissions = new Set<string>();
  function consumeRateLimit(key: string, limit: number, windowMs: number): boolean {
    const now = Date.now();
    const current = rateBuckets.get(key);
    if (!current || current.resetAt <= now) {
      rateBuckets.set(key, { count: 1, resetAt: now + windowMs });
      return true;
    }
    current.count += 1;
    return current.count <= limit;
  }

  app.addHook('onRequest', async (request) => {
    const path = request.url.split('?')[0];
    const ip = request.ip || 'unknown';
    let limit: number | null = null;
    if (path === '/v1/prices') limit = 30;
    else if (path.startsWith('/v1/inventory/')) limit = 30;
    else if (path.startsWith('/v1/actions/')) limit = 20;
    else if (path.startsWith('/v1/siws/')) limit = 12;
    else if (path.startsWith('/v1/receipts/')) limit = 30;
    else if (path.startsWith('/v1/skr/') || path.startsWith('/v1/genesis/')) limit = 20;
    if (limit !== null && !consumeRateLimit(`${ip}:${path.startsWith('/v1/actions/') ? 'actions' : path === '/v1/prices' ? 'prices' : path.startsWith('/v1/inventory/') ? 'inventory' : path.startsWith('/v1/siws/') ? 'siws' : path.startsWith('/v1/receipts/') ? 'receipts' : 'chain-reads'}`, limit, 60_000)) {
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

  app.get('/v1/inventory/:address', async (request) => {
    const params = z.object({ address: solanaAddressSchema }).parse(request.params);
    const query = z.object({ network: networkSchema.default('mainnet'), watch: z.coerce.boolean().default(false) }).parse(request.query);
    const result = await inventory.inventory(params.address, query.network, query.watch);
    return optionalMatchingSession(request, params.address, query.network) ? result : hideWalletOnlyInventoryState(result);
  });

  app.get('/v1/inventory/:address/snapshot', async (request) => {
    const params = z.object({ address: solanaAddressSchema }).parse(request.params);
    const query = z.object({ network: networkSchema.default('mainnet') }).parse(request.query);
    const snapshot = inventory.latestSnapshot(params.address, query.network);
    if (!snapshot) throw new HttpError(404, 'SNAPSHOT_NOT_FOUND', 'no cached inventory snapshot exists');
    return optionalMatchingSession(request, params.address, query.network) ? snapshot : hideWalletOnlyInventoryState(snapshot);
  });

  app.get('/v1/prices', async (request) => {
    const query = z.object({ mints: z.string().min(1) }).parse(request.query);
    const mints = mintListSchema.parse(query.mints.split(',').map((mint) => mint.trim()).filter(Boolean));
    const prices = await coingecko.tokenPrices(mints);
    return {
      network: 'solana',
      attribution: 'Data by CoinGecko API',
      prices: Object.fromEntries([...prices.entries()].map(([mint, price]) => [mint, price])),
      fetchedAt: new Date().toISOString(),
    };
  });

  app.post('/v1/pins', async (request) => {
    const body = z.object({
      walletAddress: solanaAddressSchema,
      mint: solanaAddressSchema,
      pinned: z.boolean(),
    }).parse(request.body);
    requireWalletSession(request, body.walletAddress);
    db.setPin(body.walletAddress, body.mint, body.pinned);
    return { walletAddress: body.walletAddress, mint: body.mint, pinned: body.pinned };
  });

  app.post('/v1/actions/burn-close/prepare', async (request) => {
    const body = z.object({
      owner: solanaAddressSchema,
      network: networkSchema.default('mainnet'),
      tokenAccounts: z.array(solanaAddressSchema).min(1).max(12),
      allowNonZeroBurn: z.boolean().default(false),
    }).parse(request.body);
    requireWalletSession(request, body.owner, body.network);
    return actions.prepareBurnClose(body);
  });

  app.post('/v1/actions/sell/quote', async (request) => {
    const body = z.object({
      owner: solanaAddressSchema,
      mint: solanaAddressSchema,
      amountRaw: z.string().regex(/^\d+$/),
    }).parse(request.body);
    requireWalletSession(request, body.owner);
    return actions.sellQuote(body.owner, body.mint, body.amountRaw);
  });

  app.post('/v1/actions/sell/prepare', async (request) => {
    const body = z.object({
      owner: solanaAddressSchema,
      network: networkSchema.default('mainnet'),
      mint: solanaAddressSchema,
      amountRaw: z.string().regex(/^\d+$/),
      tokenAccount: solanaAddressSchema,
    }).parse(request.body);
    requireWalletSession(request, body.owner, body.network);
    return actions.prepareSell(body.owner, body.mint, body.amountRaw, body.network, body.tokenAccount);
  });


  app.post('/v1/actions/submit', async (request) => {
    const body = z.object({
      owner: solanaAddressSchema,
      network: networkSchema.default('mainnet'),
      transactionBase64: z.string().min(64).max(14_000),
    }).parse(request.body);
    requireWalletSession(request, body.owner, body.network);
    const expectedSignature = solana.validateOwnerSignedTransaction(body.transactionBase64, body.owner);
    if (activeSubmissions.has(expectedSignature)) throw new HttpError(409, 'SUBMISSION_IN_PROGRESS', 'this signed transaction is already being submitted');
    activeSubmissions.add(expectedSignature);
    try {
    const existing = db.submittedTransaction(expectedSignature);
    if (existing && existing.walletAddress !== body.owner) {
      throw new HttpError(409, 'SUBMIT_IDENTITY_CONFLICT', 'transaction signature is already bound to a different wallet');
    }
    if (existing && existing.network !== body.network) {
      if (existing.authoritative) {
        throw new HttpError(409, 'SUBMIT_NETWORK_CONFLICT', 'transaction signature is already bound to another network');
      }
      let originalNetworkHasTransaction = false;
      try {
        originalNetworkHasTransaction = await solana.transactionExists(expectedSignature, existing.network);
      } catch {
        throw new HttpError(409, 'SUBMIT_NETWORK_UNCERTAIN', 'the earlier network submission could not be checked; retry before changing networks');
      }
      if (originalNetworkHasTransaction) {
        db.markSubmittedTransactionAuthoritative(expectedSignature, existing.walletAddress, existing.network);
        throw new HttpError(409, 'SUBMIT_NETWORK_CONFLICT', 'transaction signature is already present on another network');
      }
      if (db.getReceipt(expectedSignature)) {
        throw new HttpError(409, 'SUBMIT_NETWORK_CONFLICT', 'a receipt is already bound to the earlier network');
      }
      if (!db.rebindProvisionalSubmittedTransaction(expectedSignature, body.owner, body.network)) {
        throw new HttpError(409, 'SUBMIT_NETWORK_CONFLICT', 'transaction signature is already bound to another network');
      }
    }
    if (!existing) db.recordSubmittedTransaction(expectedSignature, body.owner, body.network, false);
    let signature: string;
    try {
      signature = await solana.submitTransaction(body.transactionBase64, body.network);
    } catch (error) {
      let transactionVisible: boolean | null = null;
      try {
        transactionVisible = await solana.transactionExists(expectedSignature, body.network);
      } catch {
        transactionVisible = null;
      }
      if (transactionVisible) {
        db.markSubmittedTransactionAuthoritative(expectedSignature, body.owner, body.network);
        return { signature: expectedSignature, network: body.network };
      }
      if (transactionVisible === false) {
        db.clearProvisionalSubmittedTransaction(expectedSignature, body.owner, body.network);
      }
      throw error;
    }
    if (signature !== expectedSignature) {
      db.clearProvisionalSubmittedTransaction(expectedSignature, body.owner, body.network);
      throw new HttpError(409, 'SUBMIT_SIGNATURE_MISMATCH', 'submitted transaction signature did not match the signed payload');
    }
    db.markSubmittedTransactionAuthoritative(expectedSignature, body.owner, body.network);
    return { signature, network: body.network };
    } finally {
      activeSubmissions.delete(expectedSignature);
    }
  });

  app.post('/v1/receipts', async (request) => {
    const body = z.object({
      signature: signatureSchema,
      owner: solanaAddressSchema,
      network: networkSchema.default('mainnet'),
      action: z.enum(['burn-close', 'sell']).default('burn-close'),
      accountsClosed: z.array(solanaAddressSchema).default([]),
      retainedHoldings: z.array(solanaAddressSchema).default([]),
      grossReclaimLamports: z.number().int().nonnegative().optional(),
    }).parse(request.body);
    requireWalletSession(request, body.owner, body.network);
    return actions.recordReceipt(body);
  });

  app.get('/v1/receipts/:signature', async (request) => {
    const params = z.object({ signature: signatureSchema }).parse(request.params);
    z.object({ owner: solanaAddressSchema.optional(), network: networkSchema.default('mainnet').optional() }).parse(request.query);
    const stored = actions.getReceipt(params.signature);
    if (!stored) throw new HttpError(404, 'RECEIPT_NOT_FOUND', 'receipt is not recorded');
    if (optionalMatchingSession(request, stored.walletAddress, stored.network)) return actions.refreshReceipt(params.signature);
    return { ...stored, retainedHoldings: [] };
  });

  app.post('/v1/siws/nonce', async (request) => {
    const body = z.object({ walletAddress: solanaAddressSchema, network: networkSchema.default('mainnet') }).parse(request.body);
    return siws.issueNonce(body.walletAddress, body.network);
  });

  app.post('/v1/siws/verify', async (request) => {
    const body = z.object({
      nonce: z.string().min(12),
      walletAddress: solanaAddressSchema,
      signedMessageBase64: z.string().optional(),
      signatureBase64: z.string().min(16),
    }).parse(request.body);
    return siws.verify(body);
  });

  app.get('/v1/genesis/:address', async (request) => {
    const params = z.object({ address: solanaAddressSchema }).parse(request.params);
    return genesis.lane(params.address);
  });

  app.get('/v1/skr/:address', async (request) => {
    const params = z.object({ address: solanaAddressSchema }).parse(request.params);
    return skr.panel(params.address);
  });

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

  return { config, db, server: app };
}
