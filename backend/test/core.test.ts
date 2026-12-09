import { describe, expect, it } from 'vitest';
import { PublicKey, Keypair } from '@solana/web3.js';
import { decodeTokenAccountData } from '../src/services/solana.js';
import { HaulDatabase } from '../src/db/database.js';
import { extractInboundEvents } from '../src/clients/helius.js';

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
