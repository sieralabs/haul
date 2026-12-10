import { describe, expect, it } from 'vitest';
import { PublicKey, Keypair } from '@solana/web3.js';
import { decodeTokenAccountData } from '../src/services/solana.js';
import { HaulDatabase } from '../src/db/database.js';
import { extractInboundEvents } from '../src/clients/helius.js';
import { ActionService } from '../src/services/actions.js';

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
