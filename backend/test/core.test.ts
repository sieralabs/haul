import { readFileSync } from 'node:fs';
import dotenv from 'dotenv';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { PublicKey, Keypair } from '@solana/web3.js';
import { decodeTokenAccountData } from '../src/services/solana.js';
import { HaulDatabase } from '../src/db/database.js';
import { extractInboundEvents } from '../src/clients/helius.js';
import { ActionService } from '../src/services/actions.js';
import { JupiterClient } from '../src/clients/jupiter.js';
import { loadConfig } from '../src/config.js';
import { attributeRewardAcrossEpochs, extractMarketChartPrices, priceAtOrBefore, SKR_EPOCH_SECONDS } from '../src/services/skrAttribution.js';

function tokenAccountBuffer(owner: PublicKey, mint: PublicKey, amount: bigint, closeAuthority?: PublicKey): Buffer {
  const data = Buffer.alloc(165);
  mint.toBuffer().copy(data, 0);
  owner.toBuffer().copy(data, 32);
  data.writeBigUInt64LE(amount, 64);
  data.writeUInt8(1, 108);
  if (closeAuthority) {
    data.writeUInt32LE(1, 129);
    closeAuthority.toBuffer().copy(data, 133);
  }
  return data;
}

afterEach(() => {
  vi.restoreAllMocks();
});

describe('environment template', () => {
  it('parses into a startup-valid configuration after required keys are filled', () => {
    const env = dotenv.parse(readFileSync(new URL('../../.env.example', import.meta.url)));
    env.COINGECKO_API_KEY = 'test-coingecko-key';
    env.HELIUS_API_KEY = 'test-helius-key';
    const config = loadConfig(env);
    expect(config.DATABASE_PATH).toBe('./data/haul.db');
    expect(config.TRUST_PROXY_CIDRS).toContain('172.18.0.0/16');
  });
});

describe('Jupiter quote parsing', () => {
  it('converts the API price-impact ratio into percent points once', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValue(new Response(JSON.stringify({
      inAmount: '1000000',
      outAmount: '2000000',
      otherAmountThreshold: '1990000',
      priceImpactPct: 0.05,
    }), { status: 200, headers: { 'content-type': 'application/json' } }));
    const client = new JupiterClient({ API_TIMEOUT_MS: 1000 } as never);
    const quote = await client.quoteExactIn('input-mint', '1000000');
    expect(quote?.priceImpactPct).toBeCloseTo(5);
  });

  it('preserves a missing price impact as null', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValue(new Response(JSON.stringify({
      inAmount: '1000000',
      outAmount: '2000000',
    }), { status: 200, headers: { 'content-type': 'application/json' } }));
    const client = new JupiterClient({ API_TIMEOUT_MS: 1000 } as never);
    const quote = await client.quoteExactIn('input-mint', '1000000');
    expect(quote?.priceImpactPct).toBeNull();
  });
});

describe('token account decoding', () => {
  it('decodes owner, mint, amount, state, and close authority from the canonical layout', () => {
    const owner = Keypair.generate().publicKey;
    const mint = Keypair.generate().publicKey;
    const closeAuthority = Keypair.generate().publicKey;
    const decoded = decodeTokenAccountData(tokenAccountBuffer(owner, mint, 42n, closeAuthority));
    expect(decoded.owner).toBe(owner.toBase58());
    expect(decoded.mint).toBe(mint.toBase58());
    expect(decoded.amountRaw).toBe('42');
    expect(decoded.state).toBe('initialized');
    expect(decoded.closeAuthority).toBe(closeAuthority.toBase58());
  });

  it('fails closed on short account data', () => {
    expect(() => decodeTokenAccountData(Buffer.alloc(100))).toThrow(/too short/);
  });
});

describe('inbound event ledger', () => {
  it('deduplicates by signature, instruction, and token account', () => {
    const db = new HaulDatabase(':memory:');
    const wallet = Keypair.generate().publicKey.toBase58();
    const event = {
      walletAddress: wallet,
      signature: 'sig',
      instructionIndex: 0,
      tokenAccount: 'account',
      mint: 'mint',
      amountRaw: '10',
      decimals: 6,
      programId: 'program',
      source: 'test',
      blockTime: 1,
      ingestionSource: 'helius-enhanced' as const,
    };
    db.upsertInboundEvent(event);
    db.upsertInboundEvent(event);
    expect(db.listInboundEvents(wallet)).toHaveLength(1);
    db.close();
  });

  it('isolates retained inbound history by network', () => {
    const db = new HaulDatabase(':memory:');
    const wallet = Keypair.generate().publicKey.toBase58();
    const base = {
      walletAddress: wallet,
      instructionIndex: 0,
      tokenAccount: 'account',
      mint: 'mint',
      amountRaw: '10',
      decimals: 6,
      programId: 'program',
      source: 'test',
      blockTime: 1,
      ingestionSource: 'helius-enhanced' as const,
    };
    db.upsertInboundEvent({ ...base, signature: 'mainnet-sig' }, 'mainnet');
    db.upsertInboundEvent({ ...base, signature: 'devnet-sig' }, 'devnet');
    expect(db.listInboundEvents(wallet, 10, 'mainnet').map((event) => event.signature)).toEqual(['mainnet-sig']);
    expect(db.listInboundEvents(wallet, 10, 'devnet').map((event) => event.signature)).toEqual(['devnet-sig']);
    db.close();
  });

  it('bounds retained inbound history per wallet', () => {
    const db = new HaulDatabase(':memory:');
    const wallet = Keypair.generate().publicKey.toBase58();
    for (let index = 0; index < 205; index += 1) {
      db.upsertInboundEvent({
        walletAddress: wallet,
        signature: `sig-${index}`,
        instructionIndex: 0,
        tokenAccount: `account-${index}`,
        mint: 'mint',
        amountRaw: '10',
        decimals: 6,
        programId: 'program',
        source: 'test',
        blockTime: index,
        ingestionSource: 'helius-enhanced',
      });
    }
    expect(db.listInboundEvents(wallet, 300)).toHaveLength(200);
    expect(db.listInboundEvents(wallet, 1)[0].signature).toBe('sig-204');
    db.close();
  });
});

describe('Helius inbound extraction', () => {
  it('keeps only transfers whose destination owner is the watched wallet', () => {
    const wallet = Keypair.generate().publicKey.toBase58();
    const other = Keypair.generate().publicKey.toBase58();
    const tokenAccount = Keypair.generate().publicKey.toBase58();
    const events = extractInboundEvents(wallet, [{
      signature: 'abc',
      timestamp: 123,
      tokenTransfers: [
        { toUserAccount: wallet, toTokenAccount: tokenAccount, mint: 'mint', tokenAmount: '10' },
        { toUserAccount: other, toTokenAccount: tokenAccount, mint: 'mint', tokenAmount: '99' },
      ],
    }], 'helius-webhook');
    expect(events).toHaveLength(1);
    expect(events[0].walletAddress).toBe(wallet);
    expect(events[0].amountRaw).toBe('10');
  });
});

describe('receipt reconciliation terminal states', () => {
  function serviceWithChain(results: Array<{ status: 'pending' | 'confirmed' | 'failed'; feeLamports?: number; confirmedNetLamports?: number; closedTokenAccounts?: string[] }>) {
    const db = new HaulDatabase(':memory:');
    let index = 0;
    const solana = {
      reconcileReceipt: async () => results[Math.min(index++, results.length - 1)],
    };
    const service = new ActionService(
      {} as never,
      db,
      solana as never,
      {} as never,
      {} as never,
    );
    return { db, service };
  }

  it('marks missing old receipts expired but rechecks them into a terminal chain state', async () => {
    const { db, service } = serviceWithChain([
      { status: 'pending' },
      { status: 'confirmed', feeLamports: 5000, confirmedNetLamports: 740000 },
    ]);
    const signature = Keypair.generate().publicKey.toBase58();
    db.upsertReceipt({
      signature,
      walletAddress: Keypair.generate().publicKey.toBase58(),
      network: 'devnet',
      action: 'burn-close',
      feeLamports: null,
      grossReclaimLamports: 1000,
      confirmedNetLamports: null,
      accountsClosed: [],
      retainedHoldings: [],
      status: 'pending',
      confirmedAt: null,
    });
    db.db.prepare("UPDATE receipts SET created_at = ? WHERE signature = ?").run(new Date(Date.now() - 11 * 60_000).toISOString(), signature);
    const expired = await service.refreshReceipt(signature);
    expect(expired.status).toBe('expired');
    const confirmed = await service.refreshReceipt(signature);
    expect(confirmed.status).toBe('confirmed');
    expect(confirmed.feeLamports).toBe(5000);
    db.close();
  });

  it('replaces client-reported closed accounts with chain-derived accounts on confirmation', async () => {
    const verifiedAccount = Keypair.generate().publicKey.toBase58();
    const { db, service } = serviceWithChain([
      { status: 'confirmed', feeLamports: 5000, confirmedNetLamports: 740000, closedTokenAccounts: [verifiedAccount] },
    ]);
    const signature = Keypair.generate().publicKey.toBase58();
    db.upsertReceipt({
      signature,
      walletAddress: Keypair.generate().publicKey.toBase58(),
      network: 'devnet',
      action: 'burn-close',
      feeLamports: null,
      grossReclaimLamports: 1000,
      confirmedNetLamports: null,
      accountsClosed: ['client-reported-account'],
      retainedHoldings: [],
      status: 'pending',
      confirmedAt: null,
    });
    const confirmed = await service.refreshReceipt(signature);
    expect(confirmed.status).toBe('confirmed');
    expect(confirmed.accountsClosed).toEqual([verifiedAccount]);
    db.close();
  });

  it('preserves stored receipt metadata when a racing terminal result promotes it', async () => {
    const verifiedAccount = Keypair.generate().publicKey.toBase58();
    const { db, service } = serviceWithChain([
      { status: 'confirmed', feeLamports: 5000, confirmedNetLamports: 740000, closedTokenAccounts: [verifiedAccount] },
    ]);
    const signature = Keypair.generate().publicKey.toBase58();
    const owner = Keypair.generate().publicKey.toBase58();
    db.recordSubmittedTransaction(signature, owner, 'devnet', true);
    db.upsertReceipt({
      signature,
      walletAddress: owner,
      network: 'devnet',
      action: 'burn-close',
      feeLamports: null,
      grossReclaimLamports: 2039040,
      confirmedNetLamports: null,
      accountsClosed: ['stored-account'],
      retainedHoldings: ['stored-mint'],
      status: 'pending',
      confirmedAt: null,
    });
    const promoted = await service.recordReceipt({
      signature,
      owner,
      network: 'devnet',
      action: 'sell',
      accountsClosed: ['attacker-account'],
      retainedHoldings: [],
      grossReclaimLamports: 1,
    });
    expect(promoted.status).toBe('confirmed');
    expect(promoted.action).toBe('burn-close');
    expect(promoted.accountsClosed).toEqual([verifiedAccount]);
    expect(promoted.retainedHoldings).toEqual(['stored-mint']);
    expect(promoted.grossReclaimLamports).toBe(2039040);
    db.close();
  });

  it('keeps chain-proven failed receipts terminal', async () => {
    const { db, service } = serviceWithChain([
      { status: 'failed', feeLamports: 5000, confirmedNetLamports: -5000 },
      { status: 'confirmed', feeLamports: 5000, confirmedNetLamports: 740000 },
    ]);
    const signature = Keypair.generate().publicKey.toBase58();
    db.upsertReceipt({
      signature,
      walletAddress: Keypair.generate().publicKey.toBase58(),
      network: 'devnet',
      action: 'burn-close',
      feeLamports: null,
      grossReclaimLamports: 1000,
      confirmedNetLamports: null,
      accountsClosed: [],
      retainedHoldings: [],
      status: 'pending',
      confirmedAt: null,
    });
    expect((await service.refreshReceipt(signature)).status).toBe('failed');
    expect((await service.refreshReceipt(signature)).status).toBe('failed');
    db.close();
  });
});

describe('SKR epoch attribution', () => {
  it('allocates exact yield across bounded 48-hour epochs and uses dated prices', () => {
    const startUnix = 1_800_000_000 - (1_800_000_000 % SKR_EPOCH_SECONDS);
    const endUnix = startUnix + SKR_EPOCH_SECONDS * 2;
    const result = attributeRewardAcrossEpochs({
      startUnix,
      endUnix,
      totalRewardSkr: 10,
      prices: [
        { unix: startUnix, priceUsd: 0.01 },
        { unix: startUnix + SKR_EPOCH_SECONDS, priceUsd: 0.02 },
        { unix: startUnix + SKR_EPOCH_SECONDS * 2, priceUsd: 0.03 },
      ],
    });
    expect(result.epochs).toHaveLength(2);
    expect(result.epochs[0].rewardSkr).toBeCloseTo(5);
    expect(result.epochs[1].rewardSkr).toBeCloseTo(5);
    expect(result.epochs[0].usdValue).toBeCloseTo(0.1);
    expect(result.epochs[1].usdValue).toBeCloseTo(0.15);
    expect(result.truncatedEpochs).toBe(false);
  });

  it('parses CoinGecko market chart rows and picks prices at or before epoch end', () => {
    const prices = extractMarketChartPrices({ prices: [[1_800_000_000_000, 0.01], [1_800_100_000_000, 0.02]] });
    expect(prices).toHaveLength(2);
    expect(priceAtOrBefore(prices, 1_800_050_000)).toBe(0.01);
    expect(priceAtOrBefore(prices, 1_800_100_000)).toBe(0.02);
    expect(priceAtOrBefore(prices, 1_799_000_000)).toBeNull();
  });
});

  it('merges per-position rows into one wallet-level epoch ledger', async () => {
    const { mergeEpochAttributions } = await import('../src/services/skrAttribution.js');
    const row = {
      epoch: 1,
      startAt: '2026-01-01T00:00:00.000Z',
      endAt: '2026-01-03T00:00:00.000Z',
      secondsActive: 100,
      rewardSkr: 2,
      priceUsd: 0.01,
      usdValue: 0.02,
    };
    const merged = mergeEpochAttributions([row, { ...row, rewardSkr: 3, usdValue: 0.03 }]);
    expect(merged).toHaveLength(1);
    expect(merged[0].rewardSkr).toBe(5);
    expect(merged[0].usdValue).toBeCloseTo(0.05);
  });
