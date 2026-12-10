import { z } from 'zod';
import type { AppConfig } from '../config.js';
import { HttpError } from '../errors.js';
import { TtlCache } from '../cache.js';
import { chunk } from '../util/validation.js';

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value);
}

function num(value: unknown): number | null {
  if (typeof value === 'number' && Number.isFinite(value)) return value;
  if (typeof value === 'string' && value.trim() !== '' && Number.isFinite(Number(value))) return Number(value);
  return null;
}

function str(value: unknown): string | null {
  return typeof value === 'string' && value.length > 0 ? value : null;
}

function bool(value: unknown): boolean | null {
  return typeof value === 'boolean' ? value : null;
}

function dataAttributes(payload: unknown): Record<string, unknown> {
  if (!isRecord(payload)) return {};
  const data = payload.data;
  if (isRecord(data) && isRecord(data.attributes)) return data.attributes;
  if (Array.isArray(data) && isRecord(data[0]) && isRecord(data[0].attributes)) return data[0].attributes;
  return isRecord(payload.attributes) ? payload.attributes : payload;
}


function authorityRenounced(value: unknown): boolean | null {
  if (typeof value === 'string') {
    const normalized = value.toLowerCase();
    if (normalized === 'no' || normalized === 'renounced') return true;
    if (normalized === 'yes' || normalized === 'active') return false;
  }
  return null;
}

export interface TokenEnrichment {
  mint: string;
  name: string | null;
  symbol: string | null;
  logoUrl: string | null;
  reserveUsd: number | null;
  gtScore: number | null;
  mintAuthorityRenounced: boolean | null;
  freezeAuthorityRenounced: boolean | null;
  honeypot: boolean | null;
  holders: number | null;
  priceUsd: number | null;
}

export class CoinGeckoClient {
  private cache = new TtlCache();
  private day = new Date().toISOString().slice(0, 10);
  private callsToday = 0;

  constructor(private config: AppConfig) {}

  get dailyUsage(): { day: string; calls: number; budget: number } {
    this.rollDay();
    return { day: this.day, calls: this.callsToday, budget: this.config.COINGECKO_DAILY_BUDGET };
  }

  private rollDay(): void {
    const today = new Date().toISOString().slice(0, 10);
    if (today !== this.day) {
      this.day = today;
      this.callsToday = 0;
    }
  }

  private async request(path: string, ttlMs: number): Promise<unknown> {
    this.rollDay();
    const key = `cg:${path}`;
    return this.cache.wrap(key, ttlMs, async () => {
      if (this.callsToday >= this.config.COINGECKO_DAILY_BUDGET) {
        throw new HttpError(429, 'COINGECKO_BUDGET_EXCEEDED', 'CoinGecko daily call budget exhausted');
      }
      this.callsToday += 1;
      const controller = new AbortController();
      const timeout = setTimeout(() => controller.abort(), this.config.API_TIMEOUT_MS);
      try {
        const url = new URL(`${this.config.COINGECKO_BASE_URL.replace(/\/$/, '')}/${path.replace(/^\//, '')}`);
        const response = await fetch(url, {
          headers: {
            accept: 'application/json',
            'x-cg-pro-api-key': this.config.COINGECKO_API_KEY,
          },
          signal: controller.signal,
        });
        if (!response.ok) {
          throw new HttpError(response.status === 429 ? 429 : 502, 'COINGECKO_UPSTREAM_ERROR', `CoinGecko request failed with status ${response.status}`);
        }
        return await response.json();
      } finally {
        clearTimeout(timeout);
      }
    });
  }

  async walletBalances(address: string): Promise<unknown> {
    return this.request(`onchain/wallets/${encodeURIComponent(address)}/balances?networks=solana`, 60_000);
  }

  async tokenPrices(mints: string[]): Promise<Map<string, number>> {
    const result = new Map<string, number>();
    for (const group of chunk([...new Set(mints)], 100)) {
      if (group.length === 0) continue;
      const payload = await this.request(
        `onchain/simple/networks/solana/token_price/${group.map(encodeURIComponent).join(',')}`,
        45_000,
      );
      const attributes = dataAttributes(payload);
      const prices = isRecord(attributes.token_prices) ? attributes.token_prices : attributes;
      for (const mint of group) {
        const direct = num(prices[mint]);
        if (direct !== null) {
          result.set(mint, direct);
          continue;
        }
        for (const [key, value] of Object.entries(prices)) {
          if (key.toLowerCase() === mint.toLowerCase() || key.toLowerCase() === `solana:${mint.toLowerCase()}`) {
            const price = num(value);
            if (price !== null) result.set(mint, price);
          }
        }
      }
    }
    return result;
  }

  async multiTokenData(mints: string[]): Promise<Map<string, TokenEnrichment>> {
    const output = new Map<string, TokenEnrichment>();
    for (const group of chunk([...new Set(mints)], 50)) {
      if (group.length === 0) continue;
      const payload = await this.request(`onchain/networks/solana/tokens/multi/${group.map(encodeURIComponent).join(',')}?include=top_pools`, 6 * 60 * 60 * 1000);
      const payloadData = isRecord(payload) ? payload.data : null;
    const rows = isRecord(payloadData) && isRecord(payloadData.attributes) && Array.isArray(payloadData.attributes.holders)
      ? payloadData.attributes.holders
      : Array.isArray(payloadData) ? payloadData : [];
      for (const row of rows) {
        if (!isRecord(row) || !isRecord(row.attributes)) continue;
        const attrs = row.attributes;
        const mint = str(attrs.address) ?? str(attrs.token_address) ?? str(row.id);
        if (!mint) continue;
        output.set(mint, {
          mint,
          name: str(attrs.name),
          symbol: str(attrs.symbol),
          logoUrl: str(attrs.image_url) ?? str(attrs.logo_url),
          reserveUsd: num(attrs.total_reserve_in_usd) ?? num(attrs.reserve_in_usd),
          gtScore: num(attrs.gt_score),
          mintAuthorityRenounced: bool(attrs.mint_authority_renounced),
          freezeAuthorityRenounced: bool(attrs.freeze_authority_renounced),
          honeypot: bool(attrs.is_honeypot) ?? bool(attrs.honeypot),
          holders: num(attrs.holders) ?? num(attrs.holder_count),
          priceUsd: num(attrs.price_usd),
        });
      }
    }
    return output;
  }

  async tokenInfo(mint: string): Promise<TokenEnrichment | null> {
    const payload = await this.request(`onchain/networks/solana/tokens/${encodeURIComponent(mint)}/info`, 6 * 60 * 60 * 1000);
    const attrs = dataAttributes(payload);
    if (Object.keys(attrs).length === 0) return null;
    return {
      mint,
      name: str(attrs.name),
      symbol: str(attrs.symbol),
      logoUrl: str(attrs.image_url) ?? str(attrs.logo_url),
      reserveUsd: num(attrs.total_reserve_in_usd) ?? num(attrs.reserve_in_usd),
      gtScore: num(attrs.gt_score),
      mintAuthorityRenounced: bool(attrs.mint_authority_renounced) ?? authorityRenounced(attrs.mint_authority),
      freezeAuthorityRenounced: bool(attrs.freeze_authority_renounced) ?? authorityRenounced(attrs.freeze_authority),
      honeypot: bool(attrs.is_honeypot) ?? bool(attrs.honeypot),
      holders: num(attrs.holders) ?? num(attrs.holder_count) ?? (isRecord(attrs.holders) ? num(attrs.holders.count) : null),
      priceUsd: num(attrs.price_usd),
    };
  }

  async topHolderConcentration(mint: string): Promise<number | null> {
    const payload = await this.request(`onchain/networks/solana/tokens/${encodeURIComponent(mint)}/top_holders`, 6 * 60 * 60 * 1000);
    const payloadData = isRecord(payload) ? payload.data : null;
    const rows = Array.isArray(payloadData)
      ? payloadData
      : isRecord(payloadData) && isRecord(payloadData.attributes) && Array.isArray(payloadData.attributes.holders)
        ? payloadData.attributes.holders
        : [];
    let top = 0;
    let total = 0;
    for (const row of rows.slice(0, 40)) {
      if (!isRecord(row)) continue;
      const attrs = isRecord(row.attributes) ? row.attributes : row;
      const pct = num(attrs.percentage) ?? num(attrs.share_percent) ?? num(attrs.share);
      if (pct !== null) top = Math.max(top, pct);
      const amount = num(attrs.amount) ?? num(attrs.balance);
      if (amount !== null) total += amount;
    }
    return top > 0 ? top : null;
  }

  async simplePrices(ids: string[] = ['solana', 'seeker']): Promise<Record<string, number | null>> {
    const payload = await this.request(`simple/price?ids=${ids.map(encodeURIComponent).join(',')}&vs_currencies=usd`, 45_000);
    const out: Record<string, number | null> = {};
    if (!isRecord(payload)) return Object.fromEntries(ids.map((id) => [id, null]));
    for (const id of ids) out[id] = isRecord(payload[id]) ? num((payload[id] as Record<string, unknown>).usd) : null;
    return out;
  }

  async marketChartRange(id: string, fromUnix: number, toUnix: number): Promise<unknown> {
    const schema = z.enum(['seeker', 'solana']);
    const safeId = schema.parse(id);
    return this.request(`coins/${safeId}/market_chart/range?vs_currency=usd&from=${Math.floor(fromUnix)}&to=${Math.floor(toUnix)}`, 60 * 60 * 1000);
  }

  async coinHistory(id: string, dateYYYYMMDD: string): Promise<unknown> {
    const schema = z.enum(['seeker', 'solana']);
    const safeId = schema.parse(id);
    if (!/^\d{4}-\d{2}-\d{2}$/.test(dateYYYYMMDD)) throw new HttpError(400, 'INVALID_DATE', 'date must use YYYY-MM-DD');
    const [year, month, day] = dateYYYYMMDD.split('-');
    return this.request(`coins/${safeId}/history?date=${day}-${month}-${year}`, 24 * 60 * 60 * 1000);
  }
}
