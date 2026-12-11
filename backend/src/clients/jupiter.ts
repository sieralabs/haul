import type { AppConfig } from '../config.js';
import { HttpError } from '../errors.js';
import { WRAPPED_SOL_MINT } from '../constants.js';

export interface JupiterQuote {
  inputMint: string;
  outputMint: string;
  inAmountRaw: string;
  outAmountRaw: string;
  minimumReceivedRaw: string;
  priceImpactPct: number | null;
  routePlan: unknown;
  raw: unknown;
}

function asRecord(value: unknown): Record<string, unknown> {
  return typeof value === 'object' && value !== null ? value as Record<string, unknown> : {};
}

export class JupiterClient {
  constructor(private config: AppConfig) {}

  private async fetchJson(url: string, init?: RequestInit): Promise<unknown> {
    const controller = new AbortController();
    const timeout = setTimeout(() => controller.abort(), this.config.API_TIMEOUT_MS);
    try {
      const response = await fetch(url, { ...init, signal: controller.signal, headers: { accept: 'application/json', ...(init?.headers ?? {}) } });
      if (!response.ok) {
        throw new HttpError(response.status === 429 ? 429 : 502, 'JUPITER_UPSTREAM_ERROR', `Jupiter request failed with status ${response.status}`);
      }
      return await response.json();
    } finally {
      clearTimeout(timeout);
    }
  }

  async quoteExactIn(inputMint: string, amountRaw: string, outputMint = WRAPPED_SOL_MINT, slippageBps = 50): Promise<JupiterQuote | null> {
    if (!/^\d+$/.test(amountRaw) || BigInt(amountRaw) <= 0n) return null;
    const params = new URLSearchParams({
      inputMint,
      outputMint,
      amount: amountRaw,
      slippageBps: String(slippageBps),
      swapMode: 'ExactIn',
    });
    const payload = asRecord(await this.fetchJson(`https://api.jup.ag/swap/v1/quote?${params}`));
    if (typeof payload.error === 'string' || !payload.outAmount) return null;
    return {
      inputMint,
      outputMint,
      inAmountRaw: String(payload.inAmount ?? amountRaw),
      outAmountRaw: String(payload.outAmount),
      minimumReceivedRaw: String(payload.otherAmountThreshold ?? payload.outAmount),
      priceImpactPct: payload.priceImpactPct === undefined ? null : Number(payload.priceImpactPct) * 100,
      routePlan: payload.routePlan ?? null,
      raw: payload,
    };
  }

  async buildSwapTransaction(quoteRaw: unknown, userPublicKey: string): Promise<string> {
    const response = await this.fetchJson('https://api.jup.ag/swap/v1/swap', {
      method: 'POST',
      headers: { 'content-type': 'application/json' },
      body: JSON.stringify({
        quoteResponse: quoteRaw,
        userPublicKey,
        wrapAndUnwrapSol: true,
        dynamicComputeUnitLimit: true,
        prioritizationFeeLamports: 'auto',
      }),
    });
    const record = asRecord(response);
    const tx = record.swapTransaction;
    if (typeof tx !== 'string' || tx.length === 0) {
      throw new HttpError(502, 'JUPITER_SWAP_BUILD_FAILED', 'Jupiter did not return a swap transaction');
    }
    return tx;
  }
}
