export const SKR_EPOCH_SECONDS = 48 * 60 * 60;
const DEFAULT_MAX_EPOCHS = 52;

export interface HistoricalPricePoint {
  unix: number;
  priceUsd: number;
}

export interface SkrEpochAttribution {
  epoch: number;
  startAt: string;
  endAt: string;
  secondsActive: number;
  rewardSkr: number;
  priceUsd: number | null;
  usdValue: number | null;
}

export interface EpochAttributionResult {
  epochs: SkrEpochAttribution[];
  truncatedEpochs: boolean;
  method: string;
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value);
}

export function extractMarketChartPrices(payload: unknown): HistoricalPricePoint[] {
  if (!isRecord(payload) || !Array.isArray(payload.prices)) return [];
  return payload.prices.flatMap((row) => {
    if (!Array.isArray(row) || row.length < 2) return [];
    const [millis, price] = row;
    if (typeof millis !== 'number' || !Number.isFinite(millis) || typeof price !== 'number' || !Number.isFinite(price)) return [];
    return [{ unix: Math.floor(millis / 1000), priceUsd: price }];
  }).sort((left, right) => left.unix - right.unix);
}

export function priceAtOrBefore(prices: HistoricalPricePoint[], unix: number): number | null {
  let answer: number | null = null;
  for (const point of prices) {
    if (point.unix > unix) break;
    answer = point.priceUsd;
  }
  return answer;
}

export function mergeEpochAttributions(rows: SkrEpochAttribution[]): SkrEpochAttribution[] {
  const merged = new Map<number, SkrEpochAttribution>();
  for (const row of rows) {
    const existing = merged.get(row.epoch);
    if (!existing) {
      merged.set(row.epoch, { ...row });
      continue;
    }
    existing.secondsActive += row.secondsActive;
    existing.rewardSkr += row.rewardSkr;
    existing.usdValue = existing.priceUsd === null ? null : existing.rewardSkr * existing.priceUsd;
  }
  return [...merged.values()].sort((left, right) => left.epoch - right.epoch);
}

export function attributeRewardAcrossEpochs(input: {
  startUnix: number;
  endUnix: number;
  totalRewardSkr: number;
  prices: HistoricalPricePoint[];
  maxEpochs?: number;
}): EpochAttributionResult {
  const maxEpochs = input.maxEpochs ?? DEFAULT_MAX_EPOCHS;
  const startUnix = Math.floor(input.startUnix);
  const endUnix = Math.floor(input.endUnix);
  if (!Number.isFinite(startUnix) || !Number.isFinite(endUnix) || endUnix <= startUnix) {
    return { epochs: [], truncatedEpochs: false, method: 'no bounded active staking interval was available' };
  }
  const firstEpoch = Math.floor(startUnix / SKR_EPOCH_SECONDS);
  const lastEpoch = Math.floor((endUnix - 1) / SKR_EPOCH_SECONDS);
  const totalSeconds = endUnix - startUnix;
  const rows: SkrEpochAttribution[] = [];
  for (let epoch = firstEpoch; epoch <= lastEpoch; epoch += 1) {
    const epochStart = epoch * SKR_EPOCH_SECONDS;
    const epochEnd = epochStart + SKR_EPOCH_SECONDS;
    const secondsActive = Math.max(0, Math.min(endUnix, epochEnd) - Math.max(startUnix, epochStart));
    if (secondsActive === 0) continue;
    const rewardSkr = input.totalRewardSkr * (secondsActive / totalSeconds);
    const priceUsd = priceAtOrBefore(input.prices, epochEnd);
    rows.push({
      epoch,
      startAt: new Date(epochStart * 1000).toISOString(),
      endAt: new Date(epochEnd * 1000).toISOString(),
      secondsActive,
      rewardSkr,
      priceUsd,
      usdValue: priceUsd === null ? null : rewardSkr * priceUsd,
    });
  }
  const truncatedEpochs = rows.length > maxEpochs;
  return {
    epochs: truncatedEpochs ? rows.slice(-maxEpochs) : rows,
    truncatedEpochs,
    method: 'time-weighted allocation of the exact onchain yield delta across bounded 48-hour epochs, valued with dated CoinGecko prices; not a fabricated custodial reward ledger',
  };
}
