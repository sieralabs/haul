import type { AppConfig } from '../config.js';
import { HttpError } from '../errors.js';
import type { InboundEvent, Network } from '../types.js';

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value);
}

export class HeliusClient {
  constructor(private config: AppConfig) {}

  rpcUrl(network: Network): string {
    if (network === 'devnet') return this.config.SOLANA_DEVNET_RPC_URL;
    const base = this.config.HELIUS_BASE_URL.replace(/\/$/, '');
    const separator = base.includes('?') ? '&' : '/?';
    return `${base}${separator}api-key=${encodeURIComponent(this.config.HELIUS_API_KEY)}`;
  }

  private async request(url: string, init?: RequestInit): Promise<unknown> {
    const controller = new AbortController();
    const timeout = setTimeout(() => controller.abort(), this.config.API_TIMEOUT_MS);
    try {
      const response = await fetch(url, { ...init, signal: controller.signal });
      if (!response.ok) throw new HttpError(502, 'HELIUS_UPSTREAM_ERROR', `Helius request failed with status ${response.status}`);
      return await response.json();
    } finally {
      clearTimeout(timeout);
    }
  }

  async das(method: string, params: unknown, network: Network = 'mainnet'): Promise<unknown> {
    const payload = await this.request(this.rpcUrl(network), {
      method: 'POST',
      headers: { 'content-type': 'application/json' },
      body: JSON.stringify({ jsonrpc: '2.0', id: 'haul', method, params }),
    });
    if (isRecord(payload) && payload.error) throw new HttpError(502, 'HELIUS_RPC_ERROR', 'Helius RPC returned an error', payload.error);
    return isRecord(payload) ? payload.result : null;
  }

  async assetsByOwner(owner: string, page = 1, limit = 100): Promise<unknown> {
    return this.das('getAssetsByOwner', {
      ownerAddress: owner,
      page,
      limit,
      displayOptions: { showFungible: true, showNativeBalance: true, showCollectionMetadata: true },
    });
  }

  async enhancedTransactions(address: string, limit = 50): Promise<unknown[]> {
    const params = new URLSearchParams({
      'api-key': this.config.HELIUS_API_KEY,
      limit: String(Math.min(limit, 100)),
      'token-accounts': 'balanceChanged',
      commitment: 'finalized',
    });
    const payload = await this.request(`https://api.helius.xyz/v0/addresses/${encodeURIComponent(address)}/transactions?${params}`);
    return Array.isArray(payload) ? payload : [];
  }
}

export function extractInboundEvents(walletAddress: string, transactions: unknown[], source: InboundEvent['ingestionSource']): Omit<InboundEvent, 'createdAt' | 'network'>[] {
  const events: Omit<InboundEvent, 'createdAt' | 'network'>[] = [];
  for (const tx of transactions) {
    if (!isRecord(tx)) continue;
    const signature = typeof tx.signature === 'string' ? tx.signature : null;
    if (!signature) continue;
    const blockTime = typeof tx.timestamp === 'number' ? tx.timestamp : typeof tx.blockTime === 'number' ? tx.blockTime : null;
    const transfers = Array.isArray(tx.tokenTransfers) ? tx.tokenTransfers : [];
    transfers.forEach((transfer, index) => {
      if (!isRecord(transfer)) return;
      const destination = typeof transfer.toUserAccount === 'string'
        ? transfer.toUserAccount
        : typeof transfer.destinationUserAccount === 'string'
          ? transfer.destinationUserAccount
          : typeof transfer.toOwner === 'string'
            ? transfer.toOwner
            : null;
      const tokenAccount = typeof transfer.toTokenAccount === 'string'
        ? transfer.toTokenAccount
        : typeof transfer.tokenAccount === 'string'
          ? transfer.tokenAccount
          : null;
      if (destination !== walletAddress || !tokenAccount) return;
      const mint = typeof transfer.mint === 'string' ? transfer.mint : null;
      if (!mint) return;
      const rawAmount = transfer.tokenAmount ?? transfer.amount ?? transfer.rawTokenAmount;
      let amountRaw = '0';
      if (typeof rawAmount === 'string' || typeof rawAmount === 'number') amountRaw = String(rawAmount);
      else if (isRecord(rawAmount) && rawAmount.amount !== undefined) amountRaw = String(rawAmount.amount);
      events.push({
        walletAddress,
        signature,
        instructionIndex: index,
        tokenAccount,
        mint,
        amountRaw,
        decimals: typeof transfer.decimals === 'number' ? transfer.decimals : null,
        programId: typeof transfer.programId === 'string' ? transfer.programId : null,
        source: typeof tx.source === 'string' ? tx.source : null,
        blockTime,
        ingestionSource: source,
      });
    });
  }
  return events;
}

export function extractWebhookInboundEvents(transactions: unknown[]): Omit<InboundEvent, 'createdAt' | 'network'>[] {
  const allWallets = new Set<string>();
  for (const tx of transactions) {
    if (!isRecord(tx) || !Array.isArray(tx.tokenTransfers)) continue;
    for (const transfer of tx.tokenTransfers) {
      if (!isRecord(transfer)) continue;
      const destination = typeof transfer.toUserAccount === 'string'
        ? transfer.toUserAccount
        : typeof transfer.destinationUserAccount === 'string'
          ? transfer.destinationUserAccount
          : typeof transfer.toOwner === 'string'
            ? transfer.toOwner
            : null;
      if (destination) allWallets.add(destination);
    }
  }
  return [...allWallets].flatMap((wallet) => extractInboundEvents(wallet, transactions, 'helius-webhook'));
}
