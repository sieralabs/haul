import { Connection, PublicKey } from '@solana/web3.js';
import { TOKEN_2022_PROGRAM_ID, TOKEN_PROGRAM_ID } from '@solana/spl-token';
import type { AppConfig } from '../config.js';
import { CoinGeckoClient } from '../clients/coingecko.js';
import { SKR_MINT, SKR_STAKE_CONFIG, SKR_STAKING_PROGRAM } from '../constants.js';
import { attributeRewardAcrossEpochs, extractMarketChartPrices, mergeEpochAttributions, SKR_EPOCH_SECONDS } from './skrAttribution.js';

const USER_STAKE_ACCOUNT_SIZE = 169;
const USER_STAKE_USER_OFFSET = 41;
const USER_STAKE_SHARES_OFFSET = 105;
const USER_STAKE_COST_BASIS_OFFSET = 121;
const USER_STAKE_UNSTAKING_OFFSET = 153;
const USER_STAKE_UNSTAKE_TIMESTAMP_OFFSET = 161;
const STAKE_CONFIG_SHARE_PRICE_OFFSET = 137;
const SHARE_PRECISION = 1_000_000_000n;
const SKR_DECIMALS = 6;
const SKR_DIVISOR = 1_000_000;

function readU128LE(data: Buffer, offset: number): bigint {
  const low = data.readBigUInt64LE(offset);
  const high = data.readBigUInt64LE(offset + 8);
  return low + (high << 64n);
}

function asNumber(amount: bigint): number {
  return Number(amount) / SKR_DIVISOR;
}

export class SkrService {
  constructor(private config: AppConfig, private coingecko: CoinGeckoClient) {}

  private async oldestStakeActivity(connection: Connection, account: PublicKey): Promise<{ unix: number | null; truncated: boolean }> {
    let before: string | undefined;
    let oldest: number | null = null;
    for (let page = 0; page < 3; page += 1) {
      const rows = await connection.getSignaturesForAddress(account, { limit: 100, before }, 'confirmed');
      if (rows.length === 0) return { unix: oldest, truncated: false };
      for (const row of rows) {
        if (typeof row.blockTime === 'number') oldest = oldest === null ? row.blockTime : Math.min(oldest, row.blockTime);
      }
      const last = rows[rows.length - 1];
      if (rows.length < 100) return { unix: oldest, truncated: false };
      before = last.signature;
    }
    return { unix: oldest, truncated: true };
  }

  async panel(owner: string) {
    const connection = new Connection(this.config.SOLANA_RPC_URL, 'confirmed');
    const ownerKey = new PublicKey(owner);
    const skrMint = new PublicKey(SKR_MINT);
    const [legacyTokenAccounts, token2022Accounts, stakeAccounts, stakeConfigInfo, prices] = await Promise.all([
      connection.getTokenAccountsByOwner(ownerKey, { programId: TOKEN_PROGRAM_ID }, 'confirmed'),
      connection.getTokenAccountsByOwner(ownerKey, { programId: TOKEN_2022_PROGRAM_ID }, 'confirmed'),
      connection.getProgramAccounts(new PublicKey(SKR_STAKING_PROGRAM), {
        commitment: 'confirmed',
        filters: [
          { dataSize: USER_STAKE_ACCOUNT_SIZE },
          { memcmp: { offset: USER_STAKE_USER_OFFSET, bytes: owner } },
        ],
      }),
      connection.getAccountInfo(new PublicKey(SKR_STAKE_CONFIG), 'confirmed'),
      this.coingecko.simplePrices(['solana', 'seeker']).catch(() => ({ solana: null, seeker: null })),
    ]);

    let liquidRaw = 0n;
    for (const account of [...legacyTokenAccounts.value, ...token2022Accounts.value]) {
      if (account.account.data.length < 72) continue;
      const accountMint = new PublicKey(account.account.data.subarray(0, 32));
      if (accountMint.equals(skrMint)) liquidRaw += account.account.data.readBigUInt64LE(64);
    }
    let depositedRaw = 0n;
    let currentRaw = 0n;
    let unstakingRaw = 0n;
    let positions: Array<Record<string, unknown>> = [];
    if (stakeConfigInfo && stakeAccounts.length > 0) {
      const sharePrice = readU128LE(stakeConfigInfo.data, STAKE_CONFIG_SHARE_PRICE_OFFSET);
      positions = stakeAccounts.map(({ pubkey, account }) => {
        const data = account.data;
        const shares = readU128LE(data, USER_STAKE_SHARES_OFFSET);
        const costBasis = readU128LE(data, USER_STAKE_COST_BASIS_OFFSET);
        const unstakingAmount = data.readBigUInt64LE(USER_STAKE_UNSTAKING_OFFSET);
        const unstakeTimestamp = data.readBigInt64LE(USER_STAKE_UNSTAKE_TIMESTAMP_OFFSET);
        const deposited = shares * costBasis / SHARE_PRECISION;
        const current = shares * sharePrice / SHARE_PRECISION;
        depositedRaw += deposited;
        currentRaw += current;
        unstakingRaw += unstakingAmount;
        return {
          account: pubkey.toBase58(),
          guardianPool: new PublicKey(data.subarray(73, 105)).toBase58(),
          depositedSkr: asNumber(deposited),
          currentSkr: asNumber(current),
          yieldSkr: asNumber(current - deposited),
          unstakingSkr: asNumber(unstakingAmount),
          unstakeTimestamp: Number(unstakeTimestamp),
          withdrawAvailableAt: unstakeTimestamp > 0n ? new Date((Number(unstakeTimestamp) + 48 * 3600) * 1000).toISOString() : null,
        };
      });
    }
    const yieldRaw = currentRaw - depositedRaw;
    const skrUsd = prices.seeker ?? null;
    let yieldAttribution: Record<string, unknown> = {
      method: 'no UserStake position exists for this wallet',
      complete: false,
      epochSeconds: SKR_EPOCH_SECONDS,
      epochs: [],
    };
    if (positions.length > 0) {
      const nowUnix = Math.floor(Date.now() / 1000);
      const histories = await Promise.all(positions.map(async (position) => {
        try {
          return await this.oldestStakeActivity(connection, new PublicKey(String(position.account)));
        } catch {
          return { unix: null, truncated: true };
        }
      }));
      const windows = positions.map((position, index) => {
        const unstakeTimestamp = Number(position.unstakeTimestamp);
        return {
          startUnix: histories[index]?.unix ?? null,
          endUnix: unstakeTimestamp > 0 ? unstakeTimestamp : nowUnix,
          rewardSkr: Number(position.yieldSkr) || 0,
        };
      }).filter((window) => window.startUnix !== null && window.endUnix > window.startUnix);
      if (windows.length > 0) {
        const startUnix = Math.min(...windows.map((window) => window.startUnix as number));
        const endUnix = Math.max(...windows.map((window) => window.endUnix));
        const chartFrom = Math.floor(startUnix / SKR_EPOCH_SECONDS) * SKR_EPOCH_SECONDS;
        const chartTo = Math.floor((endUnix - 1) / SKR_EPOCH_SECONDS) * SKR_EPOCH_SECONDS + SKR_EPOCH_SECONDS;
        const chart = await this.coingecko.marketChartRange('seeker', chartFrom, chartTo).catch(() => null);
        const prices = extractMarketChartPrices(chart);
        const rows = [];
        let truncatedEpochs = false;
        let method = 'time-weighted allocation of the exact onchain yield delta across bounded 48-hour epochs, valued with dated CoinGecko prices; not a fabricated custodial reward ledger';
        for (const window of windows) {
          const attribution = attributeRewardAcrossEpochs({
            startUnix: window.startUnix as number,
            endUnix: window.endUnix,
            totalRewardSkr: window.rewardSkr,
            prices,
          });
          rows.push(...attribution.epochs);
          truncatedEpochs ||= attribution.truncatedEpochs;
          method = attribution.method;
        }
        const historyComplete = histories.length === positions.length && histories.every((history) => history.unix !== null && !history.truncated);
        yieldAttribution = {
          method,
          complete: historyComplete && !truncatedEpochs,
          truncatedEpochs,
          epochSeconds: SKR_EPOCH_SECONDS,
          epochs: mergeEpochAttributions(rows),
          positionsObserved: histories.filter((history) => history.unix !== null).length,
          positionCount: positions.length,
        };
      } else {
        yieldAttribution = {
          method: 'stake position exists, but its first onchain activity timestamp could not be bounded',
          complete: false,
          epochSeconds: SKR_EPOCH_SECONDS,
          epochs: [],
        };
      }
    }
    return {
      walletAddress: owner,
      mint: SKR_MINT,
      attribution: 'Data by CoinGecko API',
      liquid: {
        raw: liquidRaw.toString(),
        skr: asNumber(liquidRaw),
        usd: skrUsd === null ? null : asNumber(liquidRaw) * skrUsd,
      },
      staking: {
        program: SKR_STAKING_PROGRAM,
        stakeConfig: SKR_STAKE_CONFIG,
        positions,
        depositedSkr: asNumber(depositedRaw),
        currentSkr: asNumber(currentRaw),
        earnedSkr: asNumber(yieldRaw),
        earnedUsdCurrentPrice: skrUsd === null ? null : asNumber(yieldRaw) * skrUsd,
        unstakingSkr: asNumber(unstakingRaw),
        cooldownHours: 48,
      },
      yieldAttribution,
      protocol: {
        rewardEpochHours: 48,
        inflationStartsPct: 10,
        annualDecayPct: 25,
        terminalInflationPct: 2,
      },
      spotUsd: skrUsd,
      fetchedAt: new Date().toISOString(),
    };
  }
}
