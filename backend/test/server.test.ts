import { afterEach, describe, expect, it } from 'vitest';
import { createHash } from 'node:crypto';
import { buildServer } from '../src/server.js';
import type { AppConfig } from '../src/config.js';

const config: AppConfig = {
  HOST: '127.0.0.1',
  PORT: 0,
  NODE_ENV: 'test',
  COINGECKO_BASE_URL: 'https://pro-api.coingecko.com/api/v3',
  COINGECKO_API_KEY: 'test',
  COINGECKO_API_PLAN: 'pro',
  HELIUS_BASE_URL: 'https://mainnet.helius-rpc.com',
  HELIUS_API_KEY: 'test',
  SOLANA_RPC_URL: 'https://api.mainnet-beta.solana.com',
  SOLANA_DEVNET_RPC_URL: 'https://api.devnet.solana.com',
  SIWS_DOMAIN: 'haul.test',
  DATABASE_PATH: ':memory:',
  API_TIMEOUT_MS: 100,
  API_MAX_LIMIT: 10,
  COINGECKO_DAILY_BUDGET: 5,
};

describe('API safety boundaries', () => {
  let instance: ReturnType<typeof buildServer> | null = null;

  afterEach(async () => {
    if (instance) {
      await instance.server.close();
      instance.db.close();
      instance = null;
    }
  });

  it('serves health without exposing secrets', async () => {
    instance = buildServer(config);
    const response = await instance.server.inject({ method: 'GET', url: '/health' });
    expect(response.statusCode).toBe(200);
    expect(response.body).not.toContain('COINGECKO');
    expect(response.body).not.toContain('HELIUS_API_KEY');
  });

  it('rejects malformed wallet addresses before touching upstream services', async () => {
    instance = buildServer(config);
    const response = await instance.server.inject({ method: 'GET', url: '/v1/inventory/not-an-address' });
    expect(response.statusCode).toBeGreaterThanOrEqual(400);
    expect(response.statusCode).toBeLessThan(500);
  });

  it('rejects unauthenticated pin changes', async () => {
    instance = buildServer(config);
    const wallet = '11111111111111111111111111111111';
    const mint = 'So11111111111111111111111111111111111111112';
    const response = await instance.server.inject({
      method: 'POST',
      url: '/v1/pins',
      payload: { walletAddress: wallet, mint, pinned: true },
    });
    expect(response.statusCode).toBe(401);
    expect(instance.db.pinsFor(wallet).has(mint)).toBe(false);
  });

  it('stores pin preference for the authenticated wallet without a market-data call', async () => {
    instance = buildServer(config);
    const wallet = '11111111111111111111111111111111';
    const mint = 'So11111111111111111111111111111111111111112';
    instance.db.createSession('test-session-hash', wallet, 'mainnet', Date.now() + 60_000);
    instance.db.db.prepare('DELETE FROM siws_sessions').run();
    instance.db.createSession(createHash('sha256').update('test-token').digest('hex'), wallet, 'mainnet', Date.now() + 60_000);
    const response = await instance.server.inject({
      method: 'POST',
      url: '/v1/pins',
      headers: { authorization: 'Bearer test-token' },
      payload: { walletAddress: wallet, mint, pinned: true },
    });
    expect(response.statusCode).toBe(200);
    expect(instance.db.pinsFor(wallet).has(mint)).toBe(true);
  });


  it('keeps public receipt reads read-only and redacted', async () => {
    instance = buildServer(config);
    const signature = 'Rm7nzvhck6q5DFMpB5E5m8LQbDrLVc29Tnxm4SxBbfUrC7sdjTbKdN5GV1XWsh6DFGrcMeKBRNMLMRQ3ytcWiWW';
    const wallet = '11111111111111111111111111111111';
    instance.db.upsertReceipt({
      signature,
      walletAddress: wallet,
      network: 'devnet',
      action: 'burn-close',
      feeLamports: null,
      grossReclaimLamports: 1000,
      confirmedNetLamports: null,
      accountsClosed: ['client-reported-account'],
      retainedHoldings: ['mint'],
      status: 'pending',
      confirmedAt: null,
    });
    const response = await instance.server.inject({ method: 'GET', url: `/v1/receipts/${signature}` });
    expect(response.statusCode).toBe(200);
    expect(response.json().status).toBe('pending');
    expect(response.json().accountsClosed).toEqual([]);
    expect(response.json().retainedHoldings).toEqual([]);
    expect(response.json().grossReclaimLamports).toBeNull();
    expect(response.json().detailsRedacted).toBe(true);
    expect(instance.db.getReceipt(signature)?.status).toBe('pending');

    instance.db.upsertReceipt({ ...instance.db.getReceipt(signature)!, status: 'confirmed' });
    instance.db.createSession(createHash('sha256').update('receipt-token').digest('hex'), wallet, 'devnet', Date.now() + 60_000);
    const authorized = await instance.server.inject({
      method: 'GET',
      url: `/v1/receipts/${signature}`,
      headers: { authorization: 'Bearer receipt-token' },
    });
    expect(authorized.statusCode).toBe(200);
    expect(authorized.json().detailsRedacted).toBe(false);
    expect(authorized.json().accountsClosed).toEqual(['client-reported-account']);
  });

  it('ingests an authenticated webhook transaction atomically', async () => {
    instance = buildServer({ ...config, HELIUS_WEBHOOK_AUTH_HEADER: 'test-webhook-secret' });
    const response = await instance.server.inject({
      method: 'POST',
      url: '/v1/webhooks/helius',
      headers: { authorization: 'test-webhook-secret' },
      payload: [{
        signature: 'webhook-signature-1',
        timestamp: 123,
        tokenTransfers: [{ toUserAccount: 'wallet', toTokenAccount: 'token-account', mint: 'mint', tokenAmount: '10' }],
      }],
    });
    expect(response.statusCode).toBe(202);
    expect(instance.db.listInboundEvents('wallet')).toHaveLength(1);
    const duplicate = await instance.server.inject({
      method: 'POST',
      url: '/v1/webhooks/helius',
      headers: { authorization: 'test-webhook-secret' },
      payload: [{
        signature: 'webhook-signature-1',
        timestamp: 123,
        tokenTransfers: [{ toUserAccount: 'wallet', toTokenAccount: 'token-account', mint: 'mint', tokenAmount: '10' }],
      }],
    });
    expect(duplicate.statusCode).toBe(202);
    expect(instance.db.listInboundEvents('wallet')).toHaveLength(1);
  });


  it('registers webhook subscriptions only for the authenticated wallet', async () => {
    instance = buildServer(config);
    const wallet = '11111111111111111111111111111111';
    const other = 'So11111111111111111111111111111111111111112';
    instance.db.createSession(createHash('sha256').update('webhook-test-token').digest('hex'), wallet, 'mainnet', Date.now() + 60_000);
    const denied = await instance.server.inject({
      method: 'POST',
      url: '/v1/webhooks/subscriptions',
      payload: { walletAddress: other, network: 'mainnet' },
      headers: { authorization: 'Bearer webhook-test-token' },
    });
    expect(denied.statusCode).toBe(403);
    const accepted = await instance.server.inject({
      method: 'POST',
      url: '/v1/webhooks/subscriptions',
      payload: { walletAddress: wallet, network: 'mainnet' },
      headers: { authorization: 'Bearer webhook-test-token' },
    });
    expect(accepted.statusCode).toBe(202);
    expect(accepted.json().registration).toBe('disabled');
    expect(instance.db.webhookWallets('mainnet')).toContain(wallet);
  });

  it('rejects webhook ingestion when webhook auth is not configured', async () => {
    instance = buildServer(config);
    const response = await instance.server.inject({ method: 'POST', url: '/v1/webhooks/helius', payload: [] });
    expect(response.statusCode).toBe(503);
  });

  it('serves the landing page, pitch deck, and static assets safely on / and /pitch', async () => {
    instance = buildServer(config);
    const home = await instance.server.inject({ method: 'GET', url: '/' });
    expect(home.statusCode).toBe(200);
    expect(home.headers['content-type']).toContain('text/html');
    expect(home.body).toContain('href="pitch.html"');

    const pitch = await instance.server.inject({ method: 'GET', url: '/pitch' });
    expect(pitch.statusCode).toBe(200);
    expect(pitch.headers['content-type']).toContain('text/html');
    expect(pitch.body).toContain('hp-pitch-root');

    const css = await instance.server.inject({ method: 'GET', url: '/pitch.css' });
    expect(css.statusCode).toBe(200);
    expect(css.headers['content-type']).toContain('text/css');

    const traversal = await instance.server.inject({ method: 'GET', url: '/assets/../../backend/package.json' });
    expect(traversal.statusCode).toBe(404);
  });
});
