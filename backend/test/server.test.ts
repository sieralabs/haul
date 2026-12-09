import { afterEach, describe, expect, it } from 'vitest';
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

  it('stores pin preference without requiring a market-data call', async () => {
    instance = buildServer(config);
    const wallet = '11111111111111111111111111111111';
    const mint = 'So11111111111111111111111111111111111111112';
    const response = await instance.server.inject({
      method: 'POST',
      url: '/v1/pins',
      payload: { walletAddress: wallet, mint, pinned: true },
    });
    expect(response.statusCode).toBe(200);
    expect(instance.db.pinsFor(wallet).has(mint)).toBe(true);
  });
});
